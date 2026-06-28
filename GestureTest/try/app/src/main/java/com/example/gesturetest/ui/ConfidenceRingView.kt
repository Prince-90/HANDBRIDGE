package com.example.gesturetest.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.gesturetest.R

class ConfidenceRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val strokeWidthPx = 6f * resources.displayMetrics.density
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        color = 0xFF2A2A2A.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        color = 0xFFF48FB1.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 14f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val arcRect = RectF()
    private var progress: Float = 0f // 0..1
    private var displayedPercent: Int = 0
    private var animator: ValueAnimator? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val sizePx = (64f * resources.displayMetrics.density).toInt()
        val w = resolveSize(sizePx, widthMeasureSpec)
        val h = resolveSize(sizePx, heightMeasureSpec)
        val size = minOf(w, h)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - strokeWidthPx
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // Background ring
        canvas.drawArc(arcRect, 0f, 360f, false, backgroundPaint)

        // Progress ring
        if (progress > 0f) {
            canvas.drawArc(arcRect, -90f, 360f * progress, false, progressPaint)
        }

        // Center text
        val text = "${displayedPercent}%"
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, cx, textY, textPaint)
    }

    fun setConfidence(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        animator?.cancel()
        val start = progress
        val end = clamped
        animator = ValueAnimator.ofFloat(start, end).apply {
            duration = 500L
            addUpdateListener { anim ->
                progress = anim.animatedValue as Float
                displayedPercent = (progress * 100).toInt()
                invalidate()
            }
            start()
        }
    }
}

