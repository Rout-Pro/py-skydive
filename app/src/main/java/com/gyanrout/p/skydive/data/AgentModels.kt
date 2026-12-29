package com.gyanrout.p.skydive.data

import kotlinx.serialization.Serializable

enum class PIslandState(val label: String) {
    IDLE("Ready"),
    SUMMONING("Summoning"),
    LISTENING("Listening"),
    SEEING("Seeing"),
    THINKING("Thinking"),
    WORKING("Working"),
    TAPPING("Tapping"),
    TOUCHING("Touching"),
    TYPING("Typing"),
    SWIPING("Swiping"),
    SPEAKING("Speaking"),
    MULTITASKING("Multi-Task"),
    DONE("Done"),
    ERROR("Paused")
}

enum class AnimeVoicePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val pitch: Float,
    val rate: Float
) {
    HANA("hana", "Hana", "Cute Anime Soft", 1.46f, 1.05f),
    YUKI("yuki", "Yuki", "Bright Kawaii", 1.66f, 1.12f),
    MIKO("miko", "Miko", "Warm Natural", 1.26f, 1.00f),
    JARVIS("jarvis", "Jarvis Pro", "Crisp Studio", 0.94f, 1.04f);

    companion object {
        fun fromId(id: String): AnimeVoicePreset = entries.firstOrNull { it.id == id } ?: HANA
    }
}

enum class ApiProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String
) {
    GEMINI("gemini", "Gemini Free", "https://generativelanguage.googleapis.com/v1beta/openai/", "gemini-2.5-flash"),
    OPENROUTER("openrouter", "OpenRouter", "https://openrouter.ai/api/v1/", "qwen/qwen2.5-vl-72b-instruct:free"),
    NVIDIA("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1/", "meta/llama-3.2-90b-vision-instruct"),
    GROQ("groq", "Groq", "https://api.groq.com/openai/v1/", "llama-3.2-90b-vision-preview");

    companion object {
        fun fromId(id: String): ApiProviderPreset = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

@Serializable
data class NocaAction(
    val action: String, // tap, long_press, type, swipe, open_app, flashlight_on, flashlight_off, volume_up, volume_down, back, home, recents, wait, speak, done
    val x: Int? = null,
    val y: Int? = null,
    val endX: Int? = null,
    val endY: Int? = null,
    val text: String? = null,
    val targetLabel: String? = null,
    val appName: String? = null,
    val durationMs: Long? = null,
    val thought: String? = null,
    val speakText: String? = null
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

data class RoutineStep(
    val index: Int,
    val instruction: String,
    val targetApp: String? = null
)

data class AgentLogEntry(
    val timestamp: String,
    val stage: String,
    val message: String
)

data class AutofillProfile(
    val fullName: String,
    val email: String,
    val phone: String,
    val city: String
)
