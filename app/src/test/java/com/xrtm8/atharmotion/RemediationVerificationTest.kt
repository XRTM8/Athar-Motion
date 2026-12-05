package com.xrtm8.atharmotion

import com.xrtm8.atharmotion.engine.AppUpdater
import com.xrtm8.atharmotion.engine.AtharProjectBridge
import com.xrtm8.atharmotion.engine.Biquad
import com.xrtm8.atharmotion.engine.PureArabicKashida
import com.xrtm8.atharmotion.model.AtmosphereMask
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.KashidaMode
import com.xrtm8.atharmotion.model.KenBurnsMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.ProceduralPattern
import com.xrtm8.atharmotion.model.TextAnimationMode
import com.xrtm8.atharmotion.model.TextLayerJsonCodec
import com.xrtm8.atharmotion.model.TextWordSpan
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.model.VideoTextLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemediationVerificationTest {

    @Test
    fun sourceResolutionTargetDimensionsAreAlwaysEven() {
        val formats = listOf(PostFormat.ORIGINAL, PostFormat.REEL, PostFormat.STORY, PostFormat.FEED, PostFormat.LANDSCAPE)
        for (fmt in formats) {
            val (w, h) = ExportPlanCalculator.targetDimensions(
                format = fmt,
                resolution = OutputResolution.SOURCE,
                sourceWidth = 1083,
                sourceHeight = 1923,
            )
            assertEquals("Width must be even for $fmt", 0, w % 2)
            assertEquals("Height must be even for $fmt", 0, h % 2)
        }
    }

    @Test
    fun pureArabicKashidaHandlesDiacriticsAndLamAlif() {
        val diacriticWord = "مُحَمَّد"
        val stretched = PureArabicKashida.apply(diacriticWord, 2)
        assertTrue("Expected tatweel to be inserted in diacritic word", stretched.contains('\u0640'))

        val lamAlifWord = "سلام"
        val stretchedLam = PureArabicKashida.apply(lamAlifWord, 1)
        assertFalse("Must not break lam-alif ligature", stretchedLam.contains("ل\u0640ا"))
    }

    @Test
    fun appUpdaterValidatesTrustedGitHubHostsOnly() {
        assertTrue(AppUpdater.isTrustedUpdateHost("github.com"))
        assertTrue(AppUpdater.isTrustedUpdateHost("api.github.com"))
        assertTrue(AppUpdater.isTrustedUpdateHost("objects.githubusercontent.com"))
        assertTrue(AppUpdater.isTrustedUpdateHost("release-assets.githubusercontent.com"))
        assertFalse(AppUpdater.isTrustedUpdateHost("evil-github.com"))
        assertFalse(AppUpdater.isTrustedUpdateHost("example.com"))
        assertFalse(AppUpdater.isTrustedUpdateHost(null))
    }

    @Test
    fun biquadHandlesLowSampleRateAndZeroQWithoutNaN() {
        val biquad = Biquad()
        biquad.configurePeaking(sampleRateHz = 16_000, centreHz = 12_000f, gainDb = 2.4f, q = 1.2f)
        val out = biquad.process(0.5f)
        assertTrue(out.isFinite())

        biquad.reset()
        biquad.configurePeaking(sampleRateHz = 44_100, centreHz = 6_200f, gainDb = -3.0f, q = 0f)
        assertEquals(0.5f, biquad.process(0.5f), 0.0001f)
    }

    @Test
    fun textLayerJsonCodecSanitizesNonFiniteFloats() {
        val dirty = listOf(
            VideoTextLayer(
                id = "t1",
                text = "أثر",
                fontSizeSp = Float.NaN,
                strokeWidthPx = Float.POSITIVE_INFINITY,
                normX = Float.NEGATIVE_INFINITY,
                normY = 0.5f,
                rotationDeg = Float.NaN,
                scale = Float.POSITIVE_INFINITY,
            ),
        )
        val encoded = TextLayerJsonCodec.encode(dirty)
        val decoded = TextLayerJsonCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertTrue(decoded.first().fontSizeSp.isFinite())
        assertTrue(decoded.first().scale.isFinite())
    }

    @Test
    fun imageSourcePlanUsesCustomDurationAndKenBurns() {
        val imageMeta = VideoMetadata(
            uriString = "content://media/external/images/1",
            name = "AtharExport.png",
            width = 1080,
            height = 1920,
            displayWidth = 1080,
            displayHeight = 1920,
            durationMs = 8_000L,
            frameRate = 30.0,
            mimeType = "image/png",
            hasAudio = false,
            isHdr = false,
            sizeBytes = 500_000L,
            isImageSource = true,
        )
        val opts = ExportOptions(
            trimEndMs = 12_000L,
            kenBurnsMode = KenBurnsMode.ZOOM_IN,
        )
        val plan = ExportPlanCalculator.buildPlan(imageMeta, opts, DeviceCapabilities()).getOrThrow()
        assertEquals(12_000L, plan.effectiveDurationMs)
        assertEquals(KenBurnsMode.ZOOM_IN, plan.kenBurnsMode)
        assertTrue(plan.muteAudio)
    }

    @Test
    fun textAnimationModeRoundTripsThroughJsonCodec() {
        val layer = VideoTextLayer(
            id = "anim1",
            text = "أثر موشن",
            animationMode = TextAnimationMode.SLIDE_UP,
            balanceLines = true,
            backdropAlpha = 0.65f,
            backdropColorArgb = 0xFF221122.toInt(),
        )
        val decoded = TextLayerJsonCodec.decode(TextLayerJsonCodec.encode(listOf(layer)))
        assertEquals(1, decoded.size)
        assertEquals(TextAnimationMode.SLIDE_UP, decoded.first().animationMode)
        assertTrue(decoded.first().balanceLines)
        assertEquals(0.65f, decoded.first().backdropAlpha, 0.01f)
        assertEquals(0xFF221122.toInt(), decoded.first().backdropColorArgb)
    }

    @Test
    fun pureArabicKashidaBalancesMultilineParagraphs() {
        val poem = "أثر يبقى\nفي الذاكرة العربية الأصيلة"
        val balanced = PureArabicKashida.apply(poem, level = 1, balanceLines = true)
        val lines = balanced.split('\n')
        assertEquals(2, lines.size)
        assertTrue("Shorter first line should receive tatweel balancing", lines[0].contains('\u0640'))
    }

    @Test
    fun kashidaModesAndRichSpansRoundTripThroughCodec() {
        val stretched = PureArabicKashida.apply("جمال العربية", level = 2, mode = KashidaMode.PRE_FINAL)
        assertTrue(stretched.contains('\u0640'))

        val layer = VideoTextLayer(
            id = "rich1",
            text = "بسم الله الرحمن الرحيم",
            kashidaMode = KashidaMode.TEETH,
            lineHeightMult = 1.45f,
            curveAmount = -0.35f,
            spans = listOf(TextWordSpan(wordIndex = 1, colorArgb = 0xFFD4AF37.toInt(), scaleFactor = 1.25f)),
        )
        val decoded = TextLayerJsonCodec.decode(TextLayerJsonCodec.encode(listOf(layer))).single()
        assertEquals(KashidaMode.TEETH, decoded.kashidaMode)
        assertEquals(1.45f, decoded.lineHeightMult, 0.01f)
        assertEquals(-0.35f, decoded.curveAmount, 0.01f)
        assertEquals(1, decoded.spans.size)
        assertEquals(1, decoded.spans.first().wordIndex)
        assertEquals(0xFFD4AF37.toInt(), decoded.spans.first().colorArgb)
    }

    @Test
    fun extraClipsExtendPlanDurationAndCarryProceduralPattern() {
        val main = VideoMetadata(
            uriString = "content://media/external/video/1",
            name = "clip1.mp4",
            width = 1080,
            height = 1920,
            displayWidth = 1080,
            displayHeight = 1920,
            durationMs = 5_000L,
            frameRate = 30.0,
            mimeType = "video/mp4",
            hasAudio = true,
            isHdr = false,
            sizeBytes = 1_000_000L,
        )
        val extra = main.copy(uriString = "content://media/external/video/2", name = "clip2.mp4", durationMs = 3_500L)
        val opts = ExportOptions(
            proceduralPattern = ProceduralPattern.ISLAMIC_STAR,
            proceduralPatternAlpha = 0.40f,
            extraClips = listOf(extra),
        )
        val plan = ExportPlanCalculator.buildPlan(main, opts, DeviceCapabilities()).getOrThrow()
        assertEquals(8_500L, plan.effectiveDurationMs)
        assertEquals(ProceduralPattern.ISLAMIC_STAR, plan.proceduralPattern)
        assertEquals(0.40f, plan.proceduralPatternAlpha, 0.01f)
        assertEquals(1, plan.extraClips.size)
    }

    @Test
    fun atharProjectBridgeReadsAndWritesV3Schema() {
        val layer = VideoTextLayer(
            id = "l1",
            text = "أثر موشن",
            fontKey = "alkalami",
            backdropAlpha = 0.55f,
            kashidaMode = KashidaMode.SMART,
            lineHeightMult = 1.3f,
            curveAmount = 0.25f,
            startMs = 500L,
            endMs = 3_200L,
            animationMode = TextAnimationMode.SLIDE_UP,
            spans = listOf(TextWordSpan(wordIndex = 1, colorArgb = 0xFFD4AF37.toInt(), scaleFactor = 1.1f)),
        )
        val options = ExportOptions(
            postFormat = PostFormat.FEED,
            shadowWarmth = 0.4f,
            midtoneTint = -0.3f,
            highlightWarmth = 0.6f,
            proceduralPattern = ProceduralPattern.ISLAMIC_STAR,
            proceduralPatternAlpha = 0.35f,
            kenBurnsMode = KenBurnsMode.ZOOM_IN,
            atmosphereMask = AtmosphereMask.OLIVE,
            atmosphereMaskOpacity = 0.65f,
            playbackSpeed = 1.5f,
            textLayers = listOf(layer),
        )
        val exportedJson = AtharProjectBridge.buildExportJson(options, "Ecosystem Test")
        assertEquals(3, exportedJson.optInt("athar_schema_version"))
        assertEquals("graphics_only", exportedJson.optString("overlay_mode"))
        assertTrue(exportedJson.has("canvas"))
        assertTrue(exportedJson.has("motion"))

        val parsed = AtharProjectBridge.parseProjectJson(exportedJson)
        assertEquals("Ecosystem Test", parsed.title)
        assertEquals(PostFormat.FEED, parsed.postFormat)
        assertEquals(ProceduralPattern.ISLAMIC_STAR, parsed.proceduralPattern)
        assertEquals(0.35f, parsed.proceduralPatternAlpha, 0.01f)
        assertEquals(0.4f, parsed.shadowWarmth, 0.05f)
        assertEquals(-0.3f, parsed.midtoneTint, 0.05f)
        assertEquals(0.6f, parsed.highlightWarmth, 0.05f)
        assertEquals(KenBurnsMode.ZOOM_IN, parsed.kenBurnsMode)
        assertEquals(AtmosphereMask.OLIVE, parsed.atmosphereMask)
        assertEquals(0.65f, parsed.atmosphereMaskOpacity ?: 0f, 0.02f)
        assertEquals(1.5f, parsed.playbackSpeed ?: 0f, 0.02f)
        assertEquals(1, parsed.textLayers.size)
        val parsedLayer = parsed.textLayers.first()
        assertEquals("alkalami", parsedLayer.fontKey)
        assertEquals(500L, parsedLayer.startMs)
        assertEquals(3_200L, parsedLayer.endMs)
        assertEquals(TextAnimationMode.SLIDE_UP, parsedLayer.animationMode)
        assertEquals(0.55f, parsedLayer.backdropAlpha, 0.02f)
        assertEquals(0.25f, parsedLayer.curveAmount, 0.02f)
        assertEquals(1, parsedLayer.spans.size)
        assertEquals(1, parsedLayer.spans.first().wordIndex)
    }
}
