package com.gyanrout.p.skydive.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.SafetyGuard
import com.gyanrout.p.skydive.data.UiNodeSnapshot
import com.gyanrout.p.skydive.overlay.POverlayManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class PAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: PAccessibilityService? = null
            private set

        fun isConnected(): Boolean = instance != null
    }

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        PPreferences.addLog("SYSTEM", "Py Screen Control active.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    fun getScreenSize(): Pair<Int, Int> {
        val dm = resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    fun currentPackage(): String = rootInActiveWindow?.packageName?.toString().orEmpty()

    suspend fun captureScreenBase64(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val def = CompletableDeferred<String?>()
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, screenshotExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(res: ScreenshotResult) {
                    try {
                        val hw = Bitmap.wrapHardwareBuffer(res.hardwareBuffer, res.colorSpace)
                        res.hardwareBuffer.close()
                        if (hw != null) {
                            val soft = hw.copy(Bitmap.Config.ARGB_8888, false)
                            hw.recycle()
                            val tw = 720
                            val th = (soft.height * (tw.toFloat() / soft.width)).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(soft, tw, th, true)
                            soft.recycle()
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                            scaled.recycle()
                            def.complete(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                        } else def.complete(null)
                    } catch (_: Exception) {
                        def.complete(null)
                    }
                }

                override fun onFailure(errorCode: Int) { def.complete(null) }
            })
        } catch (_: Exception) {
            def.complete(null)
        }
        return def.await()
    }

    fun dumpUiTree(): List<UiNodeSnapshot> {
        val root = rootInActiveWindow ?: return emptyList()
        val (w, h) = getScreenSize()
        val list = mutableListOf<UiNodeSnapshot>()
        var idx = 1
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || list.size >= 90) return
            val r = Rect()
            n.getBoundsInScreen(r)
            val t = n.text?.toString()?.trim().orEmpty()
            val d = n.contentDescription?.toString()?.trim().orEmpty()
            if ((n.isClickable || n.isEditable || n.isScrollable || t.isNotEmpty() || d.isNotEmpty()) &&
                r.width() > 4 && r.height() > 4
            ) {
                list.add(
                    UiNodeSnapshot(
                        id = idx++,
                        text = t.take(80),
                        contentDesc = d.take(80),
                        className = n.className?.toString()?.substringAfterLast('.') ?: "View",
                        clickable = n.isClickable,
                        editable = n.isEditable,
                        scrollable = n.isScrollable,
                        centerXNorm = ((r.centerX().toFloat() / w.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000),
                        centerYNorm = ((r.centerY().toFloat() / h.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                    )
                )
            }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        return list
    }

    /** Sensitive phrase visible on screen right now, if any. */
    fun sensitiveScreenHit(): String? {
        val nodes = dumpUiTree()
        val joined = nodes.joinToString(" ") { it.text + " " + it.contentDesc }
        return SafetyGuard.sensitiveHit(joined)
    }

    suspend fun tapNormalized(xNorm: Int, yNorm: Int, label: String = "Tapping"): Boolean {
        val (w, h) = getScreenSize()
        return tapPixels((xNorm.coerceIn(0, 1000) / 1000f) * w, (yNorm.coerceIn(0, 1000) / 1000f) * h, label)
    }

    suspend fun tapPixels(x: Float, y: Float, label: String = "Tapping"): Boolean {
        POverlayManager.moveArrow(x, y, label, 420L)
        delay(450L)
        POverlayManager.pulseTap(label)
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 70L))
            .build()
        return dispatchGestureSuspend(gesture)
    }

    suspend fun longPressNormalized(xNorm: Int, yNorm: Int): Boolean {
        val (w, h) = getScreenSize()
        val x = (xNorm.coerceIn(0, 1000) / 1000f) * w
        val y = (yNorm.coerceIn(0, 1000) / 1000f) * h
        POverlayManager.moveArrow(x, y, "Holding", 420L)
        delay(450L)
        POverlayManager.pulseTap("Holding")
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 650L))
            .build()
        return dispatchGestureSuspend(gesture)
    }

    suspend fun swipeNormalized(sxN: Int, syN: Int, exN: Int, eyN: Int, ms: Long = 380L): Boolean {
        val (w, h) = getScreenSize()
        val sx = (sxN.coerceIn(0, 1000) / 1000f) * w
        val sy = (syN.coerceIn(0, 1000) / 1000f) * h
        val ex = (exN.coerceIn(0, 1000) / 1000f) * w
        val ey = (eyN.coerceIn(0, 1000) / 1000f) * h
        POverlayManager.moveArrow(sx, sy, "Swiping", 240L)
        delay(260L)
        POverlayManager.moveArrow(ex, ey, "Swiping", ms)
        val path = Path().apply { moveTo(sx, sy); lineTo(ex, ey) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, ms.coerceIn(150L, 1200L)))
            .build()
        return dispatchGestureSuspend(gesture)
    }

    suspend fun scrollScreen(down: Boolean): Boolean {
        // Try a real scroll action on a scrollable node first.
        val root = rootInActiveWindow
        val scrollable = root?.let { findScrollable(it) }
        if (scrollable != null) {
            val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (scrollable.performAction(action)) return true
        }
        return if (down) swipeNormalized(500, 760, 500, 300, 420L)
        else swipeNormalized(500, 300, 500, 760, 420L)
    }

    suspend fun typeText(text: String, xNorm: Int? = null, yNorm: Int? = null): Boolean {
        if (SafetyGuard.sensitiveHit(text) != null) return false
        if (xNorm != null && yNorm != null) {
            tapNormalized(xNorm, yNorm, "Typing")
            delay(300L)
        }
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(root) ?: return false
        if (focused.isPassword) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("PyInput", text))
        return focused.performAction(AccessibilityNodeInfo.ACTION_PASTE)
    }

    suspend fun tapByLabel(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = root.findAccessibilityNodeInfosByText(label)?.firstOrNull()
            ?: dumpUiTree().firstOrNull {
                it.text.equals(label, true) || it.contentDesc.equals(label, true)
            }?.let { snap ->
                return tapNormalized(snap.centerXNorm, snap.centerYNorm, "Touching")
            }
            ?: return false
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.width() <= 0) return false
        return tapPixels(r.centerX().toFloat(), r.centerY().toFloat(), "Touching")
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun pressRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    private fun findEditable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isEditable && n.isVisibleToUser && !n.isPassword) return n
        for (i in 0 until n.childCount) findEditable(n.getChild(i))?.let { return it }
        return null
    }

    private fun findScrollable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isScrollable && n.isVisibleToUser) return n
        for (i in 0 until n.childCount) findScrollable(n.getChild(i))?.let { return it }
        return null
    }

    private suspend fun dispatchGestureSuspend(g: GestureDescription): Boolean {
        val def = CompletableDeferred<Boolean>()
        val ok = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(gd: GestureDescription?) { def.complete(true) }
            override fun onCancelled(gd: GestureDescription?) { def.complete(false) }
        }, null)
        return if (ok) def.await() else false
    }
}
