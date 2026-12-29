package com.gyanrout.p.skydive.overlay

import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Py Floating Pointer Cursor:
 * Exact chunky pill-rounded Skydive pointer silhouette with Anime Voice Gradient
 * (Sakura Pink -> Electric Violet -> Cyber Sky), shifting dynamically by active voice preset.
 */
class SkydiveArrowCursorView(context: Context) : View(context) {

    var cursorX: Float = 540f
        private set
    var cursorY: Float = 900f
        private set

    private var rippleRadius = 0f
    private var rippleAlpha = 0
    private var cursorScale = 1f
    private var statusTag = "Py"

    private var gradColors = intArrayOf(
        Color.parseColor("#FF5CA8"), // Sakura Pink
        Color.parseColor("#A855F7"), // Electric Violet
        Color.parseColor("#38BDF8")  // Cyber Sky
    )

    private val arrowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val arrowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4.2f
        strokeJoin = Paint.Join.ROUND
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CA8")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
    }
    private val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(232, 12, 14, 22)
    }
    private val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        isFakeBoldText = true
    }

    private val arrowPath = Path()

    init {
        rebuildShader()
    }

    private fun rebuildShader() {
        arrowFill.shader = LinearGradient(
            0f, 0f, 76f, 76f,
            gradColors,
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        ripplePaint.color = gradColors[0]
    }

    /** Updates the floating arrow gradient to match the active anime voice preset. */
    fun setVoiceColors(startHex: String, midHex: String, endHex: String) {
        gradColors = intArrayOf(
            Color.parseColor(startHex),
            Color.parseColor(midHex),
            Color.parseColor(endHex)
        )
        rebuildShader()
        invalidate()
    }

    fun moveTo(targetX: Float, targetY: Float, label: String = "Py", durationMs: Long = 400L) {
        statusTag = label
        val ax = ValueAnimator.ofFloat(cursorX, targetX).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { cursorX = it.animatedValue as Float; invalidate() }
        }
        val ay = ValueAnimator.ofFloat(cursorY, targetY).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { cursorY = it.animatedValue as Float; invalidate() }
        }
        AnimatorSet().apply { playTogether(ax, ay); start() }
    }

    fun playTapPulse(label: String = "Tapping") {
        statusTag = label
        val rip = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 440L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val p = it.animatedValue as Float
                rippleRadius = 20f + p * 84f
                rippleAlpha = ((1f - p) * 235).toInt()
                invalidate()
            }
        }
        val bounce = ValueAnimator.ofFloat(0.84f, 1.12f, 1f).apply {
            duration = 280L
            interpolator = OvershootInterpolator()
            addUpdateListener { cursorScale = it.animatedValue as Float; invalidate() }
        }
        AnimatorSet().apply { playTogether(rip, bounce); start() }
    }

    private fun buildExactChunkyArrowPath(s: Float) {
        arrowPath.reset()
        // Exact pill-rounded Skydive pointer silhouette (normalized 0..100 scaled by s)
        arrowPath.moveTo(25.0f * s, 21.5f * s)
        arrowPath.cubicTo(24.6f * s, 14.2f * s, 33.4f * s, 10.2f * s, 39.2f * s, 14.8f * s)
        arrowPath.lineTo(84.5f * s, 51.0f * s)
        arrowPath.cubicTo(90.2f * s, 55.6f * s, 87.2f * s, 64.8f * s, 79.8f * s, 65.1f * s)
        arrowPath.lineTo(63.5f * s, 65.8f * s)
        arrowPath.cubicTo(57.5f * s, 66.0f * s, 52.8f * s, 68.8f * s, 48.8f * s, 73.5f * s)
        arrowPath.lineTo(41.2f * s, 82.6f * s)
        arrowPath.cubicTo(36.2f * s, 88.6f * s, 26.8f * s, 85.4f * s, 26.4f * s, 77.6f * s)
        arrowPath.close()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (rippleAlpha > 0) {
            ripplePaint.alpha = rippleAlpha
            canvas.drawCircle(cursorX + 18f, cursorY + 14f, rippleRadius, ripplePaint)
        }

        canvas.save()
        canvas.translate(cursorX - 20f, cursorY - 14f)
        canvas.scale(cursorScale, cursorScale)

        buildExactChunkyArrowPath(0.86f)
        canvas.drawPath(arrowPath, arrowFill)
        canvas.drawPath(arrowPath, arrowStroke)

        val tw = pillText.measureText(statusTag)
        canvas.drawRoundRect(78f, 16f, 102f + tw, 54f, 20f, 20f, pillBg)
        canvas.drawText(statusTag, 90f, 42f, pillText)

        canvas.restore()
    }
}
