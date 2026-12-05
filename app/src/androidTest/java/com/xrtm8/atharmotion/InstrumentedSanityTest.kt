package com.xrtm8.atharmotion

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.engine.MediaInspector
import com.xrtm8.atharmotion.engine.VideoEffectsFactory
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.VideoMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@UnstableApi
class InstrumentedSanityTest {

    @Test
    fun deviceCapabilitiesAndExportEffectsBuildCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val caps = MediaInspector.inspectDeviceCapabilities(context)
        assertTrue(caps.freeStorageBytes > 0L)

        val options = ExportOptions(
            filmGrainStrength = 0.25f,
            opticalGlowStrength = 0.30f,
            playbackSpeed = 1.5f,
        )
        val plan = ExportPlan(
            targetWidth = 1080,
            targetHeight = 1920,
            bitrateBps = 8_000_000,
            useHevc = false,
            toneMapHdrToSdr = false,
            muteAudio = false,
            audioNormalize = true,
            targetFps = null,
            rotationDegrees = 0,
            trimStartMs = 0L,
            trimEndMs = 5_000L,
            effectiveDurationMs = 3_333L,
            cropRect = null,
            playbackSpeed = 1.5f,
        )
        val effects = VideoEffectsFactory.buildExportEffects(context, plan, options)
        assertTrue(effects.isNotEmpty())
    }

    @Test
    fun preferencesStorePersistsGrainGlowSpeedAndBatchFormatOverride() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)

        val preset = CustomPreset(
            id = "test-id",
            name = "Test Film",
            deblockStrength = 0.1f,
            denoiseStrength = 0.2f,
            detailStrength = 0.6f,
            clarityStrength = 0.3f,
            vibranceStrength = 0.2f,
            exposureStrength = 0f,
            warmthStrength = 0.1f,
            contrastStrength = 0.15f,
            shadowsStrength = 0.05f,
            filmGrainStrength = 0.42f,
            opticalGlowStrength = 0.33f,
        )
        store.saveCustomPresets(listOf(preset))
        val loadedPreset = store.loadCustomPresets().first { it.id == "test-id" }
        assertEquals(0.42f, loadedPreset.filmGrainStrength, 0.001f)
        assertEquals(0.33f, loadedPreset.opticalGlowStrength, 0.001f)

        val item = BatchQueueItem(
            id = "batch-1",
            metadata = VideoMetadata(
                uriString = "content://media/external/video/media/1",
                name = "sample.mp4",
                width = 1080,
                height = 1920,
                displayWidth = 1080,
                displayHeight = 1920,
                durationMs = 5_000L,
                frameRate = 30.0,
                mimeType = "video/avc",
                hasAudio = true,
                isHdr = false,
                sizeBytes = 1_000_000L,
            ),
            status = BatchItemStatus.QUEUED,
            postFormatOverride = PostFormat.FEED,
        )
        store.saveBatchQueue(listOf(item))
        val loadedItem = store.loadBatchQueue().first { it.id == "batch-1" }
        assertEquals(PostFormat.FEED, loadedItem.postFormatOverride)
    }
}
