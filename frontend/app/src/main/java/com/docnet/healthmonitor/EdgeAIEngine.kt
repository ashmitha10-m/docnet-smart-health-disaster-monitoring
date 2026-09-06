package com.docnet.healthmonitor

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max

class EdgeAIEngine(private val context: Context) {

    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    var isModelLoaded: Boolean = false
        private set

    // Circular buffers for 1-minute contextual rolling averages (~60 samples at 1Hz)
    private val hrWindow = ArrayDeque<Float>()
    private val spo2Window = ArrayDeque<Float>()
    private val tempWindow = ArrayDeque<Float>()

    // Ashmitha's 95th-percentile clinical deviation thresholds
    companion object {
        const val HR_DEV_THRESHOLD = 0.9301474f
        const val SPO2_DEV_THRESHOLD = 0.33000588f
        const val TEMP_DEV_THRESHOLD = 0.028011944f
    }

    init {
        loadModelSafely("model.onnx")
    }

    fun loadModelSafely(assetFileName: String) {
        try {
            val assetManager = context.assets
            val inputStream: InputStream = assetManager.open(assetFileName)
            val modelBytes = inputStream.readBytes()
            inputStream.close()

            ortEnv = OrtEnvironment.getEnvironment()
            ortSession = ortEnv?.createSession(modelBytes, OrtSession.SessionOptions())
            isModelLoaded = true
        } catch (_: Exception) {
            isModelLoaded = false
        }
    }

    data class InferenceResult(
        val expectedHr: Float,
        val expectedSpo2: Float,
        val expectedTemp: Float,
        val hrDeviation: Float,
        val spo2Deviation: Float,
        val tempDeviation: Float,
        val heatStressScore: Int,      // 0-1 Low, 2-3 Moderate, 4 High
        val fatigueScore: Int,         // 0-4
        val riskLevel: String,         // "Low", "Moderate", "High"
        val inferenceLatencyMs: Long,
        val isModelInference: Boolean
    )

    /**
     * Executes prediction matching Ashmitha's 14-Feature Input Vector:
     * [0]  previous_hr
     * [1]  previous_spo2
     * [2]  previous_temp
     * [3]  acc_magnitude
     * [4]  hr_1min_avg
     * [5]  spo2_1min_avg
     * [6]  temp_1min_avg
     * [7]  age
     * [8]  height_cm
     * [9]  weight_kg
     * [10] activity_level_Resting
     * [11] activity_level_Standing
     * [12] activity_level_Walking
     * [13] activity_level_Walking_Jogging
     */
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

        // Previous vitals (fall back to current if first sample)
        val prevHr = if (hrWindow.size > 1) hrWindow[hrWindow.size - 2] else currentHr
        val prevSpo2 = if (spo2Window.size > 1) spo2Window[spo2Window.size - 2] else currentSpo2
        val prevTemp = if (tempWindow.size > 1) tempWindow[tempWindow.size - 2] else currentTemp

        // One-hot encode activity state
        val isResting = if (activity.contains("Resting", true)) 1.0f else 0.0f
        val isStanding = if (activity.contains("Standing", true)) 1.0f else 0.0f
        val isWalking = if (activity.contains("Walking", true) && !activity.contains("Jogging", true) && !activity.contains("Distress", true)) 1.0f else 0.0f
        val isWalkingJogging = if (activity.contains("Jogging", true) || activity.contains("Distress", true) || activity.contains("Running", true)) 1.0f else 0.0f

        var expectedHr = 72f + (isWalking * 20f) + (isWalkingJogging * 35f)
        var expectedSpo2 = 98.5f - (isWalkingJogging * 0.5f)
        var expectedTemp = 36.6f + (isWalkingJogging * 0.4f)
        var usedOnnx = false

        // 2. Run ONNX Session if model asset is present
        if (isModelLoaded && ortSession != null && ortEnv != null) {
            try {
                val inputVector = floatArrayOf(
                    prevHr, prevSpo2, prevTemp,
                    accMagnitude,
                    hr1MinAvg, spo21MinAvg, temp1MinAvg,
                    age, heightCm, weightKg,
                    isResting, isStanding, isWalking, isWalkingJogging
                )

                val tensor = OnnxTensor.createTensor(
                    ortEnv,
                    FloatBuffer.wrap(inputVector),
                    longArrayOf(1, 14)
                )

                val inputName = ortSession!!.inputNames.iterator().next()
                val results = ortSession!!.run(mapOf(inputName to tensor))

                @Suppress("UNCHECKED_CAST")
                val output = results[0].value as Array<FloatArray>
                expectedHr = output[0][0]
                if (output[0].size > 1) expectedSpo2 = output[0][1]
                if (output[0].size > 2) expectedTemp = output[0][2]
                usedOnnx = true
            } catch (_: Exception) {
                usedOnnx = false
            }
        }

        // 3. Deviation Calculations
        val hrDev = abs(currentHr - expectedHr)
        val spo2Dev = abs(currentSpo2 - expectedSpo2)
        val tempDev = abs(currentTemp - expectedTemp)

        // 4. Clinical Risk Scoring Methods
        val isHrElevated = if (hrDev > HR_DEV_THRESHOLD && currentHr > expectedHr) 1 else 0
        val isTempElevated = if (tempDev > TEMP_DEV_THRESHOLD && currentTemp > expectedTemp) 1 else 0
        val activityIntensity = if (isWalkingJogging == 1f) 2 else if (isWalking == 1f) 1 else 0

        // Heat stress = clip(2 * tempElevated + hrElevated + activityIntensity, 0, 4)
        val heatStressScore = min(4, max(0, 2 * isTempElevated + isHrElevated + activityIntensity))

        // Fatigue score = I(HR>10) + I(HR>20) + I(HRelevated) + I(SpO2<94)
        val hrAboveNormal10 = if (currentHr > (expectedHr + 10f)) 1 else 0
        val hrAboveNormal20 = if (currentHr > (expectedHr + 20f)) 1 else 0
        val spo2Low = if (currentSpo2 < 94f) 1 else 0
        val fatigueScore = min(4, max(0, hrAboveNormal10 + hrAboveNormal20 + isHrElevated + spo2Low))

        // Aggregate risk level classification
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
            ortSession?.close()
            ortEnv?.close()
        } catch (_: Exception) {}
    }
}