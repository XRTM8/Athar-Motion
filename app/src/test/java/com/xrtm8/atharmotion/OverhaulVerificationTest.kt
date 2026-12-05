package com.xrtm8.atharmotion

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import com.xrtm8.atharmotion.engine.AtharProjectBridge
import com.xrtm8.atharmotion.engine.AudioEnhancerProcessor
import com.xrtm8.atharmotion.engine.FadeAudioProcessor
import com.xrtm8.atharmotion.engine.LiveShaderParams
import com.xrtm8.atharmotion.engine.MediaInspector
import com.xrtm8.atharmotion.engine.PureArabicKashida
import com.xrtm8.atharmotion.engine.UpscaleGlEffect
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.TextLayerJsonCodec
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.model.VideoTextLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
class OverhaulVerificationTest {

    private fun sampleMetadata(durationMs: Long = 10_000L): VideoMetadata = VideoMetadata(
        uriString = "content://media/external/video/media/42",
        name = "clip.mp4",
        width = 1080,
        height = 1920,
        displayWidth = 1080,
        displayHeight = 1920,
        durationMs = durationMs,
        frameRate = 30.0,
        mimeType = "video/avc",
        hasAudio = true,
        isHdr = false,
        sizeBytes = 12_000_000L,
    )

    @Test
    fun upscaleGlEffectIsNotNoOpWhenOnlyFilmGrainOrOpticalGlowIsSet() {
        val grainOnly = LiveShaderParams(
            detail = 0f,
            clarity = 0f,
            vibrance = 0f,
            exposure = 0f,
            warmth = 0f,
            contrast = 0f,
            shadows = 0f,
            filmGrain = 0.25f,
            opticalGlow = 0f,
            antiBanding = false,
        )
        assertFalse(UpscaleGlEffect(paramsProvider = { grainOnly }, isLivePreview = false).isNoOp(1080, 1920))

        val glowOnly = grainOnly.copy(filmGrain = 0f, opticalGlow = 0.20f)
        assertFalse(UpscaleGlEffect(paramsProvider = { glowOnly }, isLivePreview = false).isNoOp(1080, 1920))

        val trulyEmpty = grainOnly.copy(filmGrain = 0f, opticalGlow = 0f)
        assertTrue(UpscaleGlEffect(paramsProvider = { trulyEmpty }, isLivePreview = false).isNoOp(1080, 1920))
    }

    @Test
    fun exportPlanScalesEffectiveDurationByPlaybackSpeed() {
        val caps = DeviceCapabilities()
        val fastPlan = ExportPlanCalculator.buildPlan(
            source = sampleMetadata(10_000L),
            rawOptions = ExportOptions(playbackSpeed = 2.0f),
            capabilities = caps,
        ).getOrThrow()
        assertEquals(5_000L, fastPlan.effectiveDurationMs)
        assertEquals(2.0f, fastPlan.playbackSpeed, 0.001f)

        val slowPlan = ExportPlanCalculator.buildPlan(
            source = sampleMetadata(10_000L),
            rawOptions = ExportOptions(playbackSpeed = 0.5f),
            capabilities = caps,
        ).getOrThrow()
        assertEquals(20_000L, slowPlan.effectiveDurationMs)
        assertEquals(0.5f, slowPlan.playbackSpeed, 0.001f)
    }

