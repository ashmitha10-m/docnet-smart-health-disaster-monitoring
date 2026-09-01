package com.docnet.healthmonitor

import android.content.Context
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.nnapi.NnApiDelegate
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class EdgeAIEngine(private val context: Context) {
    private var interpreter: Interpreter? = null
    private var nnApiDelegate: NnApiDelegate? = null

    init {
        initModel("models/dummy_health_model.tflite")
    }

    private fun loadModelFile(modelPath: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelPath)
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(
            FileChannel.MapMode.READ_ONLY,
            fileDescriptor.startOffset,
            fileDescriptor.declaredLength
        )
    }

    fun initModel(modelPath: String) {
        val options = Interpreter.Options().apply {
            // Offload compute to Qualcomm NPU/DSP via Android NNAPI
            nnApiDelegate = NnApiDelegate()
            addDelegate(nnApiDelegate)
            setNumThreads(2)
        }
        val modelBuffer = loadModelFile(modelPath)
        interpreter = Interpreter(modelBuffer, options)
    }

    // Input: [HeartRate, SpO2, BodyTemp, AmbientTemp, AQI, Activity]
    fun runInference(features: FloatArray): Pair<FloatArray, Long> {
        val input = arrayOf(features)
        val output = Array(1) { FloatArray(3) } // [Normal, HeatStress, RespiratoryDistress]

        val startTime = System.nanoTime()
        interpreter?.run(input, output)
        val latencyMs = (System.nanoTime() - startTime) / 1_000_000

        return Pair(output[0], latencyMs)
    }

    fun close() {
        interpreter?.close()
        nnApiDelegate?.close()
    }
}