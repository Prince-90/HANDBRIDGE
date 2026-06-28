package com.example.gesturetest

import android.os.Bundle
import android.text.SpannableStringBuilder
import android.view.View
import androidx.activity.ComponentActivity
import com.example.gesturetest.databinding.ActivitySpeechBinding
import com.example.gesturetest.services.SttService

class SpeechActivity : ComponentActivity() {

    private lateinit var binding: ActivitySpeechBinding
    private lateinit var sttService: SttService

    // Transcript state
    private val allSpokenLines = mutableListOf<String>()
    private var currentPartial = ""

    // Timer state
    private var elapsedSeconds = 0
    private val timerHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySpeechBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sttService = SttService(this)

        binding.btnBack.setOnClickListener {
            finishWithAnimation()
        }

        binding.btnClearSpeech.setOnClickListener {
            allSpokenLines.clear()
            currentPartial = ""
            binding.tvOriginalText.visibility = View.GONE
            binding.tvOriginalText.text = ""
            updateDisplay()
        }

        binding.btnSwitchToCamera.setOnClickListener {
            finishWithAnimation()
        }

        // Start elapsed timer
        timerRunnable = object : Runnable {
            override fun run() {
                elapsedSeconds++
                val words = allSpokenLines.joinToString(" ")
                    .split(" ").filter { it.isNotEmpty() }.size
                binding.tvWordCount.text = "$words words · ${elapsedSeconds}s"
                timerHandler.postDelayed(this, 1000)
            }
        }
        timerHandler.post(timerRunnable!!)

        // Auto start listening immediately
        startListeningLoop()
    }

    // ── Display helpers ──────────────────────────────────────────────────────

    private fun buildDisplayText(): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        allSpokenLines.forEachIndexed { index, line ->
            if (index > 0) sb.append("\n")
            val start = sb.length
            sb.append(line)
            sb.setSpan(
                android.text.style.ForegroundColorSpan(android.graphics.Color.WHITE),
                start, sb.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            sb.setSpan(
                android.text.style.AbsoluteSizeSpan(18, true),
                start, sb.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        if (currentPartial.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n")
            val start = sb.length
            sb.append(currentPartial)
            sb.setSpan(
                android.text.style.ForegroundColorSpan(
                    android.graphics.Color.parseColor("#888888")),
                start, sb.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            sb.setSpan(
                android.text.style.StyleSpan(android.graphics.Typeface.ITALIC),
                start, sb.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            sb.setSpan(
                android.text.style.AbsoluteSizeSpan(16, true),
                start, sb.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return sb
    }

    private fun updateDisplay() {
        binding.tvSpeechText.text = buildDisplayText()
        binding.scrollView.post {
            binding.scrollView.fullScroll(android.widget.ScrollView.FOCUS_DOWN)
        }
        val totalWords = allSpokenLines.joinToString(" ")
            .split(" ").filter { it.isNotEmpty() }.size
        binding.tvWordCount.text = "$totalWords words · ${elapsedSeconds}s"
    }

    // ── Translation ──────────────────────────────────────────────────────────

    private fun translateToEnglish(text: String, onResult: (String, String) -> Unit) {
        if (text.isBlank()) { onResult(text, ""); return }
        Thread {
            try {
                val encoded = java.net.URLEncoder.encode(text, "UTF-8")
                val url = "https://translate.googleapis.com/translate_a/single" +
                    "?client=gtx&sl=auto&tl=en&dt=t&q=$encoded"
                val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                val response = conn.inputStream.bufferedReader().readText()
                val translated = response.substringAfter("[[\"").substringBefore("\"")
                val detectedLang = response.substringAfterLast(",\"").substringBefore("\"")
                runOnUiThread { onResult(translated, detectedLang) }
            } catch (e: Exception) {
                runOnUiThread { onResult(text, "") }
            }
        }.start()
    }

    // ── STT loop ─────────────────────────────────────────────────────────────

    private fun startListeningLoop() {
        binding.tvListeningBadge.visibility = View.VISIBLE
        binding.listeningDots.startAnimation()
        binding.waveformView.startWave()
        sttService.startListening(
            onPartialResult = { text ->
                currentPartial = text
                updateDisplay()
            },
            onFinalResult = { text ->
                currentPartial = ""
                translateToEnglish(text) { translated, lang ->
                    if (translated.isNotEmpty()) {
                        allSpokenLines.add(translated)
                        if (lang.isNotEmpty() && lang != "en" && text != translated) {
                            binding.tvOriginalText.visibility = View.VISIBLE
                            binding.tvOriginalText.text = "Original ($lang): $text"
                        }
                    }
                    updateDisplay()
                    startListeningLoop()
                }
            },
            onError = { _ ->
                currentPartial = ""
                updateDisplay()
                android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed({ startListeningLoop() }, 500)
            }
        )
    }

    // ── Navigation ───────────────────────────────────────────────────────────

    private fun finishWithAnimation() {
        finish()
        overridePendingTransition(
            R.anim.slide_in_left,
            R.anim.slide_out_right
        )
    }

    override fun onBackPressed() {
        finishWithAnimation()
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onPause() {
        super.onPause()
        sttService.destroy()
        binding.listeningDots.stopAnimation()
        binding.waveformView.stopWave()
        binding.tvListeningBadge.visibility = View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        timerRunnable?.let { timerHandler.removeCallbacks(it) }
        sttService.destroy()
        binding.listeningDots.stopAnimation()
        binding.waveformView.stopWave()
    }
}
