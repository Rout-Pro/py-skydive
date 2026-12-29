package com.gyanrout.p.skydive.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.gyanrout.p.skydive.data.PPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ChibiSoundEngine {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(Dispatchers.Default)

    fun playSummonChime() {
        if (!PPreferences.soundEnabled) return
        playSequence(
            listOf(
                Note(1046.5, 1220.0, 75, 0.34),
                Note(1396.9, 1568.0, 80, 0.38),
                Note(2093.0, 2260.0, 135, 0.42)
            )
        )
    }

    fun playTapPop() {
        if (!PPreferences.soundEnabled) return
        playSequence(listOf(Note(880.0, 1340.0, 52, 0.28)))
    }

    fun playDoneChime() {
        if (!PPreferences.soundEnabled) return
        playSequence(
            listOf(
                Note(1174.7, 1174.7, 75, 0.32),
                Note(1568.0, 2093.0, 150, 0.38)
            )
        )
    }

    private data class Note(val f1: Double, val f2: Double, val ms: Int, val vol: Double)

    private fun playSequence(notes: List<Note>) {
        scope.launch {
            try {
                val total = notes.sumOf { (SAMPLE_RATE * it.ms) / 1000 }
                val pcm = ShortArray(total)
                var offset = 0
                for (n in notes) {
                    val count = (SAMPLE_RATE * n.ms) / 1000
                    var phase = 0.0
                    for (i in 0 until count) {
                        val t = i.toDouble() / count
                        val freq = n.f1 + (n.f2 - n.f1) * t
                        val env = (i / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0) * exp(-3.5 * t) * n.vol
                        val s = (sin(phase) * 0.8 + sin(phase * 2.0) * 0.2) * env
                        phase += 2.0 * PI * freq / SAMPLE_RATE
                        if (offset + i < pcm.size) {
                            pcm[offset + i] = (s * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }
                    offset += count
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
                Thread.sleep(notes.sumOf { it.ms }.toLong() + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }
}
