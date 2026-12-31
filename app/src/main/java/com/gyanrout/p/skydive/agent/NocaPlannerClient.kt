package com.gyanrout.p.skydive.agent

import com.gyanrout.p.skydive.data.ApiProvider
import com.gyanrout.p.skydive.data.NocaAction
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.UiNodeSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ConnectionResult(val ok: Boolean, val latencyMs: Long, val message: String)

class PlannerException(message: String) : Exception(message)

/**
 * BYOK planner over OpenAI-compatible chat endpoints
 * (Gemini / Groq / OpenRouter). Keys come from the encrypted vault and are
 * only sent to the configured provider. Never logged.
 */
class NocaPlannerClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(50, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Real connection test: lists models with the user's key, measures latency. */
    suspend fun testConnection(provider: ApiProvider, plainKey: String): ConnectionResult =
        withContext(Dispatchers.IO) {
            val key = plainKey.trim().ifBlank { PPreferences.keyFor(provider) }
            if (key.isBlank()) {
                return@withContext ConnectionResult(false, 0, "Paste your ${provider.label} API key first.")
            }
            val url = provider.baseUrl.trimEnd('/') + "/models"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $key")
                .get()
                .build()
            val started = System.currentTimeMillis()
            try {
                client.newCall(req).execute().use { res ->
                    val latency = System.currentTimeMillis() - started
                    val body = res.body?.string().orEmpty()
                    when {
                        res.isSuccessful ->
                            ConnectionResult(true, latency, "${provider.label} connected in ${latency} ms.")
                        res.code == 401 || res.code == 403 ->
                            ConnectionResult(false, latency, "${provider.label} rejected this key (HTTP ${res.code}). Check the key and try again.")
                        else ->
                            ConnectionResult(false, latency, "${provider.label} answered HTTP ${res.code}. ${body.take(120)}")
                    }
                }
            } catch (e: Exception) {
                ConnectionResult(false, System.currentTimeMillis() - started,
                    "Could not reach ${provider.label}. Check internet and try again.")
            }
        }

    suspend fun planNextAction(
        goal: String,
        step: Int,
        history: List<String>,
        nodes: List<UiNodeSnapshot>,
        screenshotBase64: String?
    ): NocaAction = withContext(Dispatchers.IO) {
        val needsVision = !screenshotBase64.isNullOrBlank()
        val provider = PPreferences.resolveProvider(needsVision)
            ?: throw PlannerException("NOT CONFIGURED")
        val key = PPreferences.keyFor(provider)
        if (key.isBlank()) throw PlannerException("NOT CONFIGURED")
        val model = PPreferences.modelFor(provider)

        val systemPrompt = """
            You are Py, an Android screen agent. You perform ONE action per reply.
            Coordinates are normalized: x and y from 0 to 1000 across the screen.
            Reply with strictly ONE JSON object, no markdown, no extra text:
            {"action":"tap|long_press|type|swipe|scroll_down|scroll_up|open_app|back|home|recents|wait|pause|done","x":0,"y":0,"endX":0,"endY":0,"text":"","targetLabel":"","appName":"","thought":"short reason","message":"short user-facing note"}
            Rules:
            - Prefer targetLabel with the exact visible text when tapping a labelled control.
            - Use type only when a text field is focused or you give its x,y.
            - SAFETY: if the screen asks for payment, OTP, password, PIN, CVV, money transfer or permanent delete, reply {"action":"pause","message":"Paused at a sensitive screen. This step is yours, Gyan."}. Never type secrets.
            - When the goal is complete, reply {"action":"done","message":"what was completed"}.
            - If you cannot progress, reply {"action":"pause","message":"why you stopped"}.
        """.trimIndent()

        val uiText = nodes.take(60).joinToString("\n") {
            "#${it.id} [${it.className}] text='${it.text}' desc='${it.contentDesc}' click=${it.clickable} edit=${it.editable} scroll=${it.scrollable} (${it.centerXNorm},${it.centerYNorm})"
        }

        val userParts = buildJsonArray {
            add(buildJsonObject {
                put("type", JsonPrimitive("text"))
                put("text", JsonPrimitive(
                    "GOAL: $goal\nSTEP: $step of 12\nHISTORY: ${history.takeLast(6)}\nSCREEN CONTROLS:\n$uiText"
                ))
            })
            if (needsVision && provider.vision) {
                add(buildJsonObject {
                    put("type", JsonPrimitive("image_url"))
                    put("image_url", buildJsonObject {
                        put("url", JsonPrimitive("data:image/jpeg;base64,$screenshotBase64"))
                    })
                })
            }
        }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(model))
            put("temperature", JsonPrimitive(0.1))
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", JsonPrimitive("system")); put("content", JsonPrimitive(systemPrompt)) })
                add(buildJsonObject { put("role", JsonPrimitive("user")); put("content", userParts) })
            })
        }

        val url = provider.baseUrl.trimEnd('/') + "/chat/completions"
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $key")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw PlannerException(
                    when (res.code) {
                        401, 403 -> "${provider.label} rejected the saved key (HTTP ${res.code}). Open AI Brain and test the key."
                        404 -> "Model '$model' was not found on ${provider.label}. Pick another model in AI Brain."
                        429 -> "${provider.label} rate limit hit. Wait a little and try again."
                        else -> "${provider.label} error HTTP ${res.code}."
                    }
                )
            }
            val content = runCatching {
                json.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray
                    ?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content.orEmpty()
            }.getOrDefault("")
            val s = content.indexOf('{')
            val e = content.lastIndexOf('}')
            if (s !in 0 until e) {
                return@withContext NocaAction(
                    action = "pause",
                    message = "The planner reply could not be read. Nothing was tapped."
                )
            }
            runCatching { json.decodeFromString<NocaAction>(content.substring(s, e + 1)) }
                .getOrElse {
                    NocaAction(action = "pause", message = "The planner reply could not be read. Nothing was tapped.")
                }
        }
    }
}
