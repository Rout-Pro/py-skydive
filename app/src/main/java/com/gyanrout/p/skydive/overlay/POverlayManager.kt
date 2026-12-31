package com.gyanrout.p.skydive.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState

/**
 * Overlay windows: full-screen non-touchable arrow cursor + Origin Island pill.
 * No floating orb outside the app (approved flagship preview).
 */
object POverlayManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var arrowView: SkydiveArrowCursorView? = null
    private var islandView: OriginIslandCapsuleView? = null
    private var islandParams: WindowManager.LayoutParams? = null
    private var widthAnimator: ValueAnimator? = null

    var onMicClicked: (() -> Unit)? = null
    var onStopClicked: (() -> Unit)? = null

    fun isOverlayAllowed(context: Context): Boolean = Settings.canDrawOverlays(context)

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }

    fun showOverlays(context: Context) {
        if (!isOverlayAllowed(context)) return
        mainHandler.post {
            val manager = context.applicationContext
                .getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = manager
            val density = context.resources.displayMetrics.density

            if (arrowView == null) {
                val av = SkydiveArrowCursorView(context.applicationContext)
                runCatching {
                    manager.addView(
                        av,
                        WindowManager.LayoutParams(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT,
                            overlayType(),
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                            PixelFormat.TRANSLUCENT
                        )
                    )
                    arrowView = av
                }
            }

            if (islandView == null && PPreferences.islandEnabled) {
                val iv = OriginIslandCapsuleView(context.applicationContext)
                iv.onStopClicked = { onStopClicked?.invoke() }
                iv.onIslandClicked = { resizeIsland() }
                val params = WindowManager.LayoutParams(
                    iv.desiredWidthPx(),
                    (40f * density).toInt(),
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = (10f * density).toInt()
                }
                runCatching {
                    manager.addView(iv, params)
                    islandView = iv
                    islandParams = params
                }
            }
            PPreferences.setArrowActive(arrowView != null)
        }
    }

    private fun resizeIsland() {
        val iv = islandView ?: return
        val params = islandParams ?: return
        val manager = wm ?: return
        val target = iv.desiredWidthPx()
        if (params.width == target) return
        widthAnimator?.cancel()
        widthAnimator = ValueAnimator.ofInt(params.width, target).apply {
            duration = 380L
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { anim ->
                params.width = anim.animatedValue as Int
                runCatching { manager.updateViewLayout(iv, params) }
            }
            start()
        }
    }

    fun moveArrow(x: Float, y: Float, label: String = "Py", durationMs: Long = 420L) {
        mainHandler.post { arrowView?.moveTo(x, y, label, durationMs) }
    }

    fun pulseTap(label: String = "Tapping") {
        mainHandler.post { arrowView?.playTapPulse(label) }
        PyChime.tapPop()
    }

    fun fadeArrow() {
        mainHandler.post { arrowView?.fadeOut() }
    }

    fun updateOriginIsland(state: PyState, detail: String = "", progress: Float = -1f) {
        mainHandler.post {
            val iv = islandView ?: return@post
            val p = if (progress >= 0f) progress else PPreferences.progress.value
            iv.setIslandState(state, detail, p)
            resizeIsland()
            if (state == PyState.DONE || state == PyState.IDLE) {
                mainHandler.postDelayed({
                    iv.setExpanded(false)
                    resizeIsland()
                }, 1800L)
            }
        }
    }

    fun hideOverlays() {
        mainHandler.post {
            val manager = wm ?: return@post
            widthAnimator?.cancel()
            arrowView?.let { runCatching { manager.removeView(it) } }
            islandView?.let { it.release(); runCatching { manager.removeView(it) } }
            arrowView = null
            islandView = null
            islandParams = null
            PPreferences.setArrowActive(false)
        }
    }
}
