package com.gyanrout.p.skydive.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.gyanrout.p.skydive.agent.NocaAgentEngine
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState
import com.gyanrout.p.skydive.island.OriginIslandController
import com.gyanrout.p.skydive.overlay.POverlayManager
import com.gyanrout.p.skydive.voice.PVoiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PAgentForegroundService : Service() {

    companion object {
        const val ACTION_SUMMON = "com.gyanrout.p.skydive.ACTION_SUMMON"
        const val ACTION_LISTEN = "com.gyanrout.p.skydive.ACTION_LISTEN"
        const val ACTION_RUN_COMMAND = "com.gyanrout.p.skydive.ACTION_RUN_COMMAND"
        const val ACTION_STOP = "com.gyanrout.p.skydive.ACTION_STOP"
        const val ACTION_TEST_CHIME = "com.gyanrout.p.skydive.ACTION_TEST_CHIME"
        const val EXTRA_COMMAND = "extra_command"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var voice: PVoiceController
    private lateinit var engine: NocaAgentEngine

    override fun onCreate() {
        super.onCreate()
        PPreferences.init(this)
        PyChime.init(this)
        voice = PVoiceController(this)
        engine = NocaAgentEngine(this)

        POverlayManager.onMicClicked = { startListening() }
        POverlayManager.onStopClicked = {
            engine.stopCurrentTask()
            voice.stopListening()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = OriginIslandController.buildLiveNotification(
            this, PPreferences.state.value, PPreferences.detail.value
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    OriginIslandController.NOTIFICATION_ID, notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(OriginIslandController.NOTIFICATION_ID, notif)
            }
        }.onFailure {
            runCatching { startForeground(OriginIslandController.NOTIFICATION_ID, notif) }
        }

        when (intent?.action) {
            ACTION_SUMMON -> {
                POverlayManager.showOverlays(this)
                PPreferences.showChime("Py!")
                PyChime.wake()
                OriginIslandController.updateStatus(this, PyState.IDLE, "Py is ready. Tap the orb to talk.", 0f)
            }
            ACTION_LISTEN -> {
                POverlayManager.showOverlays(this)
                startListening()
            }
            ACTION_RUN_COMMAND -> {
                val cmd = intent.getStringExtra(EXTRA_COMMAND).orEmpty()
                if (cmd.isNotBlank()) {
                    POverlayManager.showOverlays(this)
                    scope.launch { engine.executeGoal(cmd) }
                }
            }
            ACTION_STOP -> {
                engine.stopCurrentTask()
                voice.stopListening()
            }
            ACTION_TEST_CHIME -> {
                PPreferences.showChime("Py!")
                PyChime.wake()
            }
        }
        return START_STICKY
    }

    private fun startListening() {
        PPreferences.showChime("Py!")
        PyChime.wake()
        voice.startListening { spoken ->
            PPreferences.addLog("VOICE", spoken)
            scope.launch { engine.executeGoal(spoken) }
        }
    }

    override fun onDestroy() {
        engine.stopCurrentTask()
        voice.destroy()
        POverlayManager.hideOverlays()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
