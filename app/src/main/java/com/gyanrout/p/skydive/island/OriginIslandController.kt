package com.gyanrout.p.skydive.island

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import com.gyanrout.p.skydive.MainActivity
import com.gyanrout.p.skydive.R
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.overlay.POverlayManager

object OriginIslandController {
    const val CHANNEL_ID = "p_skydive_origin_island"
    const val NOTIFICATION_ID = 9101

    fun ensureNotificationChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Py Origin Island Live Status",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    fun buildLiveNotification(context: Context, state: PIslandState, detail: String): Notification {
        ensureNotificationChannel(context)
        val pi = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_skydive_arrow_tile)
            .setContentTitle("Py • ${state.label}")
            .setContentText(detail.ifBlank { "Py is ${state.label.lowercase()}..." })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setColor(Color.parseColor("#7DD3FC"))
            .setContentIntent(pi)
            .setCategory(Notification.CATEGORY_PROGRESS)

        if (Build.VERSION.SDK_INT >= 36) {
            try {
                builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                    .invoke(builder, true)
            } catch (_: Throwable) {
                runCatching { builder.addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) }) }
            }
            try {
                builder.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
                    .invoke(builder, state.label)
            } catch (_: Throwable) {}
        }
        return builder.build()
    }

    fun updateStatus(context: Context, state: PIslandState, detail: String = "") {
        PPreferences.updateIslandState(state)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(NOTIFICATION_ID, buildLiveNotification(context, state, detail))
        } catch (_: SecurityException) {}
        POverlayManager.updateOriginIsland(state)
    }
}