    @Test
    fun fadeAudioProcessorRampsFromZeroAtStart() {
        val proc = FadeAudioProcessor(fadeInMs = 100L, fadeOutMs = 100L, totalDurationMs = 1_000L)
        proc.configure(AudioFormat(8_000, 1, C.ENCODING_PCM_16BIT))
        val frames = 8_000
        val buf = ByteBuffer.allocateDirect(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { buf.putShort(10_000) }
        buf.flip()
        proc.queueInput(buf)
        val out = proc.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        val firstSample = out.getShort(0).toInt()
        val midSample = out.getShort(4_000 * 2).toInt()
        val lastSample = out.getShort((frames - 1) * 2).toInt()
        assertEquals(0, firstSample)
        assertEquals(10_000, midSample)
        assertTrue(lastSample < 500)
    }

    @Test
    fun computePcm16RmsCalculatesSilenceAndSquareWaveAccurately() {
        val silent = ByteBuffer.allocateDirect(8).order(ByteOrder.LITTLE_ENDIAN)
        repeat(4) { silent.putShort(0) }
        silent.flip()
        assertEquals(0f, MediaInspector.computePcm16Rms(silent), 0.0001f)

        val halfScale = ByteBuffer.allocateDirect(8).order(ByteOrder.LITTLE_ENDIAN)
        repeat(4) { halfScale.putShort(16_384) }
        halfScale.flip()
        assertEquals(0.5f, MediaInspector.computePcm16Rms(halfScale), 0.001f)

        val floatHalf = ByteBuffer.allocateDirect(16).order(ByteOrder.LITTLE_ENDIAN)
        repeat(4) { floatHalf.putFloat(0.5f) }
        floatHalf.flip()
        assertEquals(0.5f, MediaInspector.computePcmFloatRms(floatHalf), 0.001f)
    }

    @Test
    fun audioEnhancerBypassPassesPcm16ThroughUnchanged() {
        val proc = AudioEnhancerProcessor(enabledProvider = { false })
        proc.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        val buf = ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(12_345)
        buf.putShort(-22_222)
        buf.flip()
        proc.queueInput(buf)
        val out = proc.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(12_345, out.getShort().toInt())
        assertEquals(-22_222, out.getShort().toInt())
    }

    @Test
    fun exportPlanPropagatesFlipHorizontalAndAddedAudioStartMs() {
        val plan = ExportPlanCalculator.buildPlan(
            source = sampleMetadata(10_000L),
            rawOptions = ExportOptions(
                addedAudioUriString = "content://media/external/audio/media/5",
                addedAudioStartMs = 15_000L,
                flipHorizontal = true,
            ),
            capabilities = DeviceCapabilities(),
        ).getOrThrow()
        assertTrue(plan.flipHorizontal)
        assertEquals(15_000L, plan.addedAudioStartMs)
    }

    @Test
    fun pureArabicKashidaInsertsTatweelAccordingToLevel() {
        val raw = "السلام"
        assertEquals(raw, PureArabicKashida.apply(raw, 0))
        val level2 = PureArabicKashida.apply(raw, 2)
        assertTrue(level2.contains('\u0640'))
        assertEquals(raw.length + 2, level2.length)
    }

    @Test
    fun textLayerJsonCodecRoundtripsLayersWithTimingAndKashida() {
        val layers = listOf(
            VideoTextLayer(
                id = "t1",
                text = "أثر للفيديو",
                fontKey = "tajawal_bold",
                kashidaLevel = 2,
                normX = 0.42f,
                normY = 0.78f,
                startMs = 1_000L,
                endMs = 4_500L,
            ),
        )
        val decoded = TextLayerJsonCodec.decode(TextLayerJsonCodec.encode(layers))
        assertEquals(1, decoded.size)
        assertEquals("أثر للفيديو", decoded[0].text)
        assertEquals(2, decoded[0].kashidaLevel)
        assertEquals(1_000L, decoded[0].startMs)
        assertEquals(4_500L, decoded[0].endMs)
    }

    @Test
    fun upscaleGlEffectIsNotNoOpForAtharCinematicFxAndMasks() {
        val base = LiveShaderParams(
            detail = 0f,
            clarity = 0f,
            vibrance = 0f,
            exposure = 0f,
            warmth = 0f,
            contrast = 0f,
            shadows = 0f,
            antiBanding = false,
        )
        assertFalse(UpscaleGlEffect({ base.copy(vignette = 0.3f) }, false).isNoOp(1080, 1920))
        assertFalse(UpscaleGlEffect({ base.copy(flutedGlass = 0.4f) }, false).isNoOp(1080, 1920))
        assertFalse(UpscaleGlEffect({ base.copy(glitch = 0.2f) }, false).isNoOp(1080, 1920))
        assertFalse(UpscaleGlEffect({ base.copy(gradientScrim = 0.5f) }, false).isNoOp(1080, 1920))
        assertFalse(UpscaleGlEffect({ base.copy(cinemaMaskMode = 1) }, false).isNoOp(1080, 1920))
        assertFalse(UpscaleGlEffect({ base.copy(monochrome = true) }, false).isNoOp(1080, 1920))
    }

    @Test
    fun atharFilmPresetsApplyDistinctGradingProfiles() {
        val gold = ExportOptions().withPreset(EnhancementPreset.KODAK_GOLD)
        assertTrue(gold.warmthStrength > 0.2f)
        assertTrue(gold.filmGrainStrength > 0.1f)

        val noir = ExportOptions().withPreset(EnhancementPreset.BW_NOIR)
        assertEquals(0f, noir.vibranceStrength, 0.001f)
        assertTrue(noir.contrastStrength > 0.3f)
    }

    @Test
    fun atharBridgeParsesLayersAndEffectsAndRoundtripsCleanly() {
        val original = ExportOptions(
            postFormat = com.xrtm8.atharmotion.model.PostFormat.FEED,
            preset = EnhancementPreset.KODAK_GOLD,
            vignetteStrength = 0.35f,
            flutedGlassStrength = 0.45f,
            glitchStrength = 0.15f,
            gradientScrimStrength = 0.60f,
            filmGrainStrength = 0.22f,
            opticalGlowStrength = 0.18f,
            textLayers = listOf(
                VideoTextLayer(
                    id = "layer-1",
                    text = "أثر موشن",
                    kashidaLevel = 2,
                    normX = 0.5f,
                    normY = 0.72f,
                ),
            ),
        )
        val exportedJson = AtharProjectBridge.buildExportJson(original, "Test Clip")
        val imported = AtharProjectBridge.parseProjectJson(exportedJson)
        assertEquals(com.xrtm8.atharmotion.model.PostFormat.FEED, imported.postFormat)
        assertEquals(EnhancementPreset.KODAK_GOLD, imported.preset)
        assertEquals(0.35f, imported.vignette, 0.01f)
        assertEquals(0.45f, imported.flutedGlass, 0.01f)
        assertEquals(0.15f, imported.glitch, 0.01f)
        assertEquals(0.60f, imported.gradientScrim, 0.01f)
        assertEquals(1, imported.textLayers.size)
        assertEquals("أثر موشن", imported.textLayers[0].text)
        assertEquals(2, imported.textLayers[0].kashidaLevel)

        val applied = AtharProjectBridge.applyToOptions(imported, ExportOptions())
        assertFalse(applied.atharOverlayEnabled)
        assertEquals(1, applied.textLayers.size)
    }

    @Test
    fun videoFontManagerValidatesSfntAndOtfHeaders() {
        assertTrue(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader(byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x10)))
        assertTrue(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader("OTTO\u0000".toByteArray(Charsets.US_ASCII)))
        assertTrue(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader("true\u0000".toByteArray(Charsets.US_ASCII)))
        assertTrue(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader("ttcf\u0000".toByteArray(Charsets.US_ASCII)))

        assertFalse(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader(byteArrayOf()))
        assertFalse(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader(byteArrayOf(0x00, 0x01, 0x00)))
        assertFalse(com.xrtm8.atharmotion.engine.VideoFontManager.isValidFontHeader("PK\u0003\u0004".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun clarityEnhancerSupportsMultiChannelAudioWithoutCorruptingChannelZero() {
        val enhancer = com.xrtm8.atharmotion.engine.ClarityEnhancer(initialStrength = 70)
        enhancer.configure(48_000, channelCount = 6)
        val ch0Initial = enhancer.process(0.4f, channel = 0)
        // Processing channels 2..5 must not mutate channel 0's filter state.
        for (ch in 2..5) {
            val out = enhancer.process(0.8f, channel = ch)
            assertTrue(out.isFinite())
        }
        val enhancerClean = com.xrtm8.atharmotion.engine.ClarityEnhancer(initialStrength = 70)
        enhancerClean.configure(48_000, channelCount = 6)
        enhancerClean.process(0.4f, channel = 0)
        assertEquals(enhancerClean.process(0.25f, channel = 0), enhancer.process(0.25f, channel = 0), 0.0001f)
        assertTrue(ch0Initial.isFinite())
    }

    @Test
    fun textLayerJsonCodecClampsEndMsToAtLeastStartMs() {
        val raw = """[{"id":"t1","text":"اختبار","startMs":5000,"endMs":1200}]"""
        val decoded = TextLayerJsonCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals(5000L, decoded[0].startMs)
        assertEquals(5000L, decoded[0].endMs)
    }
}
