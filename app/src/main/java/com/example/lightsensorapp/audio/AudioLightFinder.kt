package com.example.lightsensorapp.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time click-free sine wave synthesizer using [AudioTrack] streaming mode.
 * Maps calibrated lux logarithmically across a 3-octave musical range (220 Hz .. 1,760 Hz)
 * with per-sample frequency and amplitude smoothing so rapid light changes glide cleanly.
 */
class AudioLightFinder {

    private val running = AtomicBoolean(false)
    @Volatile private var targetFrequencyHz: Double = MIN_FREQ_HZ
    @Volatile private var workerThread: Thread? = null

    fun setLux(lux: Float) {
        targetFrequencyHz = luxToFrequencyHz(lux).toDouble()
    }

    fun start(initialLux: Float) {
        setLux(initialLux)
        if (!running.compareAndSet(false, true)) return

        val thread = Thread({ runAudioLoop() }, "AudioLightFinderThread").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
        }
        workerThread = thread
        thread.start()
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        val thread = workerThread
        workerThread = null
        // Allow brief fade-out tail to finish without blocking UI excessively.
        if (thread != null && thread !== Thread.currentThread()) {
            try {
                thread.join(250L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 2)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running.set(false)
            return
        }

        val buffer = ShortArray(CHUNK_SAMPLES)
        var phase = 0.0
        var currentFreq = targetFrequencyHz
        var gain = 0.0

        try {
            audioTrack.play()

            // Continuous play loop with smooth pitch + gain tracking
            while (running.get()) {
                val targetFreq = targetFrequencyHz
                for (i in buffer.indices) {
                    currentFreq += (targetFreq - currentFreq) * FREQ_SMOOTHING
                    gain += (MAX_GAIN - gain) * GAIN_RAMP_ALPHA

                    val sample = sin(phase) * gain
                    buffer[i] = (sample * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()

                    phase += TWO_PI * currentFreq / SAMPLE_RATE
                    if (phase >= TWO_PI) phase -= TWO_PI
                }
                audioTrack.write(buffer, 0, buffer.size)
            }

            // Short click-free fade-out tail on stop
            for (i in buffer.indices) {
                gain *= 0.985
                val sample = sin(phase) * gain
                buffer[i] = (sample * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()

                phase += TWO_PI * currentFreq / SAMPLE_RATE
                if (phase >= TWO_PI) phase -= TWO_PI
            }
            audioTrack.write(buffer, 0, buffer.size)
        } catch (_: Exception) {
            // AudioTrack interrupted or released
        } finally {
            try {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.stop()
            } catch (_: IllegalStateException) {
                // Ignore if already stopped
            } finally {
                audioTrack.release()
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        const val MIN_FREQ_HZ = 220.0 // A3
        const val MAX_FREQ_HZ = 1_760.0 // A6 (3 octaves)
        private const val REF_MAX_LUX = 30_000.0
        private const val CHUNK_SAMPLES = 512
        private const val MAX_GAIN = 0.28
        private const val FREQ_SMOOTHING = 0.0025
        private const val GAIN_RAMP_ALPHA = 0.003
        private const val TWO_PI = 2.0 * PI

        /**
         * Maps lux logarithmically onto a 3-octave audible range:
         * 0 lx -> 220 Hz, ~100 lx -> ~530 Hz, ~1,000 lx -> ~920 Hz, >=30,000 lx -> 1,760 Hz.
         */
        fun luxToFrequencyHz(lux: Float): Float {
            if (lux.isNaN() || !lux.isFinite() || lux <= 0f) return MIN_FREQ_HZ.toFloat()
            val clamped = lux.toDouble().coerceAtLeast(0.0)
            val normalized = (ln(clamped + 1.0) / ln(REF_MAX_LUX + 1.0)).coerceIn(0.0, 1.0)
            val freq = MIN_FREQ_HZ * 2.0.pow(3.0 * normalized)
            return freq.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ).toFloat()
        }
    }
}
