package com.gyanrout.p.skydive.overlay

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
import kotlin.math.hypot

/**
 * Py arrow cursor: rounded-triangle pointer that travels on a bezier curve,
 * leaves a fading trail, and ripples on tap. White-to-electric-blue fill.
 */
class SkydiveArrowCursorView(context: Context) : View(context) {

    var cursorX: Float = 0f
        private set
    var cursorY: Float = 0f
        private set

    private var placed = false
    private var visibleCursor = false
    private var rippleRadius = 0f
    private var rippleAlpha = 0
    private var cursorScale = 1f
    private var statusTag = "Py"
    private var moveAnimator: ValueAnimator? = null

    private data class TrailPoint(val x: Float, val y: Float, var alpha: Int)
    private val trail = ArrayDeque<TrailPoint>()

    private val density = resources.displayMetrics.density
    private val arrowSize = 46f * density

    private val arrowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val arrowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 0, 140, 255)
        style = Paint.Style.FILL
        maskFilter = android.graphics.BlurMaskFilter(14f * density, android.graphics.BlurMaskFilter.Blur.NORMAL)
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4DD8FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3D9BFF")
        style = Paint.Style.FILL
    }
    private val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 10, 12, 20)
    }
    private val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 140, 205, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12.5f * density
        isFakeBoldText = true
    }
    private val arrowPath = Path()

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // blur mask filter
        arrowFill.shader = LinearGradient(
            0f, 0f, arrowSize, arrowSize,
            intArrayOf(Color.WHITE, Color.parseColor("#8FD0FF"), Color.parseColor("#0057FF")),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    fun moveTo(targetX: Float, targetY: Float, label: String = "Py", durationMs: Long = 420L) {
        statusTag = label
        visibleCursor = true
        if (!placed) {
            cursorX = targetX
            cursorY = targetY + 220f * density
            placed = true
        }
        moveAnimator?.cancel()
        val startX = cursorX
        val startY = cursorY
        val dist = hypot(targetX - startX, targetY - startY)
        // Bezier control point: bowed sideways, more bow on longer flights.
        val midX = (startX + targetX) / 2f
        val midY = (startY + targetY) / 2f
        val bow = (dist * 0.22f).coerceAtMost(180f * density)
        val dx = targetX - startX
        val dy = targetY - startY
        val len = dist.coerceAtLeast(1f)
        val ctrlX = midX + (-dy / len) * bow
        val ctrlY = midY + (dx / len) * bow - 30f * density

        moveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs.coerceIn(220L, 900L)
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                val u = 1f - t
                cursorX = u * u * startX + 2f * u * t * ctrlX + t * t * targetX
                cursorY = u * u * startY + 2f * u * t * ctrlY + t * t * targetY
                trail.addFirst(TrailPoint(cursorX, cursorY, 150))
                while (trail.size > 16) trail.removeLast()
                trail.forEachIndexed { i, p -> p.alpha = (150 - i * 10).coerceAtLeast(0) }
                invalidate()
            }
            start()
        }
    }

    fun playTapPulse(label: String = "Tapping") {
        statusTag = label
        visibleCursor = true
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 620L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val p = anim.animatedValue as Float
                rippleRadius = (7f + p * 42f) * density
                rippleAlpha = ((1f - p) * 240).toInt()
                invalidate()
            }
            start()
        }
        ValueAnimator.ofFloat(0.82f, 1.14f, 1f).apply {
            duration = 300L
            interpolator = OvershootInterpolator()
            addUpdateListener {
                cursorScale = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun fadeOut() {
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 420L
            addUpdateListener {
                alpha = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        postDelayed({ visibleCursor = false; trail.clear(); alpha = 1f; invalidate() }, 460L)
    }

    private fun buildArrowPath() {
        val s = arrowSize / 100f
        arrowPath.reset()
        // Rounded-triangle pointer (approved preview silhouette).
        arrowPath.moveTo(22f * s, 8f * s)
        arrowPath.quadTo(22f * s, 2f * s, 30f * s, 6f * s)
        arrowPath.lineTo(86f * s, 44f * s)
        arrowPath.quadTo(94f * s, 50f * s, 86f * s, 56f * s)
        arrowPath.lineTo(58f * s, 66f * s)
        arrowPath.quadTo(50f * s, 69f * s, 44f * s, 76f * s)
        arrowPath.lineTo(34f * s, 90f * s)
        arrowPath.quadTo(28f * s, 97f * s, 24f * s, 89f * s)
        arrowPath.lineTo(20f * s, 16f * s)
        arrowPath.quadTo(19f * s, 11f * s, 22f * s, 8f * s)
        arrowPath.close()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!visibleCursor) return

        // Trail
        trail.forEachIndexed { i, p ->
            trailPaint.alpha = p.alpha
            val r = (5.5f - i * 0.28f).coerceAtLeast(1.2f) * density
            canvas.drawCircle(p.x, p.y, r, trailPaint)
        }

        if (rippleAlpha > 0) {
            ripplePaint.alpha = rippleAlpha
            canvas.drawCircle(cursorX, cursorY, rippleRadius, ripplePaint)
        }

        canvas.save()
        canvas.translate(cursorX - arrowSize * 0.22f, cursorY - arrowSize * 0.10f)
        canvas.scale(cursorScale, cursorScale)
        buildArrowPath()
        canvas.drawPath(arrowPath, glowPaint)
        canvas.drawPath(arrowPath, arrowFill)
        canvas.drawPath(arrowPath, arrowStroke)

        // Status tag
        val tw = pillText.measureText(statusTag)
        val padX = 10f * density
        val tagH = 24f * density
        val tagX = arrowSize * 0.82f
        val tagY = arrowSize * 0.10f
        canvas.drawRoundRect(tagX, tagY, tagX + tw + padX * 2, tagY + tagH, tagH / 2, tagH / 2, pillBg)
        canvas.drawRoundRect(tagX, tagY, tagX + tw + padX * 2, tagY + tagH, tagH / 2, tagH / 2, pillBorder)
        canvas.drawText(statusTag, tagX + padX, tagY + tagH * 0.68f, pillText)
        canvas.restore()
    }
}
