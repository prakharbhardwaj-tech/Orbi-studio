package com.orbi.pet

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class OrbiAudioEngine {

    private val sessionGen = AtomicInteger(0)
    @Volatile
    private var ambientTrack: AudioTrack? = null
    @Volatile
    private var currentMode = "off"
    @Volatile
    private var currentVol = 0.45f
    @Volatile
    private var isVisible = false

    fun syncAmbient(mode: String, volume: Float, visible: Boolean) {
        val clampedVol = volume.coerceIn(0f, 1f)
        val sameState = (mode == currentMode && abs(clampedVol - currentVol) < 0.03f && visible == isVisible)
        if (sameState && (ambientTrack != null || mode == "off" || !visible)) {
            return
        }

        currentMode = mode
        currentVol = clampedVol
        isVisible = visible

        if (!visible || mode == "off" || clampedVol <= 0.01f) {
            stopAmbient()
            return
        }

        val myGen = sessionGen.incrementAndGet()
        releaseTrackOnly()

        Thread {
            try {
                val sampleRate = 22050
                val loopSec = when (mode) {
                    "lofi" -> 8.0
                    "musicbox" -> 6.0
                    "crickets" -> 6.0
                    // 8.0 s of bells + 0.18 s used up by the loop crossfade, so the rhythm never skips
                    "aarti" -> 8.18
                    else -> 5.0
                }
                val numSamples = (sampleRate * loopSec).toInt()
                val raw = DoubleArray(numSamples)

                when (mode) {
                    "rain" -> generateRain(raw, sampleRate)
                    "lofi" -> generateLofiPad(raw, sampleRate)
                    "musicbox" -> generateMusicBox(raw, sampleRate)
                    "crickets" -> generateNightCrickets(raw, sampleRate)
                    "aarti" -> generateAarti(raw, sampleRate)
                }

                // Seamless circular crossfade at loop seam
                val fadeSamples = (sampleRate * 0.18).toInt().coerceAtMost(numSamples / 6)
                for (i in 0 until fadeSamples) {
                    val t = i.toDouble() / fadeSamples.toDouble()
                    val tailIdx = numSamples - fadeSamples + i
                    raw[i] = raw[i] * t + raw[tailIdx] * (1.0 - t)
                }
                val loopLen = numSamples - fadeSamples
                val pcm = ShortArray(loopLen)
                val gainScale = when (mode) {
                    "rain" -> clampedVol * 0.32
                    "crickets" -> clampedVol * 0.24
                    "aarti" -> clampedVol * 0.24
                    else -> clampedVol * 0.26
                }

                for (i in 0 until loopLen) {
                    val v = (raw[i] * gainScale * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = v.toShort()
                }

                if (sessionGen.get() != myGen || !isVisible || currentMode != mode) {
                    return@Thread
                }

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

                if (sessionGen.get() != myGen || !isVisible) {
                    track.release()
                    return@Thread
                }

                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                track.play()
                ambientTrack = track
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun generateRain(out: DoubleArray, sr: Int) {
        val rng = Random(107)
        var b0 = 0.0
        var b1 = 0.0
        var dropEnv = 0.0
        var dropFreq = 900.0
        var dropPhase = 0.0
        for (i in out.indices) {
            val white = rng.nextDouble(-1.0, 1.0)
            b0 = 0.96 * b0 + white * 0.08
            b1 = 0.78 * b1 + b0 * 0.35
            var sample = b1 * 2.1

            if (rng.nextInt(sr / 2) == 0 && dropEnv < 0.05) {
                dropEnv = 0.16 + rng.nextDouble(0.0, 0.12)
                dropFreq = 700.0 + rng.nextDouble(0.0, 650.0)
                dropPhase = 0.0
            }
            if (dropEnv > 0.001) {
                dropPhase += (2.0 * PI * dropFreq) / sr
                sample += sin(dropPhase) * dropEnv * 0.25
                dropEnv *= 0.996
            }
            out[i] = sample.coerceIn(-1.0, 1.0)
        }
    }

    private fun generateLofiPad(out: DoubleArray, sr: Int) {
        val chords = arrayOf(
            doubleArrayOf(261.63, 329.63, 392.00, 493.88),
            doubleArrayOf(220.00, 261.63, 329.63, 392.00),
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(196.00, 246.94, 293.66, 329.63)
        )
        val chordSamples = out.size / chords.size
        for (i in out.indices) {
            val cIdx = (i / chordSamples).coerceIn(0, chords.lastIndex)
            val localT = (i % chordSamples).toDouble() / sr
            val chordDur = chordSamples.toDouble() / sr
            val env = sin((localT / chordDur) * PI).let { it * it }
            var sum = 0.0
            val freqs = chords[cIdx]
            for (f in freqs) {
                val p = 2.0 * PI * f * (i.toDouble() / sr)
                sum += sin(p) * 0.72 + sin(p * 2.0) * 0.14
            }
            out[i] = (sum / freqs.size) * (0.28 + 0.72 * env)
        }
    }

    private fun generateMusicBox(out: DoubleArray, sr: Int) {
        val melody = doubleArrayOf(523.25, 659.25, 783.99, 659.25, 880.00, 783.99, 659.25, 587.33)
        val stepLen = out.size / melody.size
        for (i in out.indices) {
            val idx = (i / stepLen).coerceIn(0, melody.lastIndex)
            val localT = (i % stepLen).toDouble() / sr
            val f = melody[idx]
            val attack = (localT / 0.015).coerceIn(0.0, 1.0)
            val decay = exp(-localT * 3.8)
            val p = 2.0 * PI * f * localT
            val bell = sin(p) * 0.75 + sin(p * 2.0) * 0.18 + sin(p * 3.0) * 0.07
            out[i] = bell * attack * decay
        }
    }

    private fun generateNightCrickets(out: DoubleArray, sr: Int) {
        val rng = Random(209)
        var breeze = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / sr
            breeze = 0.985 * breeze + rng.nextDouble(-1.0, 1.0) * 0.025
            var sample = breeze * 0.9

            val chirpCycle = t % 1.5
            if (chirpCycle in 0.10..0.46) {
                val pulse = ((chirpCycle - 0.10) * 28.0) % 1.0
                val pEnv = sin(pulse * PI).coerceAtLeast(0.0)
                val carrier = sin(2.0 * PI * 3150.0 * t) * 0.45 + sin(2.0 * PI * 3200.0 * t) * 0.25
                sample += carrier * pEnv * 0.26
            }
            val secondCycle = (t + 0.75) % 2.0
            if (secondCycle in 0.20..0.52) {
                val pulse = ((secondCycle - 0.20) * 24.0) % 1.0
                val pEnv = sin(pulse * PI).coerceAtLeast(0.0)
                val carrier = sin(2.0 * PI * 2850.0 * t) * 0.35
                sample += carrier * pEnv * 0.16
            }
            out[i] = sample.coerceIn(-1.0, 1.0)
        }
    }

    /** Soft aarti loop: hand bell rhythm, one long shankh call and a low tanpura-like drone. */
    private fun generateAarti(out: DoubleArray, sr: Int) {
        val strike = 0.5
        for (i in out.indices) {
            val t = i.toDouble() / sr

            val n = (t / strike).toInt()
            val local = t - n * strike
            val base = if (n % 2 == 0) 1180.0 else 1320.0
            val accent = if (n % 4 == 0) 1.0 else 0.65
            val bellEnv = (local / 0.004).coerceIn(0.0, 1.0) * exp(-local * 6.5)
            val bell = (sin(2.0 * PI * base * local) * 0.55 +
                sin(2.0 * PI * base * 2.76 * local) * 0.22 +
                sin(2.0 * PI * base * 5.4 * local) * 0.08) * bellEnv * accent * 0.55

            var shankh = 0.0
            if (t in 0.3..3.3) {
                val s = t - 0.3
                val env = (s / 0.5).coerceIn(0.0, 1.0) * ((3.0 - s) / 0.7).coerceIn(0.0, 1.0)
                val p = 2.0 * PI * 233.0 * s + sin(2.0 * PI * 5.0 * s) * 0.8
                shankh = (sin(p) * 0.6 + sin(p * 2.0) * 0.28 + sin(p * 3.0) * 0.12) * env * 0.45
            }

            val drone = (sin(2.0 * PI * 130.0 * t) + sin(2.0 * PI * 195.0 * t) * 0.6) * 0.10
            out[i] = (bell + shankh + drone).coerceIn(-1.0, 1.0)
        }
    }

    fun stopAmbient() {
        sessionGen.incrementAndGet()
        releaseTrackOnly()
    }

    private fun releaseTrackOnly() {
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
        isVisible = false
        stopAmbient()
    }
}
