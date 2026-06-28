package com.example.gesturetest.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mediapipe.tasks.vision.core.RunningMode
import java.util.ArrayDeque

class GestureRecognizerHelper(private val context: Context) {

    private val SIGN_MAP = mapOf(
        "Thumb_Up"    to "YES",
        "Thumb_Down"  to "No",
        "Victory"     to "Victory",
        "ILoveYou"    to "swag",
        "Closed_Fist" to "stop",
        "Open_Palm"   to "HELP",
        "Pointing_Up" to "one",
        "None"        to "call"
    )

    private var recognizer: GestureRecognizer? = null
    private var islRecognizer: IslRecognizer? = null
    var onIslDetected: ((String, Float) -> Unit)? = null

    // ── Voting parameters ────────────────────────────────────────────────────
    // 15 frames @ ~30 fps ≈ 0.5 s hold — much more responsive than 60
    private val VOTE_FRAMES      = 15
    private val MIN_VOTE_PERCENT = 0.60   // 60% of the 15 frames must agree
    private val MIN_CONFIDENCE   = 0.60f  // per-frame score threshold

    // After a word is emitted, ignore for ~0.7 s so we don't keep repeating
    private val COOLDOWN = 20
    private var cooldownFrames = 0

    private val voteBuffer = ArrayDeque<String>()

    // Exposed so MainActivity can show the live label and confidence
    var lastRawGesture: String = "None"
        private set

    var lastConfidence: Float = 0f
        private set

    var onLandmarksDetected: ((List<Pair<Float, Float>>?) -> Unit)? = null

    fun init() {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("gesture_recognizer.task")
            .build()
        val options = GestureRecognizer.GestureRecognizerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.4f)
            .setMinHandPresenceConfidence(0.4f)
            .setMinTrackingConfidence(0.4f)
            .build()
        recognizer = GestureRecognizer.createFromOptions(context, options)

        islRecognizer = IslRecognizer(context)
        islRecognizer?.init()
    }

    /**
     * Process one camera frame.
     * @param bitmap Raw bitmap from camera (will be flipped for front-camera mirror correction)
     * @param isFrontCamera Pass true so the bitmap is horizontally flipped before inference
     * @return A confirmed word string when a gesture is committed, null otherwise.
     */
    fun processFrame(bitmap: Bitmap, isFrontCamera: Boolean = true): String? {
        val rec = recognizer ?: return null

        if (cooldownFrames > 0) {
            cooldownFrames--
            return null
        }

        // ── Mirror-correct for front camera ───────────────────────────────────
        val inputBitmap = if (isFrontCamera) {
            val matrix = Matrix().apply { preScale(-1f, 1f) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
        } else {
            bitmap
        }

        val mpImage = BitmapImageBuilder(inputBitmap).build()
        val result  = rec.recognize(mpImage)

        // Extract first hand's landmarks as normalized x,y pairs (0..1)
        val handLandmarks = if (result.landmarks().isNotEmpty()) {
            result.landmarks()[0].map { lm -> lm.x() to lm.y() }
        } else {
            null
        }
        onLandmarksDetected?.invoke(handLandmarks)

        // ── ISL letter detection ──────────────────────────────────────────────
        try {
            val landmarksList = result.landmarks()
            if (landmarksList.isNotEmpty()) {
                val hand = landmarksList[0]
                val landmarks = hand.map { lm -> Pair(lm.x(), lm.y()) }
                val islResult = islRecognizer?.predict(landmarks, 640, 480)
                if (islResult != null) {
                    onIslDetected?.invoke(islResult.first, islResult.second)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ISL", "ISL block error: ${e.message}")
            // Never rethrow — ISL errors must never affect gesture detection
        }

        // ── Extract gesture label ─────────────────────────────────────────────
        val (gesture, conf) = if (result.gestures().isNotEmpty() &&
            result.gestures()[0].isNotEmpty()) {
            val g = result.gestures()[0][0]
            if (g.score() >= MIN_CONFIDENCE) {
                g.categoryName() to g.score()
            } else {
                "None" to 0f
            }
        } else {
            "None" to 0f
        }

        lastRawGesture = gesture   // always expose the raw label
        lastConfidence = conf

        // ── Vote ──────────────────────────────────────────────────────────────
        if (voteBuffer.size >= VOTE_FRAMES) voteBuffer.poll()
        voteBuffer.add(gesture)

        if (voteBuffer.size == VOTE_FRAMES) {
            val counts = voteBuffer.groupingBy { it }.eachCount()
            val top    = counts.maxByOrNull { it.value } ?: return null
            val pct    = top.value.toDouble() / VOTE_FRAMES

            if (top.key != "None" && pct >= MIN_VOTE_PERCENT) {
                val word = SIGN_MAP[top.key] ?: top.key
                voteBuffer.clear()
                cooldownFrames = COOLDOWN
                return word
            }
        }
        return null
    }

    fun close() {
        recognizer?.close()
        islRecognizer?.close()
        recognizer = null
        islRecognizer = null
    }
}
