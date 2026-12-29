package com.gyanrout.p.skydive.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PPreferences {
    private const val PREF_NAME = "p_skydive_prefs"
    private lateinit var prefs: SharedPreferences

    private val _logs = MutableStateFlow<List<AgentLogEntry>>(emptyList())
    val logs: StateFlow<List<AgentLogEntry>> = _logs.asStateFlow()

    private val _islandState = MutableStateFlow(PIslandState.IDLE)
    val islandState: StateFlow<PIslandState> = _islandState.asStateFlow()

    private val _isArrowActive = MutableStateFlow(false)
    val isArrowActive: StateFlow<Boolean> = _isArrowActive.asStateFlow()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    var providerId: String
        get() = prefs.getString("provider_id", ApiProviderPreset.GEMINI.id) ?: ApiProviderPreset.GEMINI.id
        set(value) = prefs.edit().putString("provider_id", value).apply()

    var apiBaseUrl: String
        get() = prefs.getString("api_base_url", ApiProviderPreset.GEMINI.baseUrl) ?: ApiProviderPreset.GEMINI.baseUrl
        set(value) = prefs.edit().putString("api_base_url", value.trim()).apply()

    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    var modelName: String
        get() = prefs.getString("model_name", ApiProviderPreset.GEMINI.defaultModel) ?: ApiProviderPreset.GEMINI.defaultModel
        set(value) = prefs.edit().putString("model_name", value.trim()).apply()

    var voicePresetId: String
        get() = prefs.getString("voice_preset", AnimeVoicePreset.HANA.id) ?: AnimeVoicePreset.HANA.id
        set(value) = prefs.edit().putString("voice_preset", value).apply()

    var wakeCode: String
        get() = prefs.getString("wake_code", "Py") ?: "Py"
        set(value) = prefs.edit().putString("wake_code", value.trim().ifEmpty { "Py" }).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    var originIslandCapsuleEnabled: Boolean
        get() = prefs.getBoolean("origin_island_capsule", true)
        set(value) = prefs.edit().putBoolean("origin_island_capsule", value).apply()

    fun getAutofillProfile(): AutofillProfile = AutofillProfile(
        fullName = prefs.getString("af_name", "") ?: "",
        email = prefs.getString("af_email", "") ?: "",
        phone = prefs.getString("af_phone", "") ?: "",
        city = prefs.getString("af_city", "") ?: ""
    )

    fun saveAutofillProfile(profile: AutofillProfile) {
        prefs.edit()
            .putString("af_name", profile.fullName)
            .putString("af_email", profile.email)
            .putString("af_phone", profile.phone)
            .putString("af_city", profile.city)
            .apply()
    }

    fun updateIslandState(state: PIslandState) { _islandState.value = state }
    fun setArrowActive(active: Boolean) { _isArrowActive.value = active }

    fun addLog(stage: String, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _logs.value = (listOf(AgentLogEntry(ts, stage, message)) + _logs.value).take(150)
    }

    fun clearLogs() {
        _logs.value = emptyList()
        addLog("PY", "Live Command Console cleared.")
    }
}
