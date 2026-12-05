package com.xrtm8.atharmotion.engine

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Adaptive voice-clarity & loudness processor for social-media exports:
 * 1) 85 Hz High-Pass filter removes wind, AC, and handling rumble.
 * 2) Adaptive RMS loudness normalizer targets ~ -14 dBFS with noise-floor gating.
 * 3) Soft-knee peak limiter prevents digital clipping.
 */
@UnstableApi
class AudioEnhancerProcessor(
    private val enabledProvider: () -> Boolean = { true },
) : BaseAudioProcessor() {

    private var rmsEnvelope = 0.2f
    private var currentGain = 1.0f
    private var hpAlpha = 0.988f
    private var prevIn = FloatArray(0)
    private var prevOut = FloatArray(0)
    private var filteredFrame = FloatArray(0)
    private val clarityEnhancer = ClarityEnhancer(initialStrength = 60)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8_000).toDouble()
        val dt = 1.0 / sr
        val rc = 1.0 / (2.0 * PI * 85.0)
        hpAlpha = (rc / (rc + dt)).toFloat().coerceIn(0.80f, 0.999f)
        prevIn = FloatArray(inputAudioFormat.channelCount)
        prevOut = FloatArray(inputAudioFormat.channelCount)
        clarityEnhancer.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val out = replaceOutputBuffer(remaining)
        if (!enabledProvider()) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val sampleCount = remaining / 2
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)

        if (prevIn.size != channels || filteredFrame.size != channels) {
            prevIn = FloatArray(channels)
            prevOut = FloatArray(channels)
            filteredFrame = FloatArray(channels)
        }

        val frameDt = 1.0f / sampleRate.toFloat()
        val rmsAlpha = (frameDt / 0.025f).coerceIn(0.0001f, 0.25f)
        val gainAttack = (frameDt / 0.012f).coerceIn(0.0005f, 0.3f)
        val gainRelease = (frameDt / 0.350f).coerceIn(0.00005f, 0.05f)

        val targetRms = 0.20f // ~ -14 dBFS
        val noiseFloor = 0.0025f // ~ -52 dBFS
        val maxBoost = 2.4f // +7.6 dB ceiling

        var i = 0
        while (i + channels <= sampleCount) {
            var frameSqSum = 0f
            for (ch in 0 until channels) {
                val x = inputBuffer.getShort().toFloat() / 32768f
                val y = hpAlpha * (prevOut[ch] + x - prevIn[ch])
                prevIn[ch] = x
                prevOut[ch] = y
                filteredFrame[ch] = y
                frameSqSum += y * y
            }
            val frameRms = sqrt(frameSqSum / channels)
            rmsEnvelope += (frameRms - rmsEnvelope) * rmsAlpha

            val desiredGain = if (rmsEnvelope < noiseFloor) {
                0.75f
            } else {
                val activeGain = (targetRms / rmsEnvelope.coerceAtLeast(0.02f)).coerceIn(0.65f, maxBoost)
                val kneeEnd = noiseFloor * 4f
                if (rmsEnvelope < kneeEnd) {
                    val t = ((rmsEnvelope - noiseFloor) / (kneeEnd - noiseFloor)).coerceIn(0f, 1f)
                    0.75f + (activeGain - 0.75f) * t
                } else {
                    activeGain
                }
            }
            val coeff = if (desiredGain < currentGain) gainAttack else gainRelease
            currentGain += (desiredGain - currentGain) * coeff

            for (ch in 0 until channels) {
                val boosted = filteredFrame[ch] * currentGain
                val clarified = clarityEnhancer.process(boosted, ch)
                val limited = softLimit(clarified)
                val pcm = (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                out.putShort(pcm)
            }
            i += channels
        }

        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onFlush() {
        rmsEnvelope = 0.2f
        currentGain = 1.0f
        prevIn.fill(0f)
        prevOut.fill(0f)
        clarityEnhancer.reset()
    }

    override fun onReset() {
        rmsEnvelope = 0.2f
        currentGain = 1.0f
        prevIn = FloatArray(0)
        prevOut = FloatArray(0)
        filteredFrame = FloatArray(0)
        clarityEnhancer.reset()
    }

    companion object {
        internal fun softLimit(sample: Float): Float {
            val mag = abs(sample)
            if (mag <= 0.78f) return sample
            val excess = mag - 0.78f
            val compressed = 0.78f + (0.18f * excess) / (0.18f + excess)
            val sign = if (sample >= 0f) 1f else -1f
            return sign * compressed.coerceAtMost(0.96f)
        }
    }
}

/**
 * Clean PCM-16 volume scaler for mixing original video audio with added music/voiceover tracks.
 */
@UnstableApi
class VolumeAudioProcessor(private val gain: Float) : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        while (inputBuffer.remaining() >= 2) {
            val s = (inputBuffer.getShort().toFloat() * gain).toInt().coerceIn(-32768, 32767).toShort()
            out.putShort(s)
        }
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }
}

/**
 * Smooth linear fade-in / fade-out PCM-16 processor so added audio tracks never click or cut abruptly.
 */
@UnstableApi
class FadeAudioProcessor(
    private val fadeInMs: Long = 300L,
    private val fadeOutMs: Long = 300L,
    private val totalDurationMs: Long = 0L,
) : BaseAudioProcessor() {

    private var sampleRateHz = 44_100
    private var channels = 1
    private var processedFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        channels = inputAudioFormat.channelCount
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val fadeInFrames = (fadeInMs * sampleRateHz) / 1_000L
        val fadeOutFrames = (fadeOutMs * sampleRateHz) / 1_000L
        val totalFrames = if (totalDurationMs > 0L) (totalDurationMs * sampleRateHz) / 1_000L else Long.MAX_VALUE
        val bytesPerFrame = channels * 2

        while (inputBuffer.remaining() >= bytesPerFrame) {
            val frameIdx = processedFrames++
            var gain = 1f
            if (fadeInFrames > 0L && frameIdx < fadeInFrames) {
                gain = (frameIdx.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f)
            }
            if (totalFrames < Long.MAX_VALUE && fadeOutFrames > 0L && frameIdx > totalFrames - fadeOutFrames) {
                val rem = (totalFrames - frameIdx).coerceAtLeast(0L)
                gain = minOf(gain, (rem.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f))
            }
            for (ch in 0 until channels) {
                val s = (inputBuffer.getShort().toFloat() * gain).toInt().coerceIn(-32768, 32767).toShort()
                out.putShort(s)
            }
        }
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onFlush() {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }
}
