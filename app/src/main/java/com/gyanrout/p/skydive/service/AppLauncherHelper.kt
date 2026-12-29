package com.gyanrout.p.skydive.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object AppLauncherHelper {
    private val aliases = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube"),
        "instagram" to listOf("com.instagram.android"),
        "music" to listOf("com.google.android.apps.youtube.music", "com.spotify.music", "com.vivo.music", "com.android.bbkmusic"),
        "spotify" to listOf("com.spotify.music"),
        "chrome" to listOf("com.android.chrome"),
        "settings" to listOf("com.android.settings"),
        "telegram" to listOf("org.telegram.messenger"),
        "camera" to listOf("com.android.camera", "com.vivo.camera")
    )

    fun launchAppByName(context: Context, spokenName: String): Boolean {
        val pm = context.packageManager
        val q = spokenName.trim().lowercase()
        for ((key, pkgs) in aliases) {
            if (q.contains(key)) {
                for (pkg in pkgs) {
                    val intent = pm.getLaunchIntentForPackage(pkg) ?: continue
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return true
                }
            }
        }
        val main = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(main, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") pm.queryIntentActivities(main, 0)
        }
        val hit = apps.firstOrNull {
            val l = it.loadLabel(pm).toString().lowercase()
            l == q || l.contains(q) || q.contains(l)
        } ?: return false
        val launch = pm.getLaunchIntentForPackage(hit.activityInfo.packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }
}
