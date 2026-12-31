package com.gyanrout.p.skydive.data

import kotlinx.serialization.Serializable

enum class PyState(val label: String) {
    IDLE("Ready"),
    LISTENING("Py is listening"),
    THINKING("Py is thinking"),
    WORKING("Py is working"),
    PAUSED("Paused for you"),
    DONE("Done"),
    ERROR("Needs attention")
}

/** Back-compat alias used by older call sites. */
typealias PIslandState = PyState

enum class RouteMode(val id: String, val label: String) {
    SMART("smart", "Smart routing"),
    FAST("fast", "Fast only"),
    VISION("vision", "Vision only");

    companion object {
        fun fromId(id: String): RouteMode = entries.firstOrNull { it.id == id } ?: SMART
    }
}

enum class ApiProvider(
    val id: String,
    val label: String,
    val subtitle: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<String>,
    val vision: Boolean
) {
    GEMINI(
        "gemini", "Google Gemini", "Vision + reasoning · 2.5 Flash / Pro",
        "https://generativelanguage.googleapis.com/v1beta/openai/",
        "gemini-2.5-flash",
        listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"),
        vision = true
    ),
    GROQ(
        "groq", "Groq", "Fast voice understanding, Llama and Whisper",
        "https://api.groq.com/openai/v1/",
        "llama-3.3-70b-versatile",
        listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "meta-llama/llama-4-scout-17b-16e-instruct"),
        vision = false
    ),
    OPENROUTER(
        "openrouter", "OpenRouter", "Any model, with a custom model ID",
        "https://openrouter.ai/api/v1/",
        "google/gemini-2.5-flash",
        listOf("google/gemini-2.5-flash", "qwen/qwen2.5-vl-72b-instruct", "meta-llama/llama-3.3-70b-instruct"),
        vision = true
    );

    companion object {
        fun fromId(id: String): ApiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

/** Back-compat alias. */
typealias ApiProviderPreset = ApiProvider

@Serializable
data class NocaAction(
    val action: String,
    val x: Int? = null,
    val y: Int? = null,
    val endX: Int? = null,
    val endY: Int? = null,
    val text: String? = null,
    val targetLabel: String? = null,
    val appName: String? = null,
    val durationMs: Long? = null,
    val thought: String? = null,
    val message: String? = null
)

@Serializable
data class UiNodeSnapshot(
    val id: Int,
    val text: String,
    val contentDesc: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val centerXNorm: Int,
    val centerYNorm: Int
)

data class TaskEntry(
    val title: String,
    val detail: String,
    val status: String, // Done / Paused / Working / Failed
    val timeLabel: String
)

data class AgentLogEntry(
    val timestamp: String,
    val stage: String,
    val message: String
)

object SafetyGuard {
    private val sensitive = listOf(
        "otp", "one time password", "verification code", "password", "passcode",
        "upi pin", "enter pin", "mpin", "cvv", "card number", "pay now", "payment",
        "proceed to pay", "confirm payment", "transfer money", "send money",
        "delete account", "permanently delete", "factory reset", "erase all"
    )

    /** Returns the matched sensitive phrase, or null when the text looks safe. */
    fun sensitiveHit(text: String): String? {
        val t = text.lowercase()
        return sensitive.firstOrNull { t.contains(it) }
    }

    fun isSensitiveCommand(command: String): Boolean {
        val t = command.lowercase()
        val verbs = listOf("pay", "transfer", "send money", "delete", "otp", "password", "pin", "buy", "purchase", "order and pay")
        return verbs.any { t.contains(it) } &&
            !t.contains("open") && !t.contains("show") && !t.contains("check")
    }
}
