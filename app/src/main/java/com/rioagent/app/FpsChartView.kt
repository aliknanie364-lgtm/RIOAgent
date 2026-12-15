package com.rioagent.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class FpsChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val samples = FloatArray(60) { 0f }
    private var count = 0
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E676"); strokeWidth = 3f; style = Paint.Style.STROKE
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#21262D"); strokeWidth = 1f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8B949E"); textSize = 24f
    }

    fun addSample(fps: Int) {
        System.arraycopy(samples, 1, samples, 0, samples.size - 1)
        samples[samples.size - 1] = fps.toFloat()
        if (count < samples.size) count++
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        // grid
        for (i in 0..4) {
            val y = h * i / 4f
            canvas.drawLine(0f, y, w, y, gridPaint)
        }
        val maxFps = 60f
        var prevX = -1f; var prevY = -1f
        for (i in 0 until samples.size) {
            val x = w * i / (samples.size - 1)
            val y = h - (samples[i] / maxFps) * h
            if (prevX >= 0) canvas.drawLine(prevX, prevY, x, y, linePaint)
            prevX = x; prevY = y
        }
        canvas.drawText("FPS", 8f, 24f, textPaint)
    }
}