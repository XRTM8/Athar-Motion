package com.xrtm8.atharmotion

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import com.xrtm8.atharmotion.engine.AtharProjectBridge
import com.xrtm8.atharmotion.engine.ImportedAtharProject
import com.xrtm8.atharmotion.engine.VolumeAudioProcessor
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.VideoMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
class AtharBridgeAndAudioMixTest {

    @Test
    fun atharProjectAppliesFormatPresetAndColorDeltas() {
        val imported = ImportedAtharProject(
            title = "Ramadan Quote",
            postFormat = PostFormat.FEED,
            preset = EnhancementPreset.CINEMA,
            contrastDelta = 0.15f,
            shadowsDelta = -0.10f,
            warmthDelta = 0.20f,
            vibranceDelta = 0.10f,
            overlayPngPath = null,
            thumbnailPngPath = null,
        )
        val updated = AtharProjectBridge.applyToOptions(imported, ExportOptions())
        assertEquals(PostFormat.FEED, updated.postFormat)
        assertEquals(EnhancementPreset.CUSTOM, updated.preset)
        assertTrue(updated.contrastStrength > 0.20f)
        assertTrue(updated.warmthStrength > 0.20f)
    }

    @Test
    fun volumeAudioProcessorScalesPcm16AndClampsWithoutOverflow() {
        val processor = VolumeAudioProcessor(gain = 0.5f)
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        val buf = ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(10_000)
        buf.putShort(-10_000)
        buf.flip()
        processor.queueInput(buf)
        val out = processor.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(5_000, out.getShort().toInt())
        assertEquals(-5_000, out.getShort().toInt())
    }

    @Test
    fun mutedSourceWithAddedAudioProducesUnmutedExportPlan() {
        val silentVideo = VideoMetadata(
            uriString = "content://media/external/video/media/1",
            name = "silent.mp4",
            width = 1080,
            height = 1920,
            displayWidth = 1080,
            displayHeight = 1920,
            durationMs = 10_000L,
            frameRate = 30.0,
            mimeType = "video/avc",
            hasAudio = false,
            isHdr = false,
            sizeBytes = 10_000_000L,
        )
        val plan = ExportPlanCalculator.buildPlan(
            source = silentVideo,
            rawOptions = ExportOptions(
                addedAudioUriString = "content://media/external/audio/media/9",
                addedAudioName = "track.mp3",
                replaceOriginalAudio = false,
            ),
            capabilities = DeviceCapabilities(),
        ).getOrThrow()
        assertFalse(plan.muteAudio)
        assertEquals("content://media/external/audio/media/9", plan.addedAudioUriString)
        assertTrue(plan.replaceOriginalAudio)
    }

    @Test
    fun loadOverlayBitmapReturnsNullForMissingOrBlankPath() {
        assertNull(AtharProjectBridge.loadOverlayBitmap(null))
        assertNull(AtharProjectBridge.loadOverlayBitmap(""))
        assertNull(AtharProjectBridge.loadOverlayBitmap("Z:/definitely/does/not/exist/overlay.png"))
    }

    @Test
    fun volumeAudioProcessorClampsGainAboveOneWithoutWraparound() {
        val processor = VolumeAudioProcessor(gain = 1.5f)
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        val buf = ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(30_000)
        buf.putShort(-30_000)
        buf.flip()
        processor.queueInput(buf)
        val out = processor.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(Short.MAX_VALUE.toInt(), out.getShort().toInt())
        assertEquals(Short.MIN_VALUE.toInt(), out.getShort().toInt())
    }
}
