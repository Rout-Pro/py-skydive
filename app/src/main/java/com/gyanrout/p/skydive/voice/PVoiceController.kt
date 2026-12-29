package com.gyanrout.p.skydive.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.gyanrout.p.skydive.data.AnimeVoicePreset
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.island.OriginIslandController
import com.gyanrout.p.skydive.overlay.POverlayManager
import java.util.Locale

class PVoiceController(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("en", "IN"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { POverlayManager.setOrbSpeaking(true) }
                    override fun onDone(utteranceId: String?) { POverlayManager.setOrbSpeaking(false) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { POverlayManager.setOrbSpeaking(false) }
                })
            }
        }
    }

    fun speak(text: String) {
        if (!PPreferences.soundEnabled || text.isBlank() || !ttsReady) return
        val preset = AnimeVoicePreset.fromId(PPreferences.voicePresetId)
        tts?.setPitch(preset.pitch)
        tts?.setSpeechRate(preset.rate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "p_tts_${System.currentTimeMillis()}")
    }

    fun startListening(onResult: (String) -> Unit) {
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        OriginIslandController.updateStatus(context, PIslandState.LISTENING, "Listening...")
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        OriginIslandController.updateStatus(context, PIslandState.THINKING, "Thinking...")
                    }
                    override fun onError(error: Int) {
                        OriginIslandController.updateStatus(context, PIslandState.IDLE, "Ready")
                    }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) onResult(spoken)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                }
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {}
        }
    }

    fun destroy() {
        mainHandler.post { speechRecognizer?.destroy(); speechRecognizer = null }
        tts?.stop(); tts?.shutdown()
    }
}
