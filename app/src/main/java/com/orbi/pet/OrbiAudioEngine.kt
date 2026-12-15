package com.orbi.pet

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class OrbiAudioEngine {

    private var lastSfxMs = 0L
    private var ambientTrack: AudioTrack? = null
    private var currentAmbientMode = "off"
    private var currentAmbientVol = 0.45f
    private var isVisible = true

    fun playSfx(type: String, enabled: Boolean, volume: Float) {
        if (!enabled || !isVisible) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastSfxMs < 95L) return
        lastSfxMs = now

        val safeVol = volume.coerceIn(0.01f, 1.0f) * 0.35f
        Thread {
            try {
                val sampleRate = 22050
                val durationSec = when (type) {
                    "spin", "happy" -> 0.28
                    "love" -> 0.26
                    else -> 0.19
                }
                val numSamples = (sampleRate * durationSec).toInt()
                val pcm = ShortArray(numSamples)
                var phase = 0.0

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 11.0)
                    val freq = when (type) {
                        "spin", "happy" -> when {
                            t < 0.08 -> 523.25
                            t < 0.16 -> 659.25
                            else -> 783.99
                        }
                        "love" -> 440.0 + (t / durationSec) * 220.0
                        else -> 240.0 + (t / durationSec) * 320.0
                    }
                    phase += (2.0 * PI * freq) / sampleRate
                    val wave = if (type == "spin" || type == "happy") {
                        // Soft triangle-ish harmonic
                        (sin(phase) + 0.3 * sin(phase * 2.0)) * 0.75
                    } else {
                        sin(phase)
                    }
                    val sample = (wave * env * safeVol * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = sample.toShort()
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong() + 60L)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }.start()
    }

    fun syncAmbient(mode: String, volume: Float, visible: Boolean) {
        val volChanged = kotlin.math.abs(volume - currentAmbientVol) > 0.03f
        val modeChanged = mode != currentAmbientMode
        val visChanged = visible != isVisible

        currentAmbientMode = mode
        currentAmbientVol = volume.coerceIn(0f, 1f)
        isVisible = visible

        if (!isVisible || currentAmbientMode == "off" || currentAmbientVol <= 0.01f) {
            stopAmbient()
            return
        }

        if (!modeChanged && !volChanged && !visChanged && ambientTrack != null) {
            return
        }

        stopAmbient()
        val targetMode = currentAmbientMode
        val targetVol = currentAmbientVol * 0.22f

        Thread {
            try {
                val sampleRate = 22050
                val loopSec = 4.5
                val numSamples = (sampleRate * loopSec).toInt()
                val pcm = ShortArray(numSamples)

                if (targetMode == "rain") {
                    val rng = Random(42)
                    var lowPass = 0.0
                    for (i in 0 until numSamples) {
                        val white = rng.nextDouble(-1.0, 1.0)
                        lowPass += 0.14 * (white - lowPass)
                        val s = (lowPass * targetVol * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = s.toShort()
                    }
                } else {
                    val notes = when (targetMode) {
                        "musicbox" -> doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 783.99, 659.25)
                        "crickets" -> doubleArrayOf(4100.0, 4250.0, 4100.0, 0.0, 4150.0, 0.0)
                        else -> doubleArrayOf(261.63, 329.63, 392.00, 493.88, 392.00, 329.63)
                    }
                    val stepSamples = numSamples / notes.size
                    var phase = 0.0
                    for (i in 0 until numSamples) {
                        val idx = (i / stepSamples).coerceIn(0, notes.size - 1)
                        val localT = (i % stepSamples).toDouble() / sampleRate
                        val freq = notes[idx]
                        if (freq > 0.0) {
                            phase += (2.0 * PI * freq) / sampleRate
                            val attack = (localT / 0.04).coerceIn(0.0, 1.0)
                            val decay = exp(-localT * (if (targetMode == "crickets") 10.0 else 3.2))
                            val s = (sin(phase) * attack * decay * targetVol * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            pcm[i] = s.toShort()
                        }
                    }
                }

                if (!isVisible || currentAmbientMode != targetMode) return@Thread

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                track.play()
                ambientTrack = track
            } catch (_: Exception) {
            }
        }.start()
    }

    fun stopAmbient() {
        val tr = ambientTrack ?: return
        ambientTrack = null
        try {
            tr.pause()
            tr.flush()
            tr.stop()
            tr.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopAmbient()
    }
}
