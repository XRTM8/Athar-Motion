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
        if (source.isImageSource) {
            mediaItemBuilder.setImageDurationMs(plan.effectiveDurationMs)
        } else if (plan.trimStartMs < plan.trimEndMs && (plan.trimStartMs > 0L || plan.trimEndMs < source.durationMs)) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(plan.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(plan.trimEndMs)
                    .build(),
            )
        }

        val sourceAudioProcessors = mutableListOf<AudioProcessor>()
        val removeVideoAudio = source.isImageSource || plan.muteAudio || plan.replaceOriginalAudio
        val hasSpeedChange = !source.isImageSource && abs(plan.playbackSpeed - 1.0f) > 0.01f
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
            .apply {
                if (source.isImageSource) {
                    setFrameRate(plan.targetFps ?: 30)
                    setDurationUs(plan.effectiveDurationMs * 1_000L)
                }
            }
            .setEffects(Effects(sourceAudioProcessors, videoEffects))
            .build()

        val primaryTracks = if (removeVideoAudio || (!source.hasAudio && plan.extraClips.none { it.hasAudio })) {
            setOf(C.TRACK_TYPE_VIDEO)
        } else {
            setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
        }
        val primarySequenceBuilder = EditedMediaItemSequence.Builder(primaryTracks)
            .addItem(editedItem)
        val extraPlan = plan.copy(
            cropRect = null,
            rotationDegrees = 0,
            flipHorizontal = false,
            textLayers = emptyList(),
            kenBurnsMode = com.xrtm8.atharmotion.model.KenBurnsMode.NONE,
        )
        val extraEffects = VideoEffectsFactory.buildExportEffects(context, extraPlan, options)
        val extraAudioProcessors = mutableListOf<AudioProcessor>()
        if (!plan.muteAudio && !plan.replaceOriginalAudio) {
            if (abs(plan.originalAudioVolume - 1.0f) > 0.02f) {
                extraAudioProcessors += VolumeAudioProcessor(plan.originalAudioVolume)
            }
            if (plan.audioNormalize) {
                extraAudioProcessors += AudioEnhancerProcessor()
            }
        }
        plan.extraClips.forEach { extra ->
            val extraMediaBuilder = MediaItem.Builder().setUri(extra.uriString.toUri())
            if (extra.isImageSource) {
                extraMediaBuilder.setImageDurationMs(extra.durationMs.coerceAtLeast(1_000L))
            }
            val extraRemoveAudio = extra.isImageSource || plan.muteAudio || plan.replaceOriginalAudio
            val extraEdited = EditedMediaItem.Builder(extraMediaBuilder.build())
                .setRemoveAudio(extraRemoveAudio)
                .apply {
                    if (extra.isImageSource) {
                        setFrameRate(plan.targetFps ?: 30)
                        setDurationUs(extra.durationMs.coerceAtLeast(1_000L) * 1_000L)
                    }
                }
                .setEffects(Effects(if (extraRemoveAudio) emptyList() else extraAudioProcessors, extraEffects))
                .build()
            primarySequenceBuilder.addItem(extraEdited)
        }
        val sequences = mutableListOf(
            primarySequenceBuilder.build(),
        )

        val addedAudioUri = plan.addedAudioUriString
        if (!plan.muteAudio && !addedAudioUri.isNullOrBlank()) {
            val actualAudioDurMs = MediaRetrieverHelper.extractDurationMs(context, addedAudioUri.toUri())
            if (actualAudioDurMs > 0L) {
                val rawStart = plan.addedAudioStartMs.coerceAtLeast(0L)
                val maxStart = (actualAudioDurMs - 200L).coerceAtLeast(0L)
                val audioStart = rawStart.coerceIn(0L, maxStart)
                val availDur = (actualAudioDurMs - audioStart).coerceAtLeast(1L)
                val preSpeedNeededMs = if (hasSpeedChange) {
                    (plan.effectiveDurationMs * plan.playbackSpeed).toLong().coerceAtLeast(200L)
                } else {
                    plan.effectiveDurationMs
                }
                val clipDur = minOf(preSpeedNeededMs, availDur)
                val willLoop = availDur < preSpeedNeededMs
                val postSpeedClipDur = if (hasSpeedChange) {
                    (clipDur / plan.playbackSpeed).toLong().coerceAtLeast(1L)
                } else {
                    clipDur
                }
                val audioClipItem = MediaItem.Builder()
                    .setUri(addedAudioUri.toUri())
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audioStart)
                            .setEndPositionMs(audioStart + clipDur)
                            .build(),
                    )
                    .build()
                val addedProcessors = mutableListOf<AudioProcessor>()
                if (hasSpeedChange) {
                    val addedSpeedProvider = object : SpeedProvider {
                        override fun getSpeed(presentationTimeUs: Long): Float = plan.playbackSpeed
                        override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long): Long = C.TIME_UNSET
                    }
                    addedProcessors += Effects.createExperimentalSpeedChangingEffect(addedSpeedProvider).first
                }
                addedProcessors += VolumeAudioProcessor(plan.addedAudioVolume)
                if (plan.audioNormalize) {
                    addedProcessors += AudioEnhancerProcessor()
                }
                addedProcessors += FadeAudioProcessor(
                    fadeInMs = 300L,
                    fadeOutMs = if (willLoop) 0L else 300L,
                    totalDurationMs = postSpeedClipDur,
                )
                val editedAudio = EditedMediaItem.Builder(audioClipItem)
                    .setRemoveVideo(true)
                    .setEffects(Effects(addedProcessors, emptyList()))
                    .build()
                val seqBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                    .addItem(editedAudio)
                if (willLoop) {
                    seqBuilder.setIsLooping(true)
                }
                sequences += seqBuilder.build()
            }
        }

        return Composition.Builder(sequences).apply {
            if (plan.toneMapHdrToSdr) {
                setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            }
        }.build()
    }
}
