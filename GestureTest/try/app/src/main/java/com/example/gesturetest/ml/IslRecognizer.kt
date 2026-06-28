package com.example.gesturetest.ml

import android.content.Context
import android.util.Log
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.channels.FileChannel

class IslRecognizer(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels: Map<Int, String> = emptyMap()
    private var isInitialized = false

    fun init() {
        try {
            val assetFd = context.assets.openFd("isl_model_f32.tflite")
            val inputStream = FileInputStream(assetFd.fileDescriptor)
            val fileChannel = inputStream.channel
            val modelBuffer = fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                assetFd.startOffset,
                assetFd.declaredLength
            )
            val options = Interpreter.Options().apply {
                setNumThreads(1)
                setUseNNAPI(false)
            }
            interpreter = Interpreter(modelBuffer, options)

            // Verify input shape
            val inputShape = interpreter!!.getInputTensor(0).shape()
            Log.d("ISL", "Model loaded. Input shape: ${inputShape.toList()}")
            Log.d("ISL", "Input type: ${interpreter!!.getInputTensor(0).dataType()}")

            val json = context.assets.open("isl_labels.json")
                .bufferedReader().readText()
            val jsonObj = JSONObject(json)
            val map = mutableMapOf<Int, String>()
            jsonObj.keys().forEach { key ->
                map[key.toInt()] = jsonObj.getString(key)
            }
            labels = map
            isInitialized = true
            Log.d("ISL", "ISL Recognizer ready. Labels: ${labels.size}")
        } catch (e: Exception) {
            Log.e("ISL", "Init failed: ${e.message}")
            isInitialized = false
        }
    }

    fun predict(
        handLandmarks: List<Pair<Float, Float>>,
        imageWidth: Int = 640,
        imageHeight: Int = 480
    ): Pair<String, Float>? {
        if (!isInitialized) return null
        val interp = interpreter ?: return null
        if (handLandmarks.size < 21) return null

        return try {
            // Convert to pixel coords
            val raw = mutableListOf<Float>()
            handLandmarks.forEach { (x, y) ->
                raw.add((x * imageWidth).coerceIn(0f, imageWidth.toFloat() - 1f))
                raw.add((y * imageHeight).coerceIn(0f, imageHeight.toFloat() - 1f))
            }

            // Relative to wrist
            val baseX = raw[0]
            val baseY = raw[1]
            for (i in raw.indices) {
                raw[i] = if (i % 2 == 0) raw[i] - baseX else raw[i] - baseY
            }

            // Normalize
            val maxVal = raw.maxOfOrNull { kotlin.math.abs(it) } ?: 1f
            if (maxVal == 0f) return null
            val normalized = FloatArray(raw.size) { i -> raw[i] / maxVal }

            // Run inference
            val input = Array(1) { normalized }
            val output = Array(1) { FloatArray(35) }
            interp.run(input, output)

            val scores = output[0]
            var maxIdx = 0
            var maxScore = 0f
            scores.forEachIndexed { i, score ->
                if (score > maxScore) {
                    maxScore = score
                    maxIdx = i
                }
            }

            Log.d("ISL", "Top: ${labels[maxIdx]} score: $maxScore")

            if (maxScore >= 0.70f) {
                Pair(labels[maxIdx] ?: "?", maxScore)
            } else null

        } catch (e: Exception) {
            Log.e("ISL", "Predict error: ${e.message}")
            null
        }
    }

    fun close() {
        try {
            interpreter?.close()
        } catch (e: Exception) {
            Log.e("ISL", "Close error: ${e.message}")
        }
        interpreter = null
        isInitialized = false
    }
}
