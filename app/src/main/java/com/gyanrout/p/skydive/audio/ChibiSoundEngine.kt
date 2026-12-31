package com.gyanrout.p.skydive.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.gyanrout.p.skydive.data.PPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Py's voice is short synthesized chimes only. Py never speaks sentences.
 */
object PyChime {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(Dispatchers.Default)
    @Volatile private var appContext: Context? = null

    fun init(context: Context) { appContext = context.applicationContext }

    fun wake() { play(listOf(Note(1046.5, 1568.0, 130, 0.34))); buzz(24) }
    fun listening() { play(listOf(Note(1318.5, 1318.5, 90, 0.26))); buzz(16) }
    fun tapPop() { play(listOf(Note(880.0, 1340.0, 55, 0.24))) }
    fun done() { play(listOf(Note(1318.5, 1318.5, 95, 0.3), Note(1760.0, 2093.0, 170, 0.34))); buzzPattern(longArrayOf(0, 28, 70, 28)) }
    fun paused() { play(listOf(Note(987.8, 987.8, 110, 0.28), Note(740.0, 659.3, 160, 0.28))); buzzPattern(longArrayOf(0, 40, 80, 40)) }
    fun error() { play(listOf(Note(880.0, 659.3, 180, 0.26))); buzz(45) }

    // Back-compat names
    fun playSummonChime() = wake()
    fun playTapPop() = tapPop()
    fun playDoneChime() = done()

    private data class Note(val f1: Double, val f2: Double, val ms: Int, val vol: Double)

    private fun buzz(ms: Long) {
        if (!PPreferences.hapticsEnabled) return
        runCatching {
            val ctx = appContext ?: return
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun buzzPattern(pattern: LongArray) {
        if (!PPreferences.hapticsEnabled) return
        runCatching {
            val ctx = appContext ?: return
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    private fun play(notes: List<Note>) {
        if (!PPreferences.soundEnabled) return
        scope.launch {
            runCatching {
                val gap = (SAMPLE_RATE * 0.03).toInt()
                val total = notes.sumOf { (SAMPLE_RATE * it.ms) / 1000 } + gap * notes.size
                val pcm = ShortArray(total)
                var offset = 0
                for (n in notes) {
                    val count = (SAMPLE_RATE * n.ms) / 1000
                    var phase = 0.0
                    for (i in 0 until count) {
                        val t = i.toDouble() / count
                        val freq = n.f1 + (n.f2 - n.f1) * t
                        val attack = (i / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
                        val env = attack * exp(-3.2 * t) * n.vol
                        val s = (sin(phase) * 0.82 + sin(phase * 2.0) * 0.18) * env
                        phase += 2.0 * PI * freq / SAMPLE_RATE
                        if (offset + i < pcm.size) {
                            pcm[offset + i] = (s * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }
                    offset += count + gap
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(notes.sumOf { it.ms }.toLong() + 160L)
                track.stop()
                track.release()
            }
        }
    }
}

/** Back-compat alias. */
typealias ChibiSoundEngine = PyChime
