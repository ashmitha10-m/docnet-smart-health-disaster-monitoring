package com.docnet.healthmonitor

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class EdgeAIEngine(private val context: Context) {

    private var ortEnv: OrtEnvironment? = null
    private var hrSession: OrtSession? = null
    private var spo2Session: OrtSession? = null
    private var tempSession: OrtSession? = null

    var isModelLoaded: Boolean = false
        private set

    // Circular buffers for 1-minute contextual rolling averages (~60 samples at 1Hz)
    private val hrWindow = ArrayDeque<Float>()
    private val spo2Window = ArrayDeque<Float>()
    private val tempWindow = ArrayDeque<Float>()

    companion object {
        const val HR_DEV_THRESHOLD = 0.9301474f
        const val SPO2_DEV_THRESHOLD = 0.33000588f
        const val TEMP_DEV_THRESHOLD = 0.028011944f
    }

    init {
        loadModels()
    }

    private fun loadModels() {
        try {
            ortEnv = OrtEnvironment.getEnvironment()
            val sessionOptions = OrtSession.SessionOptions()

            hrSession = createSessionFromAsset("models/hr_model_small.onnx", sessionOptions)
            spo2Session = createSessionFromAsset("models/spo2_model_small.onnx", sessionOptions)
            tempSession = createSessionFromAsset("models/temp_model_small.onnx", sessionOptions)

            isModelLoaded = (hrSession != null && spo2Session != null && tempSession != null)
            android.util.Log.d("DocNetAI", "ONNX Models Loaded Successfully: $isModelLoaded")
        } catch (e: Exception) {
            android.util.Log.e("DocNetAI", "Failed loading ONNX models: ${e.message}")
            isModelLoaded = false
        }
    }

    private fun createSessionFromAsset(assetPath: String, options: OrtSession.SessionOptions): OrtSession? {
        return try {
            val inputStream: InputStream = context.assets.open(assetPath)
            val bytes = inputStream.readBytes()
            inputStream.close()
            ortEnv?.createSession(bytes, options)
        } catch (e: Exception) {
            android.util.Log.e("DocNetAI", "Could not create session for $assetPath: ${e.message}")
            null
        }
    }

    data class InferenceResult(
        val expectedHr: Float,
        val expectedSpo2: Float,
        val expectedTemp: Float,
        val hrDeviation: Float,
        val spo2Deviation: Float,
        val tempDeviation: Float,
        val heatStressScore: Int,
        val fatigueScore: Int,
        val riskLevel: String,
        val inferenceLatencyMs: Long,
        val isModelInference: Boolean
    )

    fun predictBaseline(
        currentHr: Float,
        currentSpo2: Float,
        currentTemp: Float,
        activity: String,
        accMagnitude: Float = 1.0f,
        age: Float = 25f,
        heightCm: Float = 175f,
        weightKg: Float = 70f
    ): InferenceResult {
        val startTime = System.nanoTime()

        // 1. Maintain 1-minute rolling windows
        updateRollingWindows(currentHr, currentSpo2, currentTemp)
        val hr1MinAvg = hrWindow.average().toFloat()
        val spo21MinAvg = spo2Window.average().toFloat()
        val temp1MinAvg = tempWindow.average().toFloat()

        val prevHr = if (hrWindow.size > 1) hrWindow[hrWindow.size - 2] else currentHr
        val prevSpo2 = if (spo2Window.size > 1) spo2Window[spo2Window.size - 2] else currentSpo2
        val prevTemp = if (tempWindow.size > 1) tempWindow[tempWindow.size - 2] else currentTemp

        val isResting = if (activity.contains("Resting", true)) 1.0f else 0.0f
        val isStanding = if (activity.contains("Standing", true)) 1.0f else 0.0f
        val isWalking = if (activity.contains("Walking", true) && !activity.contains("Jogging", true) && !activity.contains("Distress", true)) 1.0f else 0.0f
        val isWalkingJogging = if (activity.contains("Jogging", true) || activity.contains("Distress", true) || activity.contains("Running", true)) 1.0f else 0.0f

        var expectedHr = 72f + (isWalking * 20f) + (isWalkingJogging * 35f)
        var expectedSpo2 = 98.5f - (isWalkingJogging * 0.5f)
        var expectedTemp = 36.6f + (isWalkingJogging * 0.4f)
        var usedOnnx = false

        // 2. Run ONNX multi-model sessions if loaded
        if (isModelLoaded && ortEnv != null && hrSession != null && spo2Session != null && tempSession != null) {
            try {
                val inputVector = floatArrayOf(
                    prevHr, prevSpo2, prevTemp,
                    accMagnitude,
                    hr1MinAvg, spo21MinAvg, temp1MinAvg,
                    age, heightCm, weightKg,
                    isResting, isStanding, isWalking, isWalkingJogging
                )

                fun runSingleModel(session: OrtSession): Float {
                    val tensor = OnnxTensor.createTensor(
                        ortEnv,
                        FloatBuffer.wrap(inputVector),
                        longArrayOf(1, 14)
                    )
                    val inputName = session.inputNames.iterator().next()
                    val results = session.run(mapOf(inputName to tensor))
                    val outputValue = results[0].value
                    tensor.close()
                    results.close()

                    return when (outputValue) {
                        is Array<*> -> (outputValue[0] as FloatArray)[0]
                        is FloatArray -> outputValue[0]
                        else -> 0f
                    }
                }

                expectedHr = runSingleModel(hrSession!!)
                expectedSpo2 = runSingleModel(spo2Session!!)
                expectedTemp = runSingleModel(tempSession!!)
                usedOnnx = true
            } catch (e: Exception) {
                android.util.Log.e("DocNetAI", "Inference error: ${e.message}")
                usedOnnx = false
            }
        }

        // 3. Clinical Deviations & Risk Scoring
        val hrDev = abs(currentHr - expectedHr)
        val spo2Dev = abs(currentSpo2 - expectedSpo2)
        val tempDev = abs(currentTemp - expectedTemp)

        val isHrElevated = if (hrDev > HR_DEV_THRESHOLD && currentHr > expectedHr) 1 else 0
        val isTempElevated = if (tempDev > TEMP_DEV_THRESHOLD && currentTemp > expectedTemp) 1 else 0
        val activityIntensity = if (isWalkingJogging == 1f) 2 else if (isWalking == 1f) 1 else 0

        val heatStressScore = min(4, max(0, 2 * isTempElevated + isHrElevated + activityIntensity))
        val hrAboveNormal10 = if (currentHr > (expectedHr + 10f)) 1 else 0
        val hrAboveNormal20 = if (currentHr > (expectedHr + 20f)) 1 else 0
        val spo2Low = if (currentSpo2 < 94f) 1 else 0
        val fatigueScore = min(4, max(0, hrAboveNormal10 + hrAboveNormal20 + isHrElevated + spo2Low))

        val riskLevel = when {
            heatStressScore >= 4 || fatigueScore >= 3 || currentSpo2 < 90f -> "High"
            heatStressScore in 2..3 || fatigueScore in 1..2 -> "Moderate"
            else -> "Low"
        }

        val latency = (System.nanoTime() - startTime) / 1_000_000

        return InferenceResult(
            expectedHr = expectedHr,
            expectedSpo2 = expectedSpo2,
            expectedTemp = expectedTemp,
            hrDeviation = hrDev,
            spo2Deviation = spo2Dev,
            tempDeviation = tempDev,
            heatStressScore = heatStressScore,
            fatigueScore = fatigueScore,
            riskLevel = riskLevel,
            inferenceLatencyMs = latency.coerceAtLeast(1L),
            isModelInference = usedOnnx
        )
    }

    private fun updateRollingWindows(hr: Float, spo2: Float, temp: Float) {
        if (hrWindow.size >= 60) hrWindow.removeFirst()
        hrWindow.addLast(hr)

        if (spo2Window.size >= 60) spo2Window.removeFirst()
        spo2Window.addLast(spo2)

        if (tempWindow.size >= 60) tempWindow.removeFirst()
        tempWindow.addLast(temp)
    }

    fun close() {
        try {
            hrSession?.close()
            spo2Session?.close()
            tempSession?.close()
            ortEnv?.close()
        } catch (_: Exception) {}
    }
}