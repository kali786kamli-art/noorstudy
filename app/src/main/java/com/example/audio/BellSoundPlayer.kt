package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Synthesizes the exact NoorStudy sine-wave bell chime:
 * - Exponential frequency glide from 659.25 Hz (E5) to 523.25 Hz (C5) over 0.4s
 * - Exponential gain decay from 0.6 to 0.001 over 1.8s
 */
class BellSoundPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun playChime() {
        scope.launch {
            runCatching {
                val sampleRate = 44100
                val durationSec = 1.8
                val totalSamples = (sampleRate * durationSec).toInt()
                val pcm = ShortArray(totalSamples)

                val startFreq = 659.25
                val endFreq = 523.25
                val rampDuration = 0.4
                val startGain = 0.6
                val endGain = 0.001
                val attackSamples = (sampleRate * 0.005).toInt().coerceAtLeast(1)

                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (t < rampDuration) {
                        startFreq * (endFreq / startFreq).pow(t / rampDuration)
                    } else {
                        endFreq
                    }
                    phase += 2.0 * PI * freq / sampleRate

                    val decayGain = startGain * (endGain / startGain).pow(t / durationSec)
                    val attackFactor = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                    val sampleValue = sin(phase) * decayGain * attackFactor
                    pcm[i] = (sampleValue * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }

                val bufferSizeBytes = pcm.size * 2
                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(pcm, 0, pcm.size)
                audioTrack.play()
                delay(1900L)
                runCatching {
                    audioTrack.stop()
                    audioTrack.release()
                }
            }
        }
    }
}
