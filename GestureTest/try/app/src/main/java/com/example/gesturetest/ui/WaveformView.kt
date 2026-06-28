package com.example.gesturetest.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

class WaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val barCount = 20
    private val barWidthPx = 4f * resources.displayMetrics.density
    private val gapPx = 3f * resources.displayMetrics.density
    private val minHeightPx = 8f * resources.displayMetrics.density
    private val maxHeightPx = 48f * resources.displayMetrics.density
    private val flatHeightPx = 4f * resources.displayMetrics.density
    private val cornerRadiusPx = 2f * resources.displayMetrics.density

    private val barHeights = FloatArray(barCount) { flatHeightPx }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xB3F48FB1.toInt() // #F48FB1 alpha 0.7
        style = Paint.Style.FILL
    }

    private val rect = RectF()
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            for (i in 0 until barCount) {
                barHeights[i] =
                    Random.nextFloat() * (maxHeightPx - minHeightPx) + minHeightPx
            }
            invalidate()
            handler.postDelayed(this, 80L)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = (60f * resources.displayMetrics.density).toInt()
        val h = resolveSize(desiredHeight, heightMeasureSpec)
        val w = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val availableWidth = width.toFloat()
        val totalBarsWidth = barCount * barWidthPx + (barCount - 1) * gapPx
        val startX = (availableWidth - totalBarsWidth) / 2f
        val bottom = height.toFloat()

        var x = startX
        for (i in 0 until barCount) {
            val barHeight = barHeights[i]
            val top = bottom - barHeight
            rect.set(x, top, x + barWidthPx, bottom)
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, paint)
            x += barWidthPx + gapPx
        }
    }

    fun startWave() {
        if (running) return
        running = true
        handler.post(updateRunnable)
    }

    fun stopWave() {
        running = false
        handler.removeCallbacks(updateRunnable)
        for (i in 0 until barCount) {
            barHeights[i] = flatHeightPx
        }
        invalidate()
    }
}
