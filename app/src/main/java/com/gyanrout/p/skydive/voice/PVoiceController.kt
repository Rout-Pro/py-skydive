package com.gyanrout.p.skydive.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.gyanrout.p.skydive.audio.PyChime
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.data.PyState
import com.gyanrout.p.skydive.island.OriginIslandController

/**
 * Tap-to-listen voice input using the phone's speech recognition service.
 * Py replies with chimes and on-screen text only — never TTS sentences.
 * Wake word is NOT CONFIGURED: no free on-device engine is bundled.
 */
class PVoiceController(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile var isListening: Boolean = false
        private set

    var onPartial: ((String) -> Unit)? = null
    var onLevel: ((Float) -> Unit)? = null
    var onErrorMessage: ((String) -> Unit)? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(onResult: (String) -> Unit) {
        mainHandler.post {
            if (!isAvailable()) {
                val msg = "Speech recognition is not available on this phone. Type your command instead."
                PPreferences.setStatus(PyState.ERROR, msg, 0f)
                onErrorMessage?.invoke(msg)
                PyChime.error()
                return@post
            }
            runCatching {
                recognizer?.destroy()
                val rec = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                recognizer = rec
                rec.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        OriginIslandController.updateStatus(context, PyState.LISTENING, "Listening. Go ahead, Gyan.")
                        PyChime.listening()
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        onLevel?.invoke(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                        OriginIslandController.updateStatus(context, PyState.THINKING, "Py is thinking")
                    }
                    override fun onError(error: Int) {
                        isListening = false
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone permission is off. Allow it in Settings to talk to Py."
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Py did not catch that. Tap the orb and try again."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Voice needs internet on this phone right now. Type your command instead."
                            else -> "Voice stopped (code $error). Tap the orb to try again."
                        }
                        PPreferences.setStatus(PyState.IDLE, msg, 0f)
                        OriginIslandController.updateStatus(context, PyState.IDLE, msg)
                        onErrorMessage?.invoke(msg)
                        PyChime.paused()
                    }
                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val spoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty().trim()
                        if (spoken.isNotBlank()) onResult(spoken)
                        else {
                            val msg = "Py did not catch that. Tap the orb and try again."
                            PPreferences.setStatus(PyState.IDLE, msg, 0f)
                            onErrorMessage?.invoke(msg)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) onPartial?.invoke(partial)
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                PPreferences.setStatus(PyState.LISTENING, "Listening. Go ahead, Gyan.", 0.15f)
                rec.startListening(intent)
            }.onFailure {
                isListening = false
                val msg = "Voice could not start. Type your command instead."
                PPreferences.setStatus(PyState.ERROR, msg, 0f)
                onErrorMessage?.invoke(msg)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            isListening = false
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching { recognizer?.destroy() }
            recognizer = null
            isListening = false
        }
    }
}
