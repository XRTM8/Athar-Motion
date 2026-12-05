package com.xrtm8.atharmotion.engine

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.VideoMetadata
import kotlin.math.abs

/**
 * Builds Media3 [Composition] graphs for single-track and mixed-audio exports.
 * Pure factory separated from [ExportForegroundService] for clarity and testability.
 */
@UnstableApi
object ExportCompositionFactory {

    fun buildComposition(
        context: Context,
        source: VideoMetadata,
        plan: ExportPlan,
        options: ExportOptions,
    ): Composition {
        val mediaItemBuilder = MediaItem.Builder().setUri(source.uriString.toUri())
        if (plan.trimStartMs > 0L || plan.trimEndMs < source.durationMs) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(plan.trimStartMs)
                    .setEndPositionMs(plan.trimEndMs)
                    .build(),
            )
        }

        val sourceAudioProcessors = mutableListOf<AudioProcessor>()
        val removeVideoAudio = plan.muteAudio || plan.replaceOriginalAudio
        val hasSpeedChange = abs(plan.playbackSpeed - 1.0f) > 0.01f
        val speedPair = if (hasSpeedChange) {
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(presentationTimeUs: Long): Float = plan.playbackSpeed
                override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long): Long = C.TIME_UNSET
            }
            Effects.createExperimentalSpeedChangingEffect(speedProvider)
        } else {
            null
        }
        if (!removeVideoAudio) {
            if (speedPair != null) {
                sourceAudioProcessors += speedPair.first
            }
            if (abs(plan.originalAudioVolume - 1.0f) > 0.02f) {
                sourceAudioProcessors += VolumeAudioProcessor(plan.originalAudioVolume)
            }
            if (plan.audioNormalize) {
                sourceAudioProcessors += AudioEnhancerProcessor()
            }
        }

        val baseEffects = VideoEffectsFactory.buildExportEffects(context, plan, options)
        val videoEffects = if (speedPair != null) {
            listOf(speedPair.second) + baseEffects
        } else {
            baseEffects
        }
        val editedItem = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(removeVideoAudio)
            .setEffects(Effects(sourceAudioProcessors, videoEffects))
            .build()

        val primaryTracks = if (removeVideoAudio || !source.hasAudio) {
            setOf(C.TRACK_TYPE_VIDEO)
        } else {
            setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
        }
        val sequences = mutableListOf(
            EditedMediaItemSequence.Builder(primaryTracks)
                .addItem(editedItem)
                .build(),
        )

        val addedAudioUri = plan.addedAudioUriString
        if (!plan.muteAudio && !addedAudioUri.isNullOrBlank()) {
            val actualAudioDurMs = runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, addedAudioUri.toUri())
                    retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrDefault(0L)
            val rawStart = plan.addedAudioStartMs.coerceAtLeast(0L)
            val audioStart = if (actualAudioDurMs > 0L) {
                rawStart.coerceIn(0L, (actualAudioDurMs - 200L).coerceAtLeast(0L))
            } else {
                rawStart
            }
            val availDur = if (actualAudioDurMs > 0L) {
                (actualAudioDurMs - audioStart).coerceAtLeast(200L)
            } else {
                plan.effectiveDurationMs
            }
            val clipDur = minOf(plan.effectiveDurationMs, availDur)
            val willLoop = actualAudioDurMs > 0L && availDur < plan.effectiveDurationMs
            val audioClipItem = MediaItem.Builder()
                .setUri(addedAudioUri.toUri())
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(audioStart)
                        .setEndPositionMs(audioStart + clipDur)
                        .build(),
                )
                .build()
            val addedProcessors = mutableListOf<AudioProcessor>(
                VolumeAudioProcessor(plan.addedAudioVolume),
                FadeAudioProcessor(
                    fadeInMs = 300L,
                    fadeOutMs = if (willLoop) 0L else 300L,
                    totalDurationMs = clipDur,
                ),
            )
            if (plan.audioNormalize) {
                addedProcessors += AudioEnhancerProcessor()
            }
            val editedAudio = EditedMediaItem.Builder(audioClipItem)
                .setRemoveVideo(true)
                .setEffects(Effects(addedProcessors, emptyList()))
                .build()
            sequences += EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                .addItem(editedAudio)
                .setIsLooping(true)
                .build()
        }

        return Composition.Builder(sequences).apply {
            if (plan.toneMapHdrToSdr) {
                setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            }
        }.build()
    }
}
