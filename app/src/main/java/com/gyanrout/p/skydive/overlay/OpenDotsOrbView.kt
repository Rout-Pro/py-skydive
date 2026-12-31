package com.gyanrout.p.skydive.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.sin

/**
 * Small blue glass orb used as a compact status mark.
 * The flagship home orb is drawn in Compose with a shader; this view is the
 * lightweight canvas version for overlay-sized surfaces.
 */
class OpenDotsOrbView(context: Context) : View(context) {

    private var phase = 0f
    private var active = false
    private var anim: ValueAnimator? = null

    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 0, 110, 255)
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 120, 220, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    fun setSpeaking(isActive: Boolean) {
        active = isActive
        invalidate()
    }

    fun playEntrance() {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopAnimations() {
        anim?.cancel()
        anim = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val pulse = if (active) 1f + 0.07f * sin(phase * 3f) else 1f + 0.035f * sin(phase)
        val r = minOf(width, height) * 0.36f * pulse
        canvas.drawCircle(cx, cy, r * 1.28f, glowPaint)
        orbPaint.shader = RadialGradient(
            cx - r * 0.32f, cy - r * 0.35f, r * 1.45f,
            intArrayOf(
                Color.WHITE,
                Color.parseColor("#8FD0FF"),
                Color.parseColor("#0057FF"),
                Color.parseColor("#001A66")
            ),
            floatArrayOf(0f, 0.28f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, orbPaint)
        canvas.drawCircle(cx, cy, r, rimPaint)
    }
}
