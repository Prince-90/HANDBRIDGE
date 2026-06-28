package com.example.gesturetest.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class HandSkeletonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Normalized landmark positions (0..1) in view coordinates
    private var points: List<Pair<Float, Float>>? = null

    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF48FB1.toInt()
        style = Paint.Style.FILL
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x80AAAAAA.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
    }

    // MediaPipe Hands landmark connections (21 landmarks)
    private val connections = arrayOf(
        intArrayOf(0, 1), intArrayOf(1, 2), intArrayOf(2, 3), intArrayOf(3, 4),      // Thumb
        intArrayOf(0, 5), intArrayOf(5, 6), intArrayOf(6, 7), intArrayOf(7, 8),      // Index
        intArrayOf(5, 9), intArrayOf(9, 10), intArrayOf(10, 11), intArrayOf(11, 12), // Middle
        intArrayOf(9, 13), intArrayOf(13, 14), intArrayOf(14, 15), intArrayOf(15, 16), // Ring
        intArrayOf(13, 17), intArrayOf(17, 18), intArrayOf(18, 19), intArrayOf(19, 20), // Pinky
        intArrayOf(0, 17) // Palm edge
    )

    fun updateLandmarks(points: List<Pair<Float, Float>>?) {
        this.points = points
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pts = points ?: return
        if (pts.isEmpty()) return

        val w = width.toFloat()
        val h = height.toFloat()

        // Draw connections first
        for (conn in connections) {
            val i = conn[0]
            val j = conn[1]
            if (i < pts.size && j < pts.size) {
                val (x1n, y1n) = pts[i]
                val (x2n, y2n) = pts[j]
                canvas.drawLine(x1n * w, y1n * h, x2n * w, y2n * h, linePaint)
            }
        }

        // Draw points on top
        val radius = 4f * resources.displayMetrics.density
        for ((xn, yn) in pts) {
            canvas.drawCircle(xn * w, yn * h, radius, pointPaint)
        }
    }
}

