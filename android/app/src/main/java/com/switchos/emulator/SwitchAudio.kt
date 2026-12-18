package com.switchos.emulator

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object SwitchAudio {
    @Volatile
    var enabled: Boolean = true

    fun playClick() {
        if (!enabled) return
        playTone(startHz = 920.0, endHz = 620.0, durationMs = 45, volume = 0.25)
    }

    fun playSnap() {
        if (!enabled) return
        playTone(startHz = 740.0, endHz = 1180.0, durationMs = 75, volume = 0.30)
    }

    fun playChip8Beep() {
        if (!enabled) return
        playTone(startHz = 440.0, endHz = 440.0, durationMs = 55, volume = 0.18)
    }

    private fun playTone(startHz: Double, endHz: Double, durationMs: Int, volume: Double) {
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                val sampleCount = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val t = i.toDouble() / sampleCount
                    val freq = startHz + (endHz - startHz) * t
                    val env = exp(-t * 4.5)
                    phase += 2.0 * PI * freq / sampleRate
                    buffer[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 20L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }
}
