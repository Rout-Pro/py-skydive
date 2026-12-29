package com.gyanrout.p.skydive.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import com.gyanrout.p.skydive.audio.ChibiSoundEngine
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences

object POverlayManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var arrowView: SkydiveArrowCursorView? = null
    private var orbView: OpenDotsOrbView? = null
    private var islandView: OriginIslandCapsuleView? = null

    var onMicClicked: (() -> Unit)? = null
    var onStopClicked: (() -> Unit)? = null

    fun isOverlayAllowed(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun showOverlays(context: Context) {
        if (!isOverlayAllowed(context)) return
        mainHandler.post {
            val manager = context.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = manager
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
            }

            if (arrowView == null) {
                val av = SkydiveArrowCursorView(context.applicationContext)
                manager.addView(
                    av,
                    WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT,
                        type,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    )
                )
                arrowView = av
            }

            if (islandView == null && PPreferences.originIslandCapsuleEnabled) {
                val iv = OriginIslandCapsuleView(context.applicationContext)
                val dm = context.resources.displayMetrics
                val params = WindowManager.LayoutParams(
                    (dm.widthPixels * 0.64f).toInt().coerceIn(500, 740),
                    (40 * dm.density).toInt(),
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = (10 * dm.density).toInt()
                }
                iv.setOnClickListener { onMicClicked?.invoke() }
                manager.addView(iv, params)
                islandView = iv
            }

            if (orbView == null) {
                val dm = context.resources.displayMetrics
                val size = (72 * dm.density).toInt()
                val ov = OpenDotsOrbView(context.applicationContext)
                val params = WindowManager.LayoutParams(
                    size, size, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.END
                    x = (16 * dm.density).toInt()
                    y = (96 * dm.density).toInt()
                }
                ov.setOnClickListener { onMicClicked?.invoke() }
                ov.setOnLongClickListener {
                    onStopClicked?.invoke()
                    hideOverlays()
                    true
                }
                manager.addView(ov, params)
                ov.playEntrance()
                orbView = ov
            }

            PPreferences.setArrowActive(true)
            ChibiSoundEngine.playSummonChime()
        }
    }

    fun moveArrow(x: Float, y: Float, label: String = "Py", durationMs: Long = 380L) {
        mainHandler.post { arrowView?.moveTo(x, y, label, durationMs) }
    }

    fun pulseTap(label: String = "Tapping") {
        mainHandler.post { arrowView?.playTapPulse(label) }
        ChibiSoundEngine.playTapPop()
    }

    fun setOrbSpeaking(speaking: Boolean) {
        mainHandler.post { orbView?.setSpeaking(speaking) }
    }

    fun updateOriginIsland(state: PIslandState) {
        mainHandler.post { islandView?.setIslandState(state) }
    }

    fun hideOverlays() {
        mainHandler.post {
            val manager = wm ?: return@post
            arrowView?.let { runCatching { manager.removeView(it) } }
            orbView?.let { it.stopAnimations(); runCatching { manager.removeView(it) } }
            islandView?.let { it.release(); runCatching { manager.removeView(it) } }
            arrowView = null; orbView = null; islandView = null
            PPreferences.setArrowActive(false)
        }
    }
}
