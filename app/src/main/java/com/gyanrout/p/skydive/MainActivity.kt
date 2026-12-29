package com.gyanrout.p.skydive

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.gyanrout.p.skydive.service.PAgentForegroundService
import com.gyanrout.p.skydive.ui.OpenAiMinimalDashboard

class MainActivity : ComponentActivity() {

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color.White,
                    onPrimary = Color.Black,
                    secondary = Color(0xFF7DD3FC),
                    background = Color(0xFF0A0A0B),
                    surface = Color(0xFF141416)
                )
            ) {
                OpenAiMinimalDashboard(
                    onSummon = { startAgent(PAgentForegroundService.ACTION_SUMMON) },
                    onTestVoice = { startAgent(PAgentForegroundService.ACTION_TEST_VOICE) },
                    onRunCommand = { cmd ->
                        val intent = Intent(this, PAgentForegroundService::class.java).apply {
                            action = PAgentForegroundService.ACTION_RUN_COMMAND
                            putExtra(PAgentForegroundService.EXTRA_COMMAND, cmd)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
                    },
                    onOpenAccessibility = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    onOpenOverlay = {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    }
                )
            }
        }
    }

    private fun startAgent(action: String) {
        val intent = Intent(this, PAgentForegroundService::class.java).apply { this.action = action }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }
}
