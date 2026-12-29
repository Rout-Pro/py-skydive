package com.gyanrout.p.skydive.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.gyanrout.p.skydive.agent.NocaAgentEngine
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences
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
        const val ACTION_RUN_COMMAND = "com.gyanrout.p.skydive.ACTION_RUN_COMMAND"
        const val ACTION_TEST_VOICE = "com.gyanrout.p.skydive.ACTION_TEST_VOICE"
        const val EXTRA_COMMAND = "extra_command"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var voice: PVoiceController
    private lateinit var engine: NocaAgentEngine

    override fun onCreate() {
        super.onCreate()
        voice = PVoiceController(this)
        engine = NocaAgentEngine(this, voice)

        POverlayManager.onMicClicked = {
            OriginIslandController.updateStatus(this, PIslandState.LISTENING, "Listening...")
            voice.startListening { spoken ->
                PPreferences.addLog("VOICE", spoken)
                scope.launch { engine.executeGoal(spoken) }
            }
        }
        POverlayManager.onStopClicked = {
            engine.stopCurrentTask()
            OriginIslandController.updateStatus(this, PIslandState.IDLE, "Stopped")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = OriginIslandController.buildLiveNotification(this, PIslandState.IDLE, "Py is ready")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(OriginIslandController.NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(OriginIslandController.NOTIFICATION_ID, notif)
        }

        when (intent?.action) {
            ACTION_SUMMON -> {
                POverlayManager.showOverlays(this)
                OriginIslandController.updateStatus(this, PIslandState.LISTENING, "Say your command")
                voice.speak("Hi Gyan ji! Main Py hoon, batao kya karna hai?")
            }
            ACTION_RUN_COMMAND -> {
                val cmd = intent.getStringExtra(EXTRA_COMMAND).orEmpty()
                if (cmd.isNotBlank()) {
                    POverlayManager.showOverlays(this)
                    scope.launch { engine.executeGoal(cmd) }
                }
            }
            ACTION_TEST_VOICE -> {
                voice.speak("Hi Gyan ji! Main Py hoon, aapki anime voice ready hai!")
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        engine.stopCurrentTask()
        voice.destroy()
        POverlayManager.hideOverlays()
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
