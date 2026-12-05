package com.xrtm8.atharmotion

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import com.xrtm8.atharmotion.engine.AudioEnhancerProcessor
import com.xrtm8.atharmotion.engine.BicubicScaleGlEffect
import com.xrtm8.atharmotion.engine.Biquad
import com.xrtm8.atharmotion.engine.ClarityEnhancer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@UnstableApi
class AudioEnhancerAndScaleTest {

    @Test
    fun audioEnhancerAcceptsPcm16AndRejectsUnsupportedEncodings() {
        val processor = AudioEnhancerProcessor()
        val valid = AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(valid, processor.configure(valid))

        val unsupported = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        assertEquals(AudioFormat.NOT_SET, processor.configure(unsupported))
    }

    @Test
    fun audioEnhancerBoostsQuietSpeechAndSoftLimitsHotPeaks() {
        val processor = AudioEnhancerProcessor()
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))

        // Feed 2000 quiet samples (~ -26 dBFS, amplitude 1600 / 32768)
        val quietSamples = 2000
        val quietBuf = ByteBuffer.allocateDirect(quietSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until quietSamples) {
            val s = if (i % 2 == 0) 1600 else -1600
            quietBuf.putShort(s.toShort())
        }
        quietBuf.flip()
        processor.queueInput(quietBuf)
        val outQuiet = processor.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        var maxOutQuiet = 0
        while (outQuiet.hasRemaining()) {
            maxOutQuiet = maxOf(maxOutQuiet, abs(outQuiet.getShort().toInt()))
        }
        assertTrue("Expected quiet audio to be boosted above 1600, got $maxOutQuiet", maxOutQuiet > 2000)

        // Soft limiter prevents clipping on over-driven inputs.
        assertTrue(AudioEnhancerProcessor.softLimit(1.8f) <= 0.96f)
        assertTrue(AudioEnhancerProcessor.softLimit(-1.8f) >= -0.96f)
    }

    @Test
    fun audioEnhancerHighPassAttenuatesDcAndSubBassRumble() {
        val processor = AudioEnhancerProcessor()
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))

        // Feed constant DC offset (simulating sub-85Hz rumble) -> output must decay toward 0.
        val samples = 4000
        val dcBuf = ByteBuffer.allocateDirect(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until samples) {
            dcBuf.putShort(8_000.toShort())
        }
        dcBuf.flip()
        processor.queueInput(dcBuf)
        val out = processor.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        var lastVal = 8_000
        while (out.hasRemaining()) {
            lastVal = abs(out.getShort().toInt())
        }
        assertTrue("Expected DC/sub-bass rumble to decay well below 1000, got $lastVal", lastVal < 1000)
    }

    @Test
    fun bicubicComputeFittedSizePreservesAspectAndEvenAlignment() {
        val (w1, h1) = BicubicScaleGlEffect.computeFittedSize(720, 1280, 1080, 1920)
        assertEquals(1080, w1)
        assertEquals(1920, h1)

        val (w2, h2) = BicubicScaleGlEffect.computeFittedSize(1280, 720, 1080, 1920)
        assertEquals(1080, w2)
        assertEquals(608, h2)
        assertEquals(0, w2 % 2)
        assertEquals(0, h2 % 2)
    }

    @Test
    fun clarityEnhancerAndBiquadRemainBoundedAndNyquistSafe() {
        val enhancer = ClarityEnhancer(initialStrength = 80)
        enhancer.configure(sampleRate = 16_000) // 12kHz air band > Nyquist, must stay stable
        var maxSample = 0f
        for (i in 0 until 1000) {
            val out = enhancer.process(if (i % 4 == 0) 0.9f else -0.4f, channel = 0)
            assertTrue(out.isFinite())
            maxSample = maxOf(maxSample, abs(out))
        }
        assertTrue("Expected bounded clarity output, got $maxSample", maxSample <= 1.2f)

        val bq = Biquad()
        bq.configurePeaking(sampleRateHz = 48_000, centreHz = 6200f, gainDb = -3.2f, q = 1.8f)
        assertTrue(bq.process(0.5f).isFinite())
    }
}
