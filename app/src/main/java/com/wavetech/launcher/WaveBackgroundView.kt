package com.wavetech.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.sin

/** Gradient background with three slowly drifting translucent waves. */
class WaveBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val alphas = intArrayOf(46, 34, 24)

    private var colors = intArrayOf(0xFF050B1F.toInt(), 0xFF0A1F4D.toInt(), 0xFF0B3A6B.toInt())
    private var waveColor = 0xFF22D3EE.toInt()
    private var showWaves = true
    private var phase = 0f
    private var animator: ValueAnimator? = null

    fun setPalette(bg: IntArray, wave: Int, waves: Boolean) {
        colors = bg
        waveColor = wave
        showWaves = waves
        rebuildShader()
        invalidate()
    }

    fun start() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
            duration = 16000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                if (showWaves) invalidate()
            }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun rebuildShader() {
        if (width == 0 || height == 0) return
        bgPaint.shader = LinearGradient(
            0f, 0f, width * 0.7f, height.toFloat(), colors, null, Shader.TileMode.CLAMP
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(bgPaint)
        if (!showWaves) return
        val w = width.toFloat()
        val h = height.toFloat()
        val step = 14f
        for (i in 0 until 3) {
            val baseY = h * (0.62f + i * 0.12f)
            val amp = h * (0.025f + i * 0.008f)
            val wavelength = w * (1.1f - i * 0.2f)
            val shift = (if (i % 2 == 0) phase else -phase) + i * 1.7f
            path.reset()
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + step) {
                val y = baseY + amp * sin(2.0 * PI * x / wavelength + shift).toFloat()
                path.lineTo(x, y)
                x += step
            }
            path.lineTo(w + step, h)
            path.close()
            wavePaint.color = waveColor
            wavePaint.alpha = alphas[i]
            canvas.drawPath(path, wavePaint)
        }
    }
}
