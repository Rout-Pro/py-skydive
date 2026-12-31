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
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState
import com.gyanrout.p.skydive.overlay.POverlayManager
import com.gyanrout.p.skydive.service.PAgentForegroundService

object OriginIslandController {
    const val CHANNEL_ID = "py_origin_island"
    const val NOTIFICATION_ID = 9101

    fun ensureNotificationChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Py live status",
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

    fun buildLiveNotification(context: Context, state: PyState, detail: String): Notification {
        ensureNotificationChannel(context)
        val openPi = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            context, 1,
            Intent(context, PAgentForegroundService::class.java).apply {
                action = PAgentForegroundService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_skydive_arrow_tile)
            .setContentTitle(
                when (state) {
                    PyState.LISTENING -> "Py is listening"
                    PyState.THINKING -> "Py is thinking"
                    PyState.WORKING -> "Py is working"
                    PyState.PAUSED -> "Py paused for you"
                    PyState.DONE -> "Py is done"
                    PyState.ERROR -> "Py needs attention"
                    PyState.IDLE -> "Py is ready"
                }
            )
            .setContentText(detail.ifBlank { "Tap the orb or say a command in Py." })
            .setOngoing(state != PyState.IDLE && state != PyState.DONE)
            .setOnlyAlertOnce(true)
            .setColor(Color.parseColor("#1E90FF"))
            .setContentIntent(openPi)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .addAction(Notification.Action.Builder(null, "Stop / Take Over", stopPi).build())

        if (Build.VERSION.SDK_INT >= 36) {
            runCatching {
                builder.javaClass
                    .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                    .invoke(builder, true)
            }.onFailure {
                runCatching {
                    builder.addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
                }
            }
            runCatching {
                builder.javaClass
                    .getMethod("setShortCriticalText", CharSequence::class.java)
                    .invoke(builder, state.label)
            }
        }
        return builder.build()
    }

    fun updateStatus(context: Context, state: PyState, detail: String = "", progress: Float = -1f) {
        val p = when {
            progress >= 0f -> progress
            state == PyState.DONE -> 1f
            state == PyState.IDLE -> 0f
            else -> PPreferences.progress.value
        }
        PPreferences.setStatus(state, detail, p)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIFICATION_ID, buildLiveNotification(context, state, detail)) }
        POverlayManager.updateOriginIsland(state, detail, p)
    }
}
