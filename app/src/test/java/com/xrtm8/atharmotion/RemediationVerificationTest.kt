package com.xrtm8.atharmotion

import com.xrtm8.atharmotion.engine.AppUpdater
import com.xrtm8.atharmotion.engine.Biquad
import com.xrtm8.atharmotion.engine.PureArabicKashida
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.TextLayerJsonCodec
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
}
