package com.gyanrout.p.skydive.agent

import android.content.Context
import android.media.AudioManager
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.NocaAction
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState
import com.gyanrout.p.skydive.data.SafetyGuard
import com.gyanrout.p.skydive.island.OriginIslandController
import com.gyanrout.p.skydive.overlay.POverlayManager
import com.gyanrout.p.skydive.service.AppLauncherHelper
import com.gyanrout.p.skydive.service.HardwareControlHelper
import com.gyanrout.p.skydive.service.PAccessibilityService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * Py task engine.
 * 1) Local commands run instantly, no key needed.
 * 2) Everything else goes to the BYOK planner: screen controls (+ screenshot
 *    for vision providers) -> one action JSON -> execute -> verify loop.
 * 3) Safety pause before payment / OTP / password / PIN / delete, always.
 */
class NocaAgentEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val planner = NocaPlannerClient()
    private var job: Job? = null

    val isRunning: Boolean get() = job?.isActive == true

    fun stopCurrentTask(reason: String = "Stopped. Control is back with you.") {
        val wasRunning = isRunning
        job?.cancel()
        job = null
        POverlayManager.fadeArrow()
        OriginIslandController.updateStatus(context, PyState.IDLE, reason, 0f)
        if (wasRunning) {
            PPreferences.showChime("Py?")
            PyChime.paused()
        }
    }

    fun executeGoal(rawGoal: String) {
        val goal = rawGoal.trim()
        if (goal.isBlank()) return
        job?.cancel()
        job = scope.launch {
            try {
                runGoal(goal)
            } catch (_: CancellationException) {
                PPreferences.addLog("SYSTEM", "Task cancelled by user.")
            } catch (e: Exception) {
                val msg = e.message ?: "Something went wrong. Nothing else was tapped."
                OriginIslandController.updateStatus(context, PyState.ERROR, msg, 0f)
                PPreferences.addTask(goal, msg, "Failed")
                PPreferences.showChime("Py?")
                PyChime.error()
            }
        }
    }

    private suspend fun runGoal(goal: String) {
        PPreferences.addLog("SESSION", "Goal: $goal")
        OriginIslandController.updateStatus(context, PyState.WORKING, "Py is working: $goal", 0.08f)

        // Safety first: sensitive commands never run automatically.
        if (SafetyGuard.isSensitiveCommand(goal)) {
            pauseTask(goal, "Paused before a sensitive step. Payment, OTP, password and delete actions are always yours, Gyan.")
            return
        }

        // 1) Local instant commands (no API key needed).
        if (tryLocalCommand(goal)) return

        // 2) Planner needs Accessibility + a BYOK key.
        val service = PAccessibilityService.instance
        if (service == null) {
            val msg = "Turn on Py Screen Control in Settings > Accessibility, then ask again. Local commands like \"open WhatsApp\" still work."
            OriginIslandController.updateStatus(context, PyState.PAUSED, msg, 0f)
            PPreferences.addTask(goal, msg, "Paused")
            PPreferences.showChime("Py?")
            PyChime.paused()
            return
        }
        if (!PPreferences.anyKeyConfigured()) {
            val msg = "AI planner NOT CONFIGURED. Add your Gemini, Groq or OpenRouter key in AI Brain. Local commands still work without a key."
            OriginIslandController.updateStatus(context, PyState.PAUSED, msg, 0f)
            PPreferences.addTask(goal, msg, "Paused")
            PPreferences.showChime("Py?")
            PyChime.paused()
            return
        }

        plannerLoop(goal, service)
    }

    private fun pauseTask(goal: String, message: String) {
        OriginIslandController.updateStatus(context, PyState.PAUSED, message, 0f)
        PPreferences.addTask(goal, message, "Paused")
        PPreferences.showChime("Py?")
        PyChime.paused()
        POverlayManager.fadeArrow()
    }

    private fun finishTask(goal: String, message: String) {
        OriginIslandController.updateStatus(context, PyState.DONE, message, 1f)
        PPreferences.addTask(goal, message, "Done")
        PPreferences.showChime("Py-py!")
        PyChime.done()
        POverlayManager.fadeArrow()
    }

    /** Returns true when the command was handled locally. */
    private suspend fun tryLocalCommand(goal: String): Boolean {
        val lower = goal.lowercase().trim().trimEnd('.', '!')

        // Open app
        val openMatch = Regex("""^(?:open|kholo|launch|start)\s+(.+)$""").find(lower)
        if (openMatch != null) {
            val app = openMatch.groupValues[1].trim()
            OriginIslandController.updateStatus(context, PyState.WORKING, "Opening $app", 0.4f)
            if (AppLauncherHelper.launchAppByName(context, app)) {
                delay(900L)
                finishTask(goal, "Opened $app.")
            } else {
                val msg = "Could not find an app called \"$app\" on this phone."
                OriginIslandController.updateStatus(context, PyState.ERROR, msg, 0f)
                PPreferences.addTask(goal, msg, "Failed")
                PyChime.error()
            }
            return true
        }

        // Alarm: "set an alarm for 7 am" / "alarm 7:30 pm"
        val alarmMatch = Regex("""alarm.*?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""").find(lower)
        if (lower.contains("alarm") && alarmMatch != null) {
            var hour = alarmMatch.groupValues[1].toIntOrNull() ?: 7
            val minute = alarmMatch.groupValues[2].toIntOrNull() ?: 0
            val ampm = alarmMatch.groupValues[3]
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            val ok = HardwareControlHelper.setAlarm(context, hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            if (ok) finishTask(goal, "Alarm screen opened for ${hour}:${minute.toString().padStart(2, '0')}. Confirm it there.")
            else {
                OriginIslandController.updateStatus(context, PyState.ERROR, "No clock app answered the alarm request.", 0f)
                PPreferences.addTask(goal, "No clock app answered.", "Failed")
                PyChime.error()
            }
            return true
        }

        when {
            lower.contains("flashlight") || lower.contains("torch") -> {
                val turnOn = !(lower.contains("off") || lower.contains("band"))
                val ok = HardwareControlHelper.setFlashlight(context, turnOn)
                if (ok) finishTask(goal, if (turnOn) "Flashlight on." else "Flashlight off.")
                else {
                    OriginIslandController.updateStatus(context, PyState.ERROR, "Flashlight could not be switched on this phone.", 0f)
                    PPreferences.addTask(goal, "Flashlight unavailable.", "Failed")
                    PyChime.error()
                }
                return true
            }
            lower.contains("wi-fi") || lower.contains("wifi") -> {
                HardwareControlHelper.openWifiPanel(context)
                finishTask(goal, "Wi-Fi panel opened. Android asks you to flip the switch yourself.")
                return true
            }
            lower.contains("take a photo") || lower == "camera" || lower.contains("open camera") -> {
                if (HardwareControlHelper.openCamera(context)) finishTask(goal, "Camera opened. The shutter tap is yours.")
                else {
                    OriginIslandController.updateStatus(context, PyState.ERROR, "Camera could not be opened.", 0f)
                    PPreferences.addTask(goal, "Camera unavailable.", "Failed")
                    PyChime.error()
                }
                return true
            }
            lower.contains("play music") || lower == "music" -> {
                if (AppLauncherHelper.launchAppByName(context, "music")) finishTask(goal, "Music app opened.")
                else {
                    OriginIslandController.updateStatus(context, PyState.ERROR, "No music app found on this phone.", 0f)
                    PPreferences.addTask(goal, "No music app found.", "Failed")
                    PyChime.error()
                }
                return true
            }
            lower.contains("brightness") -> {
                HardwareControlHelper.openDisplaySettings(context)
                finishTask(goal, "Display settings opened. Py cannot change brightness silently without system permission.")
                return true
            }
            lower.contains("volume up") || lower.contains("louder") -> {
                HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_RAISE)
                finishTask(goal, "Volume up.")
                return true
            }
            lower.contains("volume down") || lower.contains("quieter") -> {
                HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_LOWER)
                finishTask(goal, "Volume down.")
                return true
            }
        }

        // Screen navigation locals need Accessibility.
        val service = PAccessibilityService.instance ?: return false
        when {
            lower == "back" || lower == "go back" || lower == "piche" -> {
                service.pressBack(); finishTask(goal, "Went back."); return true
            }
            lower == "home" || lower == "go home" -> {
                service.pressHome(); finishTask(goal, "Home screen."); return true
            }
            lower.contains("recent") -> {
                service.pressRecents(); finishTask(goal, "Recent apps opened."); return true
            }
            lower.contains("scroll down") || lower == "scroll" -> {
                service.scrollScreen(down = true); finishTask(goal, "Scrolled down."); return true
            }
            lower.contains("scroll up") -> {
                service.scrollScreen(down = false); finishTask(goal, "Scrolled up."); return true
            }
            lower.startsWith("type ") -> {
                val text = goal.substring(5).trim()
                if (SafetyGuard.sensitiveHit(text) != null) {
                    pauseTask(goal, "Paused: that text looks sensitive. Typing secrets is always yours.")
                    return true
                }
                val ok = service.typeText(text)
                if (ok) finishTask(goal, "Typed into the focused field.")
                else {
                    OriginIslandController.updateStatus(context, PyState.PAUSED, "No text field is focused. Tap a field first, then ask Py to type.", 0f)
                    PPreferences.addTask(goal, "No focused text field.", "Paused")
                    PyChime.paused()
                }
                return true
            }
            lower.startsWith("tap ") || lower.startsWith("click ") -> {
                val label = goal.substringAfter(' ').trim()
                val hit = service.sensitiveScreenHit()
                if (hit != null) {
                    pauseTask(goal, "Paused at a sensitive screen ($hit). This step is yours, Gyan.")
                    return true
                }
                val ok = service.tapByLabel(label)
                if (ok) finishTask(goal, "Tapped \"$label\".")
                else {
                    OriginIslandController.updateStatus(context, PyState.PAUSED, "Could not find \"$label\" on this screen.", 0f)
                    PPreferences.addTask(goal, "Control not found: $label", "Paused")
                    PyChime.paused()
                }
                return true
            }
        }
        return false
    }

    private suspend fun plannerLoop(goal: String, service: PAccessibilityService) {
        val history = mutableListOf<String>()
        var lastSignature = ""
        var repeatCount = 0

        for (step in 1..12) {
            coroutineContext.ensureActive()

            // Safety scan before every planner step.
            val hit = service.sensitiveScreenHit()
            if (hit != null) {
                pauseTask(goal, "Paused at a sensitive screen ($hit). Py never enters payment, OTP or password details.")
                return
            }

            OriginIslandController.updateStatus(
                context, PyState.THINKING, "Py is thinking (step $step)",
                0.1f + step * 0.06f
            )
            val nodes = service.dumpUiTree()
            val shot = runCatching { service.captureScreenBase64() }.getOrNull()

            val action = try {
                planner.planNextAction(goal, step, history, nodes, shot)
            } catch (e: PlannerException) {
                if (e.message == "NOT CONFIGURED") {
                    pauseTask(goal, "AI planner NOT CONFIGURED. Add your key in AI Brain.")
                } else {
                    OriginIslandController.updateStatus(context, PyState.ERROR, e.message ?: "Planner error.", 0f)
                    PPreferences.addTask(goal, e.message ?: "Planner error.", "Failed")
                    PyChime.error()
                }
                return
            }

            PPreferences.addLog("PLAN", "${action.action}: ${action.thought.orEmpty()}")
            history.add("${action.action}(${action.x},${action.y},${action.targetLabel.orEmpty()})")

            // Verify loop guard: same action + same screen twice = stop honestly.
            val signature = history.last() + "|" + service.currentPackage() + "|" +
                nodes.take(8).joinToString(",") { it.text }
            if (signature == lastSignature) {
                repeatCount++
                if (repeatCount >= 2) {
                    pauseTask(goal, "Py stopped because the screen is not changing. Take over from here, Gyan.")
                    return
                }
            } else {
                repeatCount = 0
                lastSignature = signature
            }

            val finished = perform(goal, service, action)
            if (finished) return
            delay(650L)
        }
        pauseTask(goal, "Py reached the 12-step limit for one command. Ask again to continue from here.")
    }

    /** Returns true when the task is finished (done or paused). */
    private suspend fun perform(goal: String, service: PAccessibilityService, a: NocaAction): Boolean {
        coroutineContext.ensureActive()
        OriginIslandController.updateStatus(
            context, PyState.WORKING,
            a.message?.ifBlank { null } ?: "Py is working: ${a.action.replace('_', ' ')}",
            (PPreferences.progress.value + 0.05f).coerceAtMost(0.92f)
        )
        when (a.action.lowercase()) {
            "tap", "click" -> {
                val hit = service.sensitiveScreenHit()
                if (hit != null) {
                    pauseTask(goal, "Paused at a sensitive screen ($hit). This step is yours, Gyan.")
                    return true
                }
                val ok = when {
                    !a.targetLabel.isNullOrBlank() -> service.tapByLabel(a.targetLabel)
                    a.x != null && a.y != null -> service.tapNormalized(a.x, a.y, "Tapping")
                    else -> false
                }
                if (!ok) PPreferences.addLog("VERIFY", "Tap target not found; replanning.")
            }
            "long_press" -> {
                if (a.x != null && a.y != null) service.longPressNormalized(a.x, a.y)
                else if (!a.targetLabel.isNullOrBlank()) service.tapByLabel(a.targetLabel)
            }
            "type" -> {
                val text = a.text.orEmpty()
                if (SafetyGuard.sensitiveHit(text) != null) {
                    pauseTask(goal, "Paused: Py never types passwords, OTPs or payment details.")
                    return true
                }
                val ok = service.typeText(text, a.x, a.y)
                if (!ok) PPreferences.addLog("VERIFY", "Typing failed; replanning.")
            }
            "swipe" -> service.swipeNormalized(a.x ?: 500, a.y ?: 760, a.endX ?: 500, a.endY ?: 300)
            "scroll_down" -> service.scrollScreen(down = true)
            "scroll_up" -> service.scrollScreen(down = false)
            "open_app" -> {
                val app = a.appName.orEmpty()
                if (!AppLauncherHelper.launchAppByName(context, app)) {
                    pauseTask(goal, "Could not find an app called \"$app\" on this phone.")
                    return true
                }
                delay(1100L)
            }
            "flashlight_on" -> HardwareControlHelper.setFlashlight(context, true)
            "flashlight_off" -> HardwareControlHelper.setFlashlight(context, false)
            "volume_up" -> HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_RAISE)
            "volume_down" -> HardwareControlHelper.adjustVolume(context, AudioManager.ADJUST_LOWER)
            "back" -> service.pressBack()
            "home" -> service.pressHome()
            "recents" -> service.pressRecents()
            "wait" -> delay((a.durationMs ?: 900L).coerceIn(200L, 4000L))
            "pause" -> {
                pauseTask(goal, a.message?.ifBlank { null } ?: "Paused. This step is yours, Gyan.")
                return true
            }
            "done" -> {
                finishTask(goal, a.message?.ifBlank { null } ?: "Done: $goal")
                return true
            }
            else -> {
                pauseTask(goal, "The planner asked for an unknown action (${a.action}). Nothing else was tapped.")
                return true
            }
        }
        return false
    }
}
