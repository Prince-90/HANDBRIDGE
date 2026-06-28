package com.example.gesturetest

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.google.android.flexbox.FlexboxLayout
import androidx.lifecycle.lifecycleScope
import com.example.gesturetest.databinding.ActivityMainBinding
import com.example.gesturetest.ml.GestureRecognizerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private lateinit var binding: ActivityMainBinding
    private var gestureHelper: GestureRecognizerHelper? = null
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private var isHelperReady = false

    // Accumulated recognized words
    private val allWords = mutableListOf<String>()
    private val typewriterHandler = Handler(Looper.getMainLooper())

    // Text-to-speech for each new word
    private lateinit var ttsService: TtsService

    // Request CAMERA + RECORD_AUDIO together
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val cameraGranted = result[Manifest.permission.CAMERA] == true
        val audioGranted = result[Manifest.permission.RECORD_AUDIO] == true
        if (cameraGranted) {
            startCamera()
        }
        // audioGranted is used by SpeechActivity; requested here for convenience
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Clip camera preview to rounded corners
        binding.previewView.clipToOutline = true
        binding.previewView.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, 48f)
            }
        }

        ttsService = TtsService(this)

        binding.btnClear.setOnClickListener {
            clearWords()
        }

        binding.btnMic.setOnClickListener {
            val intent = Intent(this, SpeechActivity::class.java)
            startActivity(intent)
            overridePendingTransition(
                R.anim.slide_in_right,
                R.anim.slide_out_left
            )
        }

        // Init MediaPipe helper off main thread
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                gestureHelper = GestureRecognizerHelper(this@MainActivity)
                gestureHelper?.init()
                val helper = gestureHelper
                helper?.onLandmarksDetected = { points ->
                    runOnUiThread {
                        binding.handSkeletonView.updateLandmarks(points)
                    }
                }
                helper?.onIslDetected = { letter, _ ->
                    runOnUiThread {
                        binding.tvIslLetter.text = letter
                        binding.tvIslLetter.visibility = android.view.View.VISIBLE
                    }
                }
                isHelperReady = true
                Log.d("GESTURE", "Helper initialized")
            } catch (e: Exception) {
                Log.e("GESTURE", "Helper init failed: ${e.message}", e)
            }
        }

        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val hasAudio = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCamera) {
            startCamera()
        }
        if (!hasCamera || !hasAudio) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.RECORD_AUDIO
                )
            )
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .setTargetRotation(binding.previewView.display.rotation)
                .build()
                .also { it.setSurfaceProvider(binding.previewView.surfaceProvider) }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setTargetRotation(binding.previewView.display.rotation)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                if (isHelperReady) {
                    val baseBitmap = imageProxy.toBitmapCorrect()
                    if (baseBitmap != null) {
                        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
                        val rotatedBitmap = rotateBitmap(baseBitmap, rotationDegrees)

                        // Using BACK camera now → no mirror flip in helper
                        val helper = gestureHelper
                        val word = helper?.processFrame(rotatedBitmap, isFrontCamera = false)
                        val rawLabel = helper?.lastRawGesture ?: "None"
                        val confidence = helper?.lastConfidence ?: 0f

                        runOnUiThread {
                            binding.tvCurrentGesture.text =
                                if (rawLabel == "None") "No hand detected" else rawLabel

                            if (!word.isNullOrEmpty()) {
                                Log.d("GESTURE", "detected: $word (conf=$confidence)")
                                onNewWord(word, confidence)
                            }
                        }
                    }
                }
                imageProxy.close()
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                analysis
            )
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onNewWord(word: String, confidence: Float) {
        allWords.add(word)
        addChip(word)
        binding.tvWordCount.text = "${allWords.size} words"
        binding.tvSignCount.text = "${allWords.size} signs"
        typewriterEffect(allWords.joinToString(" "), binding.tvSentence)
        binding.confidenceRing.setConfidence(confidence)
        ttsService.speak(word)
    }

    private fun clearWords() {
        allWords.clear()
        binding.chipContainer.removeAllViews()
        binding.tvWordCount.text = "0 words"
        binding.tvSignCount.text = "0 signs"
        binding.tvSentence.text = ""
        typewriterHandler.removeCallbacksAndMessages(null)
    }

    private fun addChip(word: String) {
        val context = this
        val chip = android.widget.TextView(context).apply {
            text = word
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            setPadding(24, 12, 24, 12)
            background = ContextCompat.getDrawable(context, R.drawable.bg_chip)
            alpha = 0f
            scaleX = 0.8f
            scaleY = 0.8f
        }
        val params = FlexboxLayout.LayoutParams(
            FlexboxLayout.LayoutParams.WRAP_CONTENT,
            FlexboxLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(8, 8, 8, 8)
        }
        binding.chipContainer.addView(chip, params)
        chip.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .start()
    }

    private fun typewriterEffect(text: String, textView: android.widget.TextView) {
        typewriterHandler.removeCallbacksAndMessages(null)
        textView.text = ""
        text.forEachIndexed { index, c ->
            typewriterHandler.postDelayed(
                { textView.append(c.toString()) },
                index * 50L
            )
        }
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = android.graphics.Matrix()
        matrix.postRotate(degrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun ImageProxy.toBitmapCorrect(): Bitmap? {
        return try {
            val yBuffer = planes[0].buffer
            val uBuffer = planes[1].buffer
            val vBuffer = planes[2].buffer

            val ySize = yBuffer.remaining()
            val uSize = uBuffer.remaining()
            val vSize = vBuffer.remaining()

            val nv21 = ByteArray(ySize + uSize + vSize)
            yBuffer.get(nv21, 0, ySize)
            vBuffer.get(nv21, ySize, vSize)
            uBuffer.get(nv21, ySize + vSize, uSize)

            val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
            val out = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, width, height), 85, out)
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            Log.e("GESTURE", "YUV to Bitmap failed: ${e.message}")
            null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        ttsService.shutdown()
        gestureHelper?.close()
    }
}

