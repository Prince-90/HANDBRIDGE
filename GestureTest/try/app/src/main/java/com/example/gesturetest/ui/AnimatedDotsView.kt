package com.example.gesturetest.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class AnimatedDotsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val dotRadiusPx = 4f * resources.displayMetrics.density
    private val dotSpacingPx = 6f * resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF48FB1.toInt()
        style = Paint.Style.FILL
    }

    private val scales = FloatArray(3) { 1f }
    private val animators = mutableListOf<ValueAnimator>()

    fun startAnimation() {
        stopAnimation()
        visibility = View.VISIBLE
        for (i in 0..2) {
            val anim = ValueAnimator.ofFloat(0.5f, 1f).apply {
                duration = 600
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                startDelay = (i * 150).toLong()
                addUpdateListener {
                    scales[i] = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            animators.add(anim)
        }
    }

    fun stopAnimation() {
        animators.forEach { it.cancel() }
        animators.clear()
        for (i in 0..2) scales[i] = 1f
        invalidate()
        visibility = View.GONE
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (dotRadiusPx * 2 * 3 + dotSpacingPx * 2).toInt()
        val h = (dotRadiusPx * 2).toInt()
        setMeasuredDimension(
            resolveSize(w, widthMeasureSpec),
            resolveSize(h, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cy = height / 2f
        var cx = dotRadiusPx + dotSpacingPx / 2f
        for (i in 0..2) {
            val r = dotRadiusPx * scales[i]
            canvas.drawCircle(cx, cy, r, paint)
            cx += dotRadiusPx * 2 + dotSpacingPx
        }
    }
}
