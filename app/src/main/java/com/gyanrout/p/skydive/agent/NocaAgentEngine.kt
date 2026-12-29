package com.gyanrout.p.skydive.agent

import android.content.Context
import android.media.AudioManager
import com.gyanrout.p.skydive.audio.ChibiSoundEngine
import com.gyanrout.p.skydive.data.NocaAction
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.island.OriginIslandController
import com.gyanrout.p.skydive.service.AppLauncherHelper
import com.gyanrout.p.skydive.service.HardwareControlHelper
import com.gyanrout.p.skydive.service.PAccessibilityService
import com.gyanrout.p.skydive.voice.PVoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NocaAgentEngine(
    private val context: Context,
    private val voice: PVoiceController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val planner = NocaPlannerClient()
    private var job: Job? = null

    fun stopCurrentTask() { job?.cancel(); job = null }

    fun executeGoal(rawGoal: String) {
        job?.cancel()
        job = scope.launch {
            val lower = rawGoal.trim().lowercase()

            // Instant Jarvis Hardware Commands (zero LLM latency!)
            if (lower.contains("flashlight") || lower.contains("torch")) {
                val turnOn = !lower.contains("off") && !lower.contains("band")
                HardwareControlHelper.setFlashlight(context, turnOn)
                OriginIslandController.updateStatus(context, PIslandState.DONE, if (turnOn) "Flashlight ON" else "Flashlight OFF")
                voice.speak(if (turnOn) "Flashlight on kar diya hai, Gyan ji!" else "Flashlight band kar diya hai.")
                PPreferences.addLog("HARDWARE", "Flashlight -> $turnOn")
                return@launch
            }

            val service = PAccessibilityService.instance
            if (service == null) {
                OriginIslandController.updateStatus(context, PIslandState.ERROR, "Enable Accessibility")
                voice.speak("Please Py Accessibility Service enable kar dijiye.")
                return@launch
            }

            PPreferences.addLog("SESSION", "Goal received -> \"$rawGoal\"")
            val steps = BixbyRoutinePlanner.parseChainedCommand(rawGoal)
            PPreferences.addLog("CHAIN", "Parsed ${steps.size} execution step(s)")
            try {
                for ((idx, st) in steps.withIndex()) {
                    PPreferences.addLog("STEP", "[${idx + 1}/${steps.size}] ${st.instruction}")
                    runSubGoal(service, st.instruction)
                    delay(400L)
                }
                OriginIslandController.updateStatus(context, PIslandState.DONE, "Complete")
                ChibiSoundEngine.playDoneChime()
            } catch (_: CancellationException) {
                PPreferences.addLog("SYSTEM", "Cancelled")
            } catch (e: Exception) {
                PPreferences.addLog("ERROR", e.message ?: "Error")
                OriginIslandController.updateStatus(context, PIslandState.ERROR, "Check API key")
            }
        }
    }

    private suspend fun runSubGoal(service: PAccessibilityService, subGoal: String) {
        val openMatch = Regex("""(?i)^(?:open|kholo|launch)\s+([a-zA-Z0-9 ]+)$""").find(subGoal.trim())
        if (openMatch != null) {
            val app = openMatch.groupValues[1].trim()
            OriginIslandController.updateStatus(context, PIslandState.WORKING, "Opening $app")
            if (AppLauncherHelper.launchAppByName(context, app)) {
                delay(1100L)
                return
            }
        }

        val history = mutableListOf<String>()
        val profile = PPreferences.getAutofillProfile()

        for (step in 1..20) {
            OriginIslandController.updateStatus(context, PIslandState.SEEING, "Seeing screen")
            val shot = service.captureScreenBase64()
            val nodes = service.dumpUiTree()

            OriginIslandController.updateStatus(context, PIslandState.THINKING, "Planning step $step")
            val act = planner.planNextAction(subGoal, step, history, nodes, shot, profile)
            history.add("${act.action}(${act.x},${act.y})")
            PPreferences.addLog("PLAN", "${act.action}: ${act.thought.orEmpty()}")

            if (perform(service, act)) return
            delay(act.durationMs ?: 650L)
        }
    }

    private suspend fun perform(service: PAccessibilityService, a: NocaAction): Boolean {
        when (a.action.lowercase()) {
            "tap", "click" -> {
                OriginIslandController.updateStatus(context, PIslandState.TAPPING, "Tapping")
                if (a.x != null && a.y != null) service.tapNormalized(a.x, a.y, "Tapping")
                else if (!a.targetLabel.isNullOrBlank()) service.tapByLabel(a.targetLabel)
            }
            "type" -> {
                OriginIslandController.updateStatus(context, PIslandState.TYPING, "Typing")
                service.typeText(a.text.orEmpty(), a.x, a.y)
            }
            "swipe" -> {
                OriginIslandController.updateStatus(context, PIslandState.SWIPING, "Swiping")
                service.swipeNormalized(a.x ?: 500, a.y ?: 750, a.endX ?: 500, a.endY ?: 250)
            }
            "open_app" -> {
                OriginIslandController.updateStatus(context, PIslandState.WORKING, "Opening ${a.appName}")
                AppLauncherHelper.launchAppByName(context, a.appName.orEmpty())
                delay(1100L)
            }
            "flashlight_on" -> HardwareControlHelper.setFlashlight(context, true)
            "flashlight_off" -> HardwareControlHelper.setFlashlight(context, false)
            "volume_up" -> HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_RAISE)
            "volume_down" -> HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_LOWER)
            "back" -> service.pressBack()
            "home" -> service.pressHome()
            "recents" -> service.pressRecents()
            "wait" -> delay(a.durationMs ?: 1000L)
            "speak" -> {
                OriginIslandController.updateStatus(context, PIslandState.SPEAKING, "Speaking")
                voice.speak(a.speakText ?: a.text.orEmpty())
                return true
            }
            "done" -> {
                if (!a.speakText.isNullOrBlank()) voice.speak(a.speakText)
                return true
            }
        }
        return false
    }
}
