package com.gyanrout.p.skydive.overlay

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.sin

/**
 * Luminous OpenDots-inspired Animated ORB with cute blinking chibi/anime eyes.
 */
class OpenDotsOrbView(context: Context) : View(context) {

    private var phase = 0f
    private var blink = 1f
    private var speaking = false

    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 125, 211, 252)
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
    }
    private val smilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
    }

    private var anim: ValueAnimator? = null

    fun setSpeaking(isSpeaking: Boolean) {
        speaking = isSpeaking
        invalidate()
    }

    fun playEntrance() {
        scaleX = 0.1f; scaleY = 0.1f; alpha = 0f
        AnimatorSet().apply {
            duration = 460L
            interpolator = OvershootInterpolator(2.0f)
            playTogether(
                ObjectAnimator.ofFloat(this@OpenDotsOrbView, "scaleX", 0.1f, 1.1f, 1f),
                ObjectAnimator.ofFloat(this@OpenDotsOrbView, "scaleY", 0.1f, 1.1f, 1f),
                ObjectAnimator.ofFloat(this@OpenDotsOrbView, "alpha", 0f, 1f)
            )
            start()
        }
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                phase = it.animatedValue as Float
                blink = if (phase > 5.8f && phase < 6.04f) 0.15f else 1f
                invalidate()
            }
            start()
        }
    }

    fun stopAnimations() { anim?.cancel() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val pulse = if (speaking) 1f + 0.08f * sin(phase * 3f) else 1f + 0.04f * sin(phase)
        val r = minOf(width, height) * 0.36f * pulse

        canvas.drawCircle(cx, cy, r * 1.24f, glowPaint)

        orbPaint.shader = RadialGradient(
            cx - r * 0.32f, cy - r * 0.35f, r * 1.4f,
            intArrayOf(
                Color.WHITE,
                Color.parseColor("#D1FAE5"),
                Color.parseColor("#34D399"),
                Color.parseColor("#059669"),
                Color.parseColor("#064E3B")
            ),
            floatArrayOf(0f, 0.25f, 0.56f, 0.85f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, orbPaint)

        // Cute expressive chibi eyes inside ORB
        val ex = r * 0.11f
        val ey = r * 0.15f * blink
        canvas.drawOval(cx - r * 0.28f - ex, cy - ey, cx - r * 0.28f + ex, cy + ey, eyePaint)
        canvas.drawOval(cx + r * 0.28f - ex, cy - ey, cx + r * 0.28f + ex, cy + ey, eyePaint)

        val smileRect = RectF(cx - r * 0.16f, cy + r * 0.08f, cx + r * 0.16f, cy + r * 0.26f)
        canvas.drawArc(smileRect, 15f, 150f, false, smilePaint)
    }
}
