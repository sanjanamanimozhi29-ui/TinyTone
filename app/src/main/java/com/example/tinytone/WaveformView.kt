package com.example.tinytone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class WaveformView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private val paint = Paint().apply {
        color = Color.parseColor("#4CAF50")
        strokeWidth = 12f
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

    private var amplitudes = mutableListOf<Float>()
    private val maxSpikes = 40

    fun addAmplitude(amp: Float) {
        amplitudes.add(amp)
        if (amplitudes.size > maxSpikes) {
            amplitudes.removeAt(0)
        }
        invalidate()
    }

    fun clear() {
        amplitudes.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (amplitudes.isEmpty()) return

        val midY = height / 2f
        val spacing = width / maxSpikes.toFloat()

        for (i in amplitudes.indices) {
            val x = i * spacing
            val amp = amplitudes[i]

            paint.color = when {
                amp > 800f -> Color.parseColor("#FF5252")
                amp > 300f -> Color.parseColor("#4CAF50")
                else -> Color.parseColor("#2196F3")
            }

            val spikeHeight = (amp * height / 1000f).coerceAtMost(height / 2f)
            canvas.drawLine(x, midY - spikeHeight, x, midY + spikeHeight, paint)
        }
    }
}