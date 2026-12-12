package com.xrtm8.atharmotion.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object ExportPlanCalculator {
    fun buildPlan(
        source: VideoMetadata,
        rawOptions: ExportOptions,
        capabilities: DeviceCapabilities,
    ): Result<ExportPlan> {
        if (source.displayWidth <= 0 || source.displayHeight <= 0 || source.durationMs <= 0L) {
            return Result.failure(
                LocalizedExportException(AppError.InvalidSourceVideo, "Invalid source video dimensions or duration."),
            )
        }
        val options = rawOptions.normalizedForPlatform(capabilities)
        val effectiveSourceWidth = if (options.rotationDegrees % 180 != 0) source.displayHeight else source.displayWidth
        val effectiveSourceHeight = if (options.rotationDegrees % 180 != 0) source.displayWidth else source.displayHeight

        val allow4k = capabilities.fourKBlockReason(options.platform) == FourKBlockReason.NONE
        val effectiveResolution = if (options.resolution == OutputResolution.SOURCE &&
            minOf(effectiveSourceWidth, effectiveSourceHeight) > 1080 &&
            !allow4k
        ) {
            OutputResolution.FHD_1080P
        } else {
            options.resolution
        }

        val (width, height) = targetDimensions(
            format = options.postFormat,
            resolution = effectiveResolution,
            sourceWidth = effectiveSourceWidth,
            sourceHeight = effectiveSourceHeight,
        )

        val trimStart = if (source.isImageSource) 0L else options.trimStartMs.coerceIn(0L, (source.durationMs - 500L).coerceAtLeast(0L))
        val rawEnd = options.trimEndMs ?: source.durationMs
        val trimEnd = if (source.isImageSource) {
            rawEnd.coerceIn(1_000L, 60_000L)
        } else {
            rawEnd.coerceIn((trimStart + 500L).coerceAtMost(source.durationMs), source.durationMs)
        }
        val speed = if (source.isImageSource) 1.0f else options.playbackSpeed.coerceIn(0.5f, 2.0f)
        val mainEffectiveDuration = if (source.isImageSource) {
            trimEnd.coerceAtLeast(1_000L)
        } else {
            ((trimEnd - trimStart) / speed.toDouble()).roundToLong().coerceAtLeast(1L)
        }
        val extraDurationMs = options.extraClips.sumOf { it.durationMs.coerceAtLeast(1_000L) }
        val effectiveDuration = (mainEffectiveDuration + extraDurationMs).coerceAtLeast(1L)

        val requestedFps = options.targetFps.fps
        val effectiveTargetFps = if (requestedFps != null && source.frameRate > requestedFps + 1.0) {
            requestedFps
        } else {
            null
        }
        val outputFps = (effectiveTargetFps?.toDouble() ?: source.frameRate).coerceAtLeast(24.0)

        val useHevc = (options.codec == VideoCodecChoice.HEVC || (source.isHdr && options.keepHdr)) &&
            capabilities.supportsHevcFor(effectiveResolution)
        val bitrate = computeBitrate(
            resolution = effectiveResolution,
            quality = options.quality,
            hevc = useHevc,
            source = source,
            targetWidth = width,
            targetHeight = height,
            outputFps = outputFps,
        )

        val cropRect = if (options.framing == FramingMode.COVER) {
            computeCoverCrop(
                sourceWidth = effectiveSourceWidth,
                sourceHeight = effectiveSourceHeight,
                targetWidth = width,
                targetHeight = height,
                offsetX = options.cropOffsetX,
                offsetY = options.cropOffsetY,
            )
        } else {
            null
        }

        val hasExtraAudio = options.extraClips.any { it.hasAudio }
        val hasAddedAudio = !options.muteAudio && !options.addedAudioUriString.isNullOrBlank()
        val keepSourceAudio = !options.muteAudio && (source.hasAudio || hasExtraAudio) && !(hasAddedAudio && options.replaceOriginalAudio)
        val muteAllAudio = options.muteAudio || (!source.hasAudio && !hasExtraAudio && !hasAddedAudio)
        val plan = ExportPlan(
            targetWidth = width,
            targetHeight = height,
            bitrateBps = bitrate,
            useHevc = useHevc,
            toneMapHdrToSdr = source.isHdr && !options.keepHdr,
            muteAudio = muteAllAudio,
            audioNormalize = !muteAllAudio && options.audioNormalize,
            audioBitrateBps = if (muteAllAudio) 0 else options.audioQuality.bitrateBps,
            addedAudioUriString = if (hasAddedAudio) options.addedAudioUriString else null,
            replaceOriginalAudio = !keepSourceAudio,
            originalAudioVolume = options.originalAudioVolume.coerceIn(0f, 1.5f),
            addedAudioVolume = options.addedAudioVolume.coerceIn(0f, 1.5f),
            addedAudioStartMs = options.addedAudioStartMs.coerceAtLeast(0L),
            atharOverlayPath = if (options.atharOverlayEnabled) options.atharOverlayPath else null,
            targetFps = effectiveTargetFps,
            rotationDegrees = options.rotationDegrees,
            flipHorizontal = options.flipHorizontal,
            trimStartMs = trimStart,
            trimEndMs = trimEnd,
            effectiveDurationMs = effectiveDuration,
            cropRect = cropRect,
            playbackSpeed = speed,
            textLayers = options.textLayers,
            kenBurnsMode = options.kenBurnsMode,
            atmosphereMask = options.atmosphereMask,
            atmosphereMaskOpacity = options.atmosphereMaskOpacity.coerceIn(0.1f, 1.0f),
            proceduralPattern = options.proceduralPattern,
            proceduralPatternAlpha = options.proceduralPatternAlpha.coerceIn(0.05f, 1.0f),
            extraClips = options.extraClips,
        )

        val requiredBytes = (plan.estimatedBytes * 1.6).toLong() + 32L * 1024L * 1024L
        if (capabilities.freeStorageBytes < requiredBytes) {
            val reqMb = (requiredBytes / (1024L * 1024L)).coerceAtLeast(1L)
            val availMb = (capabilities.freeStorageBytes / (1024L * 1024L)).coerceAtLeast(0L)
            return Result.failure(
                LocalizedExportException(
                    AppError.InsufficientStorage(reqMb, availMb),
                    "Insufficient free storage for export.",
                ),
            )
        }
        return Result.success(plan)
    }

    fun buildSmartOutputName(sourceName: String, options: ExportOptions, nowMs: Long = System.currentTimeMillis()): String {
        val base = sourceName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9\\u0600-\\u06FF_-]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "Video" }
        val plat = when (options.platform) {
            PlatformPreset.INSTAGRAM -> "IG"
            PlatformPreset.TIKTOK -> "TT"
            PlatformPreset.YOUTUBE -> "YT"
            PlatformPreset.FACEBOOK -> "FB"
        }
        val fmt = options.postFormat.name.lowercase().replaceFirstChar { it.uppercase() }
        val res = options.resolution.label
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMs))
        return "AtharMotion_${base}_${plat}_${fmt}_${res}_$stamp.mp4"
    }

    fun targetDimensions(
        format: PostFormat,
        resolution: OutputResolution,
        sourceWidth: Int = 0,
        sourceHeight: Int = 0,
    ): Pair<Int, Int> {
        val shortEdge = when (resolution) {
            OutputResolution.SOURCE -> {
                if (sourceWidth > 0 && sourceHeight > 0) {
                    (minOf(sourceWidth, sourceHeight) and -2).coerceAtLeast(240)
                } else {
                    1080
                }
            }
            else -> resolution.shortEdge
        }
        return when (format) {
            PostFormat.ORIGINAL -> {
                if (sourceWidth > 0 && sourceHeight > 0) {
                    if (sourceWidth <= sourceHeight) {
                        val w = shortEdge and -2
                        val h = ((shortEdge.toDouble() * sourceHeight / sourceWidth).roundToInt() and -2).coerceAtLeast(240)
                        w to h
                    } else {
                        val h = shortEdge and -2
                        val w = ((shortEdge.toDouble() * sourceWidth / sourceHeight).roundToInt() and -2).coerceAtLeast(240)
                        w to h
                    }
                } else {
                    shortEdge to ((shortEdge * 16 / 9) and -2)
                }
            }
            PostFormat.REEL, PostFormat.STORY -> shortEdge to ((shortEdge * 16 / 9) and -2)
            PostFormat.FEED -> shortEdge to ((shortEdge * 5f / 4f).roundToInt() and -2)
            PostFormat.LANDSCAPE -> ((shortEdge * 16 / 9) and -2) to shortEdge
        }
    }

    fun computeBitrate(
        resolution: OutputResolution,
        quality: QualityMode,
        hevc: Boolean,
        source: VideoMetadata? = null,
        targetWidth: Int = 0,
        targetHeight: Int = 0,
        outputFps: Double = 30.0,
    ): Int {
        val effectiveRes = if (resolution == OutputResolution.SOURCE) {
            val minEdge = minOf(targetWidth, targetHeight)
            if (minEdge >= 1800) OutputResolution.UHD_4K else OutputResolution.FHD_1080P
        } else {
            resolution
        }
        val fpsScale = if (outputFps >= 48.0) 1.25 else 1.0
        val ceilingBase = when (effectiveRes) {
            OutputResolution.SOURCE, OutputResolution.FHD_1080P -> when (quality) {
                QualityMode.MAXIMUM -> (12_000_000 * fpsScale).roundToInt()
                QualityMode.BALANCED -> (7_000_000 * fpsScale).roundToInt()
                QualityMode.COMPACT -> (3_800_000 * fpsScale).roundToInt()
            }
            OutputResolution.UHD_4K -> when (quality) {
                QualityMode.MAXIMUM -> (28_000_000 * fpsScale).roundToInt()
                QualityMode.BALANCED -> (18_000_000 * fpsScale).roundToInt()
                QualityMode.COMPACT -> (10_000_000 * fpsScale).roundToInt()
            }
        }
        val ceilingBps = if (hevc) (ceilingBase * 0.78).roundToInt() else ceilingBase

        if (source == null || source.isImageSource || source.sizeBytes <= 0L || source.durationMs <= 0L) {
            return ceilingBps
        }

        val sourceTotalBps = (source.sizeBytes * 8_000.0) / source.durationMs.toDouble()
        val approxAudioBps = if (source.hasAudio) 128_000.0 else 0.0
        val sourceVideoBps = (sourceTotalBps - approxAudioBps).coerceAtLeast(300_000.0)

        val sourcePixels = (source.displayWidth.toDouble() * source.displayHeight.toDouble()).coerceAtLeast(1.0)
        val targetPixels = if (targetWidth > 0 && targetHeight > 0) {
            targetWidth.toDouble() * targetHeight.toDouble()
        } else {
            sourcePixels
        }
        val upscaleRatio = (targetPixels / sourcePixels).coerceIn(0.5, 4.0)

        val multiplier = if (quality == QualityMode.COMPACT) {
            if (upscaleRatio <= 1.05) 0.72 else (0.72 * kotlin.math.sqrt(upscaleRatio)).coerceAtMost(1.05)
        } else if (upscaleRatio <= 1.05) {
            if (quality == QualityMode.MAXIMUM) 1.30 else 1.08
        } else {
            val scale = kotlin.math.sqrt(upscaleRatio)
            if (quality == QualityMode.MAXIMUM) {
                (1.30 * scale).coerceAtMost(1.9)
            } else {
                (1.08 * scale).coerceAtMost(1.55)
            }
        }

        var sourceCappedBps = sourceVideoBps * multiplier
        if (hevc && !source.mimeType.contains("hevc", ignoreCase = true) && !source.mimeType.contains("h265", ignoreCase = true)) {
            sourceCappedBps *= 0.78
        }

        val minFloor = when (effectiveRes) {
            OutputResolution.SOURCE, OutputResolution.FHD_1080P -> if (quality == QualityMode.COMPACT) 800_000 else 1_400_000
            OutputResolution.UHD_4K -> if (quality == QualityMode.COMPACT) 2_500_000 else 4_500_000
        }
        return sourceCappedBps.roundToInt().coerceIn(minFloor.coerceAtMost(ceilingBps), ceilingBps)
    }

    fun computeCoverCrop(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
        offsetX: Float,
        offsetY: Float,
    ): NormalizedCropRect? {
        if (sourceWidth <= 0 || sourceHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) return null
        val sourceAspect = sourceWidth.toDouble() / sourceHeight.toDouble()
        val targetAspect = targetWidth.toDouble() / targetHeight.toDouble()
        if (kotlin.math.abs(sourceAspect - targetAspect) < 0.002) return null

        val clampedX = offsetX.coerceIn(-1f, 1f)
        val clampedY = offsetY.coerceIn(-1f, 1f)

        return if (sourceAspect > targetAspect) {
            val visibleHalfWidth = (targetAspect / sourceAspect).toFloat().coerceIn(0.05f, 1f)
            val maxShift = 1f - visibleHalfWidth
            val center = clampedX * maxShift
            NormalizedCropRect(
                left = (center - visibleHalfWidth).coerceIn(-1f, 1f),
                right = (center + visibleHalfWidth).coerceIn(-1f, 1f),
                bottom = -1f,
                top = 1f,
            )
        } else {
            val visibleHalfHeight = (sourceAspect / targetAspect).toFloat().coerceIn(0.05f, 1f)
            val maxShift = 1f - visibleHalfHeight
            val center = clampedY * maxShift
            NormalizedCropRect(
                left = -1f,
                right = 1f,
                bottom = (center - visibleHalfHeight).coerceIn(-1f, 1f),
                top = (center + visibleHalfHeight).coerceIn(-1f, 1f),
            )
        }
    }
}
