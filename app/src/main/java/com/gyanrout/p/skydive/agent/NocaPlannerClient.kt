package com.gyanrout.p.skydive.agent

import com.gyanrout.p.skydive.data.AutofillProfile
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

class NocaPlannerClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun planNextAction(
        goal: String,
        step: Int,
        history: List<String>,
        nodes: List<UiNodeSnapshot>,
        screenshotBase64: String?,
        autofill: AutofillProfile
    ): NocaAction = withContext(Dispatchers.IO) {
        val key = PPreferences.apiKey
        if (key.isBlank()) {
            return@withContext NocaAction(
                action = "speak",
                speakText = "Gyan ji, please Py settings mein apna free Gemini, OpenRouter ya NVIDIA API key paste kar dijiye."
            )
        }

        val sysPrompt = """
            You are Py, an ultra-capable Android Computer-Use Agent combining OpenAI Skydive, OpenDots, and NVIDIA NOCA.
            Coordinate grid: x=0..1000, y=0..1000.
            Autofill profile: Name=${autofill.fullName}, Email=${autofill.email}, Phone=${autofill.phone}, City=${autofill.city}.
            Return strictly ONE JSON object (no markdown):
            {"action":"tap|type|swipe|open_app|flashlight_on|flashlight_off|volume_up|volume_down|back|home|recents|wait|speak|done","x":0,"y":0,"endX":0,"endY":0,"text":"","targetLabel":"","appName":"","thought":"","speakText":""}
        """.trimIndent()

        val uiText = nodes.take(45).joinToString("\n") {
            "#${it.id} [${it.className}] text='${it.text}' desc='${it.contentDesc}' click=${it.clickable} edit=${it.editable} (${it.centerXNorm},${it.centerYNorm})"
        }

        val userParts = buildJsonArray {
            add(buildJsonObject {
                put("type", JsonPrimitive("text"))
                put("text", JsonPrimitive("GOAL: $goal\nSTEP: $step\nHISTORY: ${history.takeLast(5)}\nUI:\n$uiText"))
            })
            if (!screenshotBase64.isNullOrBlank()) {
                add(buildJsonObject {
                    put("type", JsonPrimitive("image_url"))
                    put("image_url", buildJsonObject {
                        put("url", JsonPrimitive("data:image/jpeg;base64,$screenshotBase64"))
                    })
                })
            }
        }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(PPreferences.modelName))
            put("temperature", JsonPrimitive(0.1))
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", JsonPrimitive("system")); put("content", JsonPrimitive(sysPrompt)) })
                add(buildJsonObject { put("role", JsonPrimitive("user")); put("content", userParts) })
            })
        }

        val base = PPreferences.apiBaseUrl.trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $key")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IllegalStateException("API HTTP ${res.code}: ${raw.take(200)}")
            val content = json.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray
                ?.firstOrNull()?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
            val s = content.indexOf('{'); val e = content.lastIndexOf('}')
            val clean = if (s in 0 until e) content.substring(s, e + 1) else """{"action":"done"}"""
            json.decodeFromString<NocaAction>(clean)
        }
    }
}
