package com.gyanrout.p.skydive

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.service.PAgentForegroundService
import com.gyanrout.p.skydive.ui.PyFlagshipScreen

class MainActivity : ComponentActivity() {

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAgent(PAgentForegroundService.ACTION_LISTEN)
    }

    private val notificationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PPreferences.init(this)
        PyChime.init(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF1E90FF),
                    onPrimary = Color.White,
                    secondary = Color(0xFF4DD8FF),
                    background = Color.Black,
                    surface = Color(0xFF12141C),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                PyFlagshipScreen(
                    onListen = { listen() },
                    onRunCommand = { cmd ->
                        val intent = Intent(this, PAgentForegroundService::class.java).apply {
                            action = PAgentForegroundService.ACTION_RUN_COMMAND
                            putExtra(PAgentForegroundService.EXTRA_COMMAND, cmd)
                        }
                        startAgentIntent(intent)
                    },
                    onStop = { startAgent(PAgentForegroundService.ACTION_STOP) },
                    onOpenAccessibility = {
                        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    },
                    onOpenOverlay = {
                        runCatching {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        }
                    },
                    onRequestMic = {
                        if (hasMic()) startAgent(PAgentForegroundService.ACTION_LISTEN)
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                this, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }

    private fun hasMic(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun listen() {
        if (hasMic()) startAgent(PAgentForegroundService.ACTION_LISTEN)
        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startAgent(action: String) {
        val intent = Intent(this, PAgentForegroundService::class.java).apply { this.action = action }
        startAgentIntent(intent)
    }

    private fun startAgentIntent(intent: Intent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
        }
    }
}
