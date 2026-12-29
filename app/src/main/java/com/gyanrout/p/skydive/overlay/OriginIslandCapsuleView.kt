package com.gyanrout.p.skydive.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import com.gyanrout.p.skydive.data.PIslandState
import kotlin.math.sin

class OriginIslandCapsuleView(context: Context) : View(context) {

    private var state: PIslandState = PIslandState.IDLE
    private var pulsePhase = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(42, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 33f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#7DD3FC")
        textSize = 29f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#7DD3FC")
    }

    private val pulseAnim = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener { pulsePhase = it.animatedValue as Float; invalidate() }
    }

    init { pulseAnim.start() }

    fun setIslandState(newState: PIslandState) {
        state = newState
        val col = if (newState == PIslandState.DONE) Color.parseColor("#34D399") else Color.parseColor("#7DD3FC")
        statusPaint.color = col
        dotPaint.color = col
        invalidate()
    }

    fun release() { pulseAnim.cancel() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val rect = RectF(3f, 3f, w - 3f, h - 3f)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, bgPaint)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, borderPaint)

        val cy = h / 2f
        val orbCx = 36f
        orbPaint.shader = RadialGradient(
            orbCx - 5f, cy - 5f, 22f,
            intArrayOf(Color.WHITE, Color.parseColor("#38BDF8"), Color.parseColor("#1D4ED8")),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(orbCx, cy, 15f, orbPaint)
        canvas.drawText("Py", 60f, cy + 11f, namePaint)

        dotPaint.alpha = (130 + (sin(pulsePhase) * 120).toInt()).coerceIn(60, 255)
        canvas.drawCircle(w - 24f, cy, 6.5f, dotPaint)
        canvas.drawText(state.label, w - 42f, cy + 10f, statusPaint)
    }
}
