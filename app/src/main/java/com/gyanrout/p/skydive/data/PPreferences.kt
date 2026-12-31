package com.gyanrout.p.skydive.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Py preferences + BYOK key vault.
 * API keys are encrypted with an AES-256-GCM key held in the Android Keystore
 * and only ever stored as ciphertext. Keys are never logged or sent anywhere
 * except to the provider the user configured.
 */
object PPreferences {
    private const val PREF_NAME = "py_flagship_prefs"
    private const val KEY_ALIAS = "py_byok_vault_key"
    private lateinit var prefs: SharedPreferences
    private var appContext: Context? = null

    private val _state = MutableStateFlow(PyState.IDLE)
    val state: StateFlow<PyState> = _state.asStateFlow()

    private val _detail = MutableStateFlow("Tap the orb to talk to Py")
    val detail: StateFlow<String> = _detail.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _chime = MutableStateFlow<Pair<String, Long>?>(null)
    val chime: StateFlow<Pair<String, Long>?> = _chime.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskEntry>>(emptyList())
    val tasks: StateFlow<List<TaskEntry>> = _tasks.asStateFlow()

    private val _logs = MutableStateFlow<List<AgentLogEntry>>(emptyList())
    val logs: StateFlow<List<AgentLogEntry>> = _logs.asStateFlow()

    private val _isArrowActive = MutableStateFlow(false)
    val isArrowActive: StateFlow<Boolean> = _isArrowActive.asStateFlow()

    // Back-compat names
    val islandState: StateFlow<PyState> get() = state

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        appContext = context.applicationContext
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _tasks.value = loadTasks()
    }

    // ---- live status ----
    fun setStatus(state: PyState, detail: String, progress: Float = _progress.value) {
        _state.value = state
        if (detail.isNotBlank()) _detail.value = detail
        _progress.value = progress.coerceIn(0f, 1f)
    }

    fun updateIslandState(state: PyState) { _state.value = state }
    fun setProgress(p: Float) { _progress.value = p.coerceIn(0f, 1f) }
    fun setArrowActive(active: Boolean) { _isArrowActive.value = active }
    fun showChime(text: String) { _chime.value = text to System.currentTimeMillis() }

    fun addLog(stage: String, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _logs.value = (listOf(AgentLogEntry(ts, stage, message)) + _logs.value).take(120)
    }

    // ---- tasks history (persisted) ----
    fun addTask(title: String, detail: String, status: String) {
        val label = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date())
        val entry = TaskEntry(title.take(90), detail.take(160), status, label)
        _tasks.value = (listOf(entry) + _tasks.value).take(60)
        saveTasks()
    }

    fun clearTasks() {
        _tasks.value = emptyList()
        saveTasks()
    }

    private fun saveTasks() {
        runCatching {
            val arr = JSONArray()
            _tasks.value.forEach {
                arr.put(JSONObject().put("t", it.title).put("d", it.detail).put("s", it.status).put("w", it.timeLabel))
            }
            prefs.edit().putString("tasks_json", arr.toString()).apply()
        }
    }

    private fun loadTasks(): List<TaskEntry> = runCatching {
        val raw = prefs.getString("tasks_json", null) ?: return emptyList()
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TaskEntry(o.optString("t"), o.optString("d"), o.optString("s"), o.optString("w"))
        }
    }.getOrDefault(emptyList())

    // ---- settings ----
    var routeMode: RouteMode
        get() = RouteMode.fromId(prefs.getString("route_mode", RouteMode.SMART.id) ?: RouteMode.SMART.id)
        set(value) = prefs.edit().putString("route_mode", value.id).apply()

    var activeProvider: ApiProvider
        get() = ApiProvider.fromId(prefs.getString("active_provider", ApiProvider.GEMINI.id) ?: ApiProvider.GEMINI.id)
        set(value) = prefs.edit().putString("active_provider", value.id).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) = prefs.edit().putBoolean("haptics_enabled", value).apply()

    var islandEnabled: Boolean
        get() = prefs.getBoolean("island_enabled", true)
        set(value) = prefs.edit().putBoolean("island_enabled", value).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    // ---- BYOK vault ----
    fun modelFor(provider: ApiProvider): String =
        prefs.getString("model_${provider.id}", provider.defaultModel)?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel

    fun setModel(provider: ApiProvider, model: String) {
        prefs.edit().putString("model_${provider.id}", model.trim()).apply()
    }

    fun hasKey(provider: ApiProvider): Boolean = prefs.contains("key_${provider.id}")

    fun anyKeyConfigured(): Boolean = ApiProvider.entries.any { hasKey(it) }

    fun saveKey(provider: ApiProvider, plainKey: String) {
        val key = plainKey.trim()
        if (key.isEmpty()) {
            prefs.edit().remove("key_${provider.id}").apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, vaultKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(key.toByteArray(Charsets.UTF_8))
        val blob = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
        prefs.edit().putString("key_${provider.id}", blob).apply()
    }

    fun keyFor(provider: ApiProvider): String {
        val blob = prefs.getString("key_${provider.id}", null) ?: return ""
        return runCatching {
            val parts = blob.split(":")
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, vaultKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun clearKey(provider: ApiProvider) {
        prefs.edit().remove("key_${provider.id}").apply()
    }

    private fun vaultKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** Provider chosen for a request, honouring route mode and configured keys. */
    fun resolveProvider(needsVision: Boolean): ApiProvider? {
        val configured = ApiProvider.entries.filter { hasKey(it) }
        if (configured.isEmpty()) return null
        return when (routeMode) {
            RouteMode.FAST -> configured.firstOrNull { it == ApiProvider.GROQ }
                ?: configured.firstOrNull { it == activeProvider } ?: configured.first()
            RouteMode.VISION -> configured.firstOrNull { it.vision && it == activeProvider }
                ?: configured.firstOrNull { it.vision } ?: configured.first()
            RouteMode.SMART -> if (needsVision) {
                configured.firstOrNull { it == ApiProvider.GEMINI }
                    ?: configured.firstOrNull { it.vision }
                    ?: configured.first()
            } else {
                configured.firstOrNull { it == activeProvider } ?: configured.first()
            }
        }
    }
}
