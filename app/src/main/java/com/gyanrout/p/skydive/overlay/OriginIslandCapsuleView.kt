package com.gyanrout.p.skydive.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.gyanrout.p.skydive.data.PyState

/**
 * Origin Island live pill (overlay): Py arrow + camera dot at rest; while Py
 * works it widens with status + progress; tap expands Stop / Take Over.
 */
class OriginIslandCapsuleView(context: Context) : View(context) {

    var onStopClicked: (() -> Unit)? = null
    var onIslandClicked: (() -> Unit)? = null

    private var state: PyState = PyState.IDLE
    private var detail: String = ""
    private var progress: Float = 0f
    var expanded: Boolean = false
        private set

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A0A0C") }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3D9BFF") }
    private val camPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E1E26") }
    private val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CFE6FF")
        textSize = dp(12.5f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stopBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3B30") }
    private val stopText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(12f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val arrowPath = Path()
    private val stopRect = RectF()

    fun setIslandState(newState: PyState, newDetail: String = "", newProgress: Float = progress) {
        state = newState
        if (newDetail.isNotBlank()) detail = newDetail
        progress = newProgress.coerceIn(0f, 1f)
        if (newState == PyState.WORKING || newState == PyState.THINKING || newState == PyState.PAUSED) {
            expanded = true
        }
        if (newState == PyState.IDLE || newState == PyState.DONE) {
            // keep expanded briefly; manager collapses
        }
        invalidate()
    }

    fun setExpanded(value: Boolean) {
        expanded = value
        invalidate()
    }

    fun release() {}

    /** Width the manager should give this pill for the current state. */
    fun desiredWidthPx(): Int {
        val busy = state == PyState.LISTENING || state == PyState.THINKING ||
            state == PyState.WORKING || state == PyState.PAUSED
        val wDp = when {
            expanded && busy -> 340f
            busy -> 250f
            else -> 86f
        }
        val maxW = resources.displayMetrics.widthPixels - dp(24f).toInt()
        return dp(wDp).toInt().coerceAtMost(maxW)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            if (expanded && stopRect.contains(event.x, event.y)) {
                onStopClicked?.invoke()
            } else {
                expanded = !expanded
                invalidate()
                onIslandClicked?.invoke()
            }
            performClick()
            return true
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val rect = RectF(dp(1f), dp(1f), w - dp(1f), h - dp(1f))
        canvas.drawRoundRect(rect, h / 2f, h / 2f, bgPaint)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, borderPaint)

        val cy = h / 2f
        // Py arrow mark
        val s = dp(19f) / 100f
        arrowPath.reset()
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
        canvas.save()
        canvas.translate(dp(13f), cy - dp(9.5f))
        canvas.drawPath(arrowPath, arrowPaint)
        canvas.restore()

        // Camera dot (vivo punch-hole feel)
        canvas.drawCircle(dp(44f), cy, dp(5.5f), camPaint)

        val busy = state == PyState.LISTENING || state == PyState.THINKING ||
            state == PyState.WORKING || state == PyState.PAUSED
        if (!busy && !expanded) {
            stopRect.setEmpty()
            return
        }

        val label = when (state) {
            PyState.LISTENING -> "Py is listening"
            PyState.THINKING -> "Py is thinking"
            PyState.WORKING -> "Py is working"
            PyState.PAUSED -> "Paused for you"
            PyState.DONE -> "Done"
            PyState.ERROR -> "Needs attention"
            PyState.IDLE -> "Py is ready"
        }
        var x = dp(58f)
        canvas.drawText(label, x, cy + dp(4.5f), statusPaint)
        x += statusPaint.measureText(label) + dp(10f)

        if (expanded && busy) {
            // Stop / Take Over button at the right end
            val btnW = dp(118f)
            stopRect.set(w - btnW - dp(6f), dp(6f), w - dp(6f), h - dp(6f))
            canvas.drawRoundRect(stopRect, stopRect.height() / 2f, stopRect.height() / 2f, stopBg)
            canvas.drawText(
                "Stop / Take Over",
                stopRect.centerX(), stopRect.centerY() + dp(4.2f), stopText
            )
            // Progress bar between label and button
            val barEnd = stopRect.left - dp(10f)
            if (barEnd > x + dp(24f)) drawProgress(canvas, x, barEnd, cy)
        } else {
            stopRect.setEmpty()
            val barEnd = w - dp(16f)
            if (barEnd > x + dp(24f)) drawProgress(canvas, x, barEnd, cy)
        }
    }

    private fun drawProgress(canvas: Canvas, startX: Float, endX: Float, cy: Float) {
        val barH = dp(4f)
        val track = RectF(startX, cy - barH / 2f, endX, cy + barH / 2f)
        canvas.drawRoundRect(track, barH / 2f, barH / 2f, trackPaint)
        val fillW = (endX - startX) * progress.coerceIn(0.04f, 1f)
        barPaint.shader = LinearGradient(
            startX, 0f, endX, 0f,
            intArrayOf(Color.parseColor("#00AAFF"), Color.parseColor("#6EE7FF")),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(
            RectF(startX, cy - barH / 2f, startX + fillW, cy + barH / 2f),
            barH / 2f, barH / 2f, barPaint
        )
    }

    fun animateProgressTo(target: Float) {
        ValueAnimator.ofFloat(progress, target).apply {
            duration = 320L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
}
