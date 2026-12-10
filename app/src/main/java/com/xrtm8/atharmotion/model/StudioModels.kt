package com.xrtm8.atharmotion.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false),
}

enum class PlatformPreset(val label: String) {
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
}

enum class PostFormat(val aspectLabel: String, val ratioWidth: Int, val ratioHeight: Int) {
    ORIGINAL("Original", 0, 0),
    REEL("9:16", 9, 16),
    FEED("4:5", 4, 5),
    STORY("9:16", 9, 16),
    LANDSCAPE("16:9", 16, 9),
}

enum class QualityMode {
    MAXIMUM,
    BALANCED,
    COMPACT,
}

enum class FramingMode {
    CONTAIN,
    COVER,
}

enum class OutputResolution(val shortEdge: Int, val label: String) {
    SOURCE(0, "Original"),
    FHD_1080P(1080, "1080p"),
    UHD_4K(2160, "4K"),
}

enum class VideoCodecChoice(val label: String) {
    H264("H.264"),
    HEVC("HEVC"),
}

enum class TargetFps(val fps: Int?) {
    SOURCE(null),
    FPS_30(30),
    FPS_60(60),
}

enum class AudioQuality(val bitrateBps: Int, val label: String) {
    AAC_128(128_000, "128k"),
    AAC_192(192_000, "192k"),
    AAC_320(320_000, "320k"),
}

enum class BatchItemStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class BatchQueueItem(
    val id: String,
    val metadata: VideoMetadata,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val postFormatOverride: PostFormat? = null,
    val trimStartMsOverride: Long? = null,
    val trimEndMsOverride: Long? = null,
    val cropOffsetXOverride: Float? = null,
    val cropOffsetYOverride: Float? = null,
    val rotationDegreesOverride: Int? = null,
    val presetOverride: EnhancementPreset? = null,
    val outputUriString: String? = null,
    val outputSizeBytes: Long = 0L,
    val error: AppError? = null,
    val errorMessage: String? = null,
)

enum class EnhancementPreset {
    NATURAL,
    CRISP_TEXT,
    LOW_LIGHT,
    CINEMA,
    KODAK_GOLD,
    CINESTILL_800T,
    BW_NOIR,
    SOCIAL_POP,
    CUSTOM,
}

enum class FourKBlockReason {
    NONE,
    PLATFORM_LIMIT,
    DEVICE_UNSUPPORTED,
}

sealed interface AppError {
    data object InvalidSourceVideo : AppError
    data class InsufficientStorage(val requiredMb: Long, val availableMb: Long) : AppError
    data class UnableToReadVideo(val detail: String? = null) : AppError
    data class UnableToPrepareExport(val detail: String? = null) : AppError
    data object NoVideoPlayerFound : AppError
    data object ExportMissingAudio : AppError
    data object ExportDurationMismatch : AppError
    data class ExportDimensionMismatch(
        val actualWidth: Int,
        val actualHeight: Int,
        val expectedWidth: Int,
        val expectedHeight: Int,
    ) : AppError
    data object ExportTimedOut : AppError
    data class GenericFailure(val detail: String) : AppError
}

class LocalizedExportException(val appError: AppError, message: String) : IllegalStateException(message)

enum class AtmosphereMask(val assetName: String?, val labelEn: String, val labelAr: String) {
    NONE(null, "None", "بدون"),
    OLIVE("mask_olive_dappled.webp", "Olive Shade", "ظل زيتون"),
    PALM("mask_palm_canopy.webp", "Palm Shade", "ظل نخيل"),
    SUNSET("mask_sunset_leak.webp", "Sunset Leak", "ضوء غروب"),
    PRISM("mask_prism_caustic.webp", "Prism", "انكسار ضوئي"),
    INCENSE("mask_smoke_incense.webp", "Incense", "دخان بخور"),
    MIST("mask_smoke_ambient_mist.webp", "Mist", "ضباب ناعم"),
    HALO("mask_smoke_halo.webp", "Smoke Halo", "هالة دخان"),
}

enum class KenBurnsMode(val labelEn: String, val labelAr: String) {
    NONE("Static", "ثابت"),
    ZOOM_IN("Zoom In", "تقريب بطيء"),
    ZOOM_OUT("Zoom Out", "تبعيد بطيء"),
    PAN_LEFT("Pan", "تحريك أفقي"),
}

enum class ProceduralPattern(val labelEn: String, val labelAr: String) {
    NONE("None", "بدون"),
    GRID("Grid", "شبكة"),
    DOTS("Dots", "نقاط"),
    FRAME_BORDER("Editorial Frame", "إطار تحريري"),
    ISLAMIC_STAR("Geometric Star", "نجمة هندسية"),
}

data class VideoMetadata(
    val uriString: String,
    val name: String,
    val width: Int,
    val height: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val durationMs: Long,
    val frameRate: Double,
    val mimeType: String,
    val hasAudio: Boolean,
    val isHdr: Boolean,
    val sizeBytes: Long,
    val isImageSource: Boolean = false,
)

data class DeviceCapabilities(
    val supports1080pH264: Boolean = true,
    val supports1080pHevc: Boolean = false,
    val supports4kH264: Boolean = false,
    val supports4kHevc: Boolean = false,
    val thermalStatus: Int = 0,
    val freeStorageBytes: Long = Long.MAX_VALUE,
) {
    val supports4k: Boolean get() = supports4kH264 || supports4kHevc
    val isThermallyThrottled: Boolean get() = thermalStatus >= 3 // PowerManager.THERMAL_STATUS_SEVERE

    fun supportsHevcFor(resolution: OutputResolution): Boolean = when (resolution) {
        OutputResolution.SOURCE -> supports1080pHevc || supports4kHevc
        OutputResolution.FHD_1080P -> supports1080pHevc || supports4kHevc
        OutputResolution.UHD_4K -> supports4kHevc
    }

    fun fourKBlockReason(platform: PlatformPreset): FourKBlockReason = when {
        platform in setOf(PlatformPreset.INSTAGRAM, PlatformPreset.FACEBOOK) -> FourKBlockReason.PLATFORM_LIMIT
        !supports4k -> FourKBlockReason.DEVICE_UNSUPPORTED
        else -> FourKBlockReason.NONE
    }
}

data class CustomPreset(
    val id: String,
    val name: String,
    val deblockStrength: Float,
    val denoiseStrength: Float,
    val detailStrength: Float,
    val clarityStrength: Float,
    val vibranceStrength: Float,
    val exposureStrength: Float,
    val warmthStrength: Float,
    val contrastStrength: Float,
    val shadowsStrength: Float,
    val filmGrainStrength: Float = 0f,
    val opticalGlowStrength: Float = 0f,
    val vignetteStrength: Float = 0f,
    val glitchStrength: Float = 0f,
    val flutedGlassStrength: Float = 0f,
    val splitToneWarmth: Float = 0f,
)

data class ExportOptions(
    val platform: PlatformPreset = PlatformPreset.INSTAGRAM,
    val postFormat: PostFormat = PostFormat.REEL,
    val quality: QualityMode = QualityMode.MAXIMUM,
    val framing: FramingMode = FramingMode.CONTAIN,
    val resolution: OutputResolution = OutputResolution.FHD_1080P,
    val codec: VideoCodecChoice = VideoCodecChoice.H264,
    val targetFps: TargetFps = TargetFps.SOURCE,
    val preset: EnhancementPreset = EnhancementPreset.NATURAL,
    val activeCustomPresetId: String? = null,
    val deblockStrength: Float = 0.12f,
    val denoiseStrength: Float = 0.18f,
    val detailStrength: Float = 0.68f,
    val clarityStrength: Float = 0.34f,
    val vibranceStrength: Float = 0.16f,
    val exposureStrength: Float = 0f,
    val warmthStrength: Float = 0f,
    val contrastStrength: Float = 0.10f,
    val shadowsStrength: Float = 0f,
    val filmGrainStrength: Float = 0f,
    val opticalGlowStrength: Float = 0f,
    val vignetteStrength: Float = 0f,
    val glitchStrength: Float = 0f,
    val flutedGlassStrength: Float = 0f,
    val splitToneWarmth: Float = 0f,
    val shadowWarmth: Float = 0f,
    val midtoneTint: Float = 0f,
    val highlightWarmth: Float = 0f,
    val gradientScrimStrength: Float = 0f,
    val cinemaMaskMode: CinemaMaskMode = CinemaMaskMode.NONE,
    val textLayers: List<VideoTextLayer> = emptyList(),
    val antiBanding: Boolean = true,
    val audioNormalize: Boolean = true,
    val muteAudio: Boolean = false,
    val audioQuality: AudioQuality = AudioQuality.AAC_192,
    val addedAudioUriString: String? = null,
    val addedAudioName: String? = null,
    val replaceOriginalAudio: Boolean = false,
    val originalAudioVolume: Float = 1.0f,
    val addedAudioVolume: Float = 0.85f,
    val addedAudioStartMs: Long = 0L,
    val atharProjectTitle: String? = null,
    val atharOverlayPath: String? = null,
    val atharOverlayEnabled: Boolean = true,
    val keepHdr: Boolean = false,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
    val playbackSpeed: Float = 1.0f,
    val kenBurnsMode: KenBurnsMode = KenBurnsMode.NONE,
    val atmosphereMask: AtmosphereMask = AtmosphereMask.NONE,
    val atmosphereMaskOpacity: Float = 0.70f,
    val proceduralPattern: ProceduralPattern = ProceduralPattern.NONE,
    val proceduralPatternAlpha: Float = 0.25f,
    val extraClips: List<VideoMetadata> = emptyList(),
) {
    fun withCustomPreset(custom: CustomPreset): ExportOptions = copy(
        preset = EnhancementPreset.CUSTOM,
        activeCustomPresetId = custom.id,
        deblockStrength = custom.deblockStrength.coerceIn(0f, 1f),
        denoiseStrength = custom.denoiseStrength.coerceIn(0f, 1f),
        detailStrength = custom.detailStrength.coerceIn(0f, 1f),
        clarityStrength = custom.clarityStrength.coerceIn(0f, 1f),
        vibranceStrength = custom.vibranceStrength.coerceIn(0f, 1f),
        exposureStrength = custom.exposureStrength.coerceIn(-1f, 1f),
        warmthStrength = custom.warmthStrength.coerceIn(-1f, 1f),
        contrastStrength = custom.contrastStrength.coerceIn(-1f, 1f),
        shadowsStrength = custom.shadowsStrength.coerceIn(-1f, 1f),
        filmGrainStrength = custom.filmGrainStrength.coerceIn(0f, 1f),
        opticalGlowStrength = custom.opticalGlowStrength.coerceIn(0f, 1f),
        vignetteStrength = custom.vignetteStrength.coerceIn(0f, 1f),
        glitchStrength = custom.glitchStrength.coerceIn(0f, 1f),
        flutedGlassStrength = custom.flutedGlassStrength.coerceIn(0f, 1f),
        splitToneWarmth = custom.splitToneWarmth.coerceIn(-1f, 1f),
    )

    fun withPreset(targetPreset: EnhancementPreset): ExportOptions = when (targetPreset) {
        EnhancementPreset.NATURAL -> copy(
            preset = EnhancementPreset.NATURAL,
            activeCustomPresetId = null,
            deblockStrength = 0.12f,
            denoiseStrength = 0.18f,
            detailStrength = 0.68f,
            clarityStrength = 0.34f,
            vibranceStrength = 0.16f,
            exposureStrength = 0f,
            warmthStrength = 0f,
            contrastStrength = 0.10f,
            shadowsStrength = 0f,
            filmGrainStrength = 0f,
            opticalGlowStrength = 0f,
            vignetteStrength = 0f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0f,
        )
        EnhancementPreset.SOCIAL_POP -> copy(
            preset = EnhancementPreset.SOCIAL_POP,
            activeCustomPresetId = null,
            deblockStrength = 0.15f,
            denoiseStrength = 0.20f,
            detailStrength = 0.85f,
            clarityStrength = 0.45f,
            vibranceStrength = 0.26f,
            exposureStrength = 0.02f,
            warmthStrength = 0.03f,
            contrastStrength = 0.20f,
            shadowsStrength = 0.04f,
            filmGrainStrength = 0.06f,
            opticalGlowStrength = 0.14f,
            vignetteStrength = 0.10f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0f,
        )
        EnhancementPreset.CRISP_TEXT -> copy(
            preset = EnhancementPreset.CRISP_TEXT,
            activeCustomPresetId = null,
            deblockStrength = 0.22f,
            denoiseStrength = 0.18f,
            detailStrength = 0.90f,
            clarityStrength = 0.36f,
            vibranceStrength = 0.06f,
            exposureStrength = 0.04f,
            warmthStrength = 0f,
            contrastStrength = 0.14f,
            shadowsStrength = 0.06f,
            filmGrainStrength = 0f,
            opticalGlowStrength = 0f,
            vignetteStrength = 0f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0f,
        )
        EnhancementPreset.LOW_LIGHT -> copy(
            preset = EnhancementPreset.LOW_LIGHT,
            activeCustomPresetId = null,
            deblockStrength = 0.48f,
            denoiseStrength = 0.72f,
            detailStrength = 0.50f,
            clarityStrength = 0.26f,
            vibranceStrength = 0.16f,
            exposureStrength = 0.20f,
            warmthStrength = 0.05f,
            contrastStrength = 0.06f,
            shadowsStrength = 0.34f,
            filmGrainStrength = 0f,
            opticalGlowStrength = 0f,
            vignetteStrength = 0f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0f,
        )
        EnhancementPreset.CINEMA -> copy(
            preset = EnhancementPreset.CINEMA,
            activeCustomPresetId = null,
            deblockStrength = 0.15f,
            denoiseStrength = 0.28f,
            detailStrength = 0.58f,
            clarityStrength = 0.42f,
            vibranceStrength = 0.24f,
            exposureStrength = -0.04f,
            warmthStrength = 0.15f,
            contrastStrength = 0.18f,
            shadowsStrength = -0.06f,
            filmGrainStrength = 0.16f,
            opticalGlowStrength = 0.24f,
            vignetteStrength = 0.28f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0.18f,
        )
        EnhancementPreset.KODAK_GOLD -> copy(
            preset = EnhancementPreset.KODAK_GOLD,
            activeCustomPresetId = null,
            deblockStrength = 0.14f,
            denoiseStrength = 0.24f,
            detailStrength = 0.54f,
            clarityStrength = 0.32f,
            vibranceStrength = 0.28f,
            exposureStrength = 0.04f,
            warmthStrength = 0.26f,
            contrastStrength = 0.14f,
            shadowsStrength = 0.10f,
            filmGrainStrength = 0.22f,
            opticalGlowStrength = 0.18f,
            vignetteStrength = 0.20f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0.32f,
        )
        EnhancementPreset.CINESTILL_800T -> copy(
            preset = EnhancementPreset.CINESTILL_800T,
            activeCustomPresetId = null,
            deblockStrength = 0.18f,
            denoiseStrength = 0.30f,
            detailStrength = 0.62f,
            clarityStrength = 0.38f,
            vibranceStrength = 0.20f,
            exposureStrength = -0.06f,
            warmthStrength = -0.22f,
            contrastStrength = 0.22f,
            shadowsStrength = 0.08f,
            filmGrainStrength = 0.26f,
            opticalGlowStrength = 0.42f,
            vignetteStrength = 0.34f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = -0.28f,
        )
        EnhancementPreset.BW_NOIR -> copy(
            preset = EnhancementPreset.BW_NOIR,
            activeCustomPresetId = null,
            deblockStrength = 0.16f,
            denoiseStrength = 0.22f,
            detailStrength = 0.78f,
            clarityStrength = 0.52f,
            vibranceStrength = 0f,
            exposureStrength = 0f,
            warmthStrength = 0f,
            contrastStrength = 0.42f,
            shadowsStrength = -0.18f,
            filmGrainStrength = 0.30f,
            opticalGlowStrength = 0.12f,
            vignetteStrength = 0.45f,
            glitchStrength = 0f,
            flutedGlassStrength = 0f,
            splitToneWarmth = 0f,
        )
        EnhancementPreset.CUSTOM -> copy(preset = EnhancementPreset.CUSTOM)
    }

    fun normalizedForPlatform(capabilities: DeviceCapabilities): ExportOptions {
        val validFormats = allowedFormats(platform)
        val nextFormat = if (postFormat in validFormats) postFormat else validFormats.first()
        val allow4k = capabilities.fourKBlockReason(platform) == FourKBlockReason.NONE
        val nextRes = if (resolution == OutputResolution.UHD_4K && !allow4k) {
            OutputResolution.FHD_1080P
        } else {
            resolution
        }
        val canUseHevc = capabilities.supportsHevcFor(nextRes)
        val nextCodec = if (nextRes == OutputResolution.UHD_4K && !capabilities.supports4kH264 && capabilities.supports4kHevc) {
            VideoCodecChoice.HEVC
        } else if (codec == VideoCodecChoice.HEVC && !canUseHevc) {
            VideoCodecChoice.H264
        } else {
            codec
        }
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val cleanRot = if (normRot in setOf(0, 90, 180, 270)) normRot else 0
        return copy(
            postFormat = nextFormat,
            resolution = nextRes,
            codec = nextCodec,
            rotationDegrees = cleanRot,
            deblockStrength = deblockStrength.coerceIn(0f, 1f),
            denoiseStrength = denoiseStrength.coerceIn(0f, 1f),
            detailStrength = detailStrength.coerceIn(0f, 1f),
            clarityStrength = clarityStrength.coerceIn(0f, 1f),
            vibranceStrength = vibranceStrength.coerceIn(0f, 1f),
            exposureStrength = exposureStrength.coerceIn(-1f, 1f),
            warmthStrength = warmthStrength.coerceIn(-1f, 1f),
            contrastStrength = contrastStrength.coerceIn(-1f, 1f),
            shadowsStrength = shadowsStrength.coerceIn(-1f, 1f),
            filmGrainStrength = filmGrainStrength.coerceIn(0f, 1f),
            opticalGlowStrength = opticalGlowStrength.coerceIn(0f, 1f),
            vignetteStrength = vignetteStrength.coerceIn(0f, 1f),
            glitchStrength = glitchStrength.coerceIn(0f, 1f),
            flutedGlassStrength = flutedGlassStrength.coerceIn(0f, 1f),
            splitToneWarmth = splitToneWarmth.coerceIn(-1f, 1f),
            gradientScrimStrength = gradientScrimStrength.coerceIn(0f, 1f),
            cropOffsetX = cropOffsetX.coerceIn(-1f, 1f),
            cropOffsetY = cropOffsetY.coerceIn(-1f, 1f),
            addedAudioStartMs = addedAudioStartMs.coerceAtLeast(0L),
            playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.0f),
        )
    }

    companion object {
        fun allowedFormats(platform: PlatformPreset): List<PostFormat> = when (platform) {
            PlatformPreset.INSTAGRAM, PlatformPreset.FACEBOOK -> listOf(
                PostFormat.REEL,
                PostFormat.FEED,
                PostFormat.STORY,
                PostFormat.LANDSCAPE,
                PostFormat.ORIGINAL,
            )
            PlatformPreset.TIKTOK -> listOf(
                PostFormat.REEL,
                PostFormat.STORY,
                PostFormat.LANDSCAPE,
                PostFormat.ORIGINAL,
            )
            PlatformPreset.YOUTUBE -> listOf(
                PostFormat.REEL,
                PostFormat.LANDSCAPE,
                PostFormat.ORIGINAL,
            )
        }
    }
}

data class NormalizedCropRect(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float,
)

data class ExportPlan(
    val targetWidth: Int,
    val targetHeight: Int,
    val bitrateBps: Int,
    val useHevc: Boolean,
    val toneMapHdrToSdr: Boolean,
    val muteAudio: Boolean,
    val audioNormalize: Boolean,
    val audioBitrateBps: Int = 192_000,
    val addedAudioUriString: String? = null,
    val replaceOriginalAudio: Boolean = false,
    val originalAudioVolume: Float = 1.0f,
    val addedAudioVolume: Float = 0.85f,
    val addedAudioStartMs: Long = 0L,
    val atharOverlayPath: String? = null,
    val targetFps: Int?,
    val rotationDegrees: Int,
    val flipHorizontal: Boolean = false,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val effectiveDurationMs: Long,
    val cropRect: NormalizedCropRect?,
    val playbackSpeed: Float = 1.0f,
    val textLayers: List<VideoTextLayer> = emptyList(),
    val kenBurnsMode: KenBurnsMode = KenBurnsMode.NONE,
    val atmosphereMask: AtmosphereMask = AtmosphereMask.NONE,
    val atmosphereMaskOpacity: Float = 0.70f,
    val proceduralPattern: ProceduralPattern = ProceduralPattern.NONE,
    val proceduralPatternAlpha: Float = 0.25f,
    val extraClips: List<VideoMetadata> = emptyList(),
) {
    val estimatedBytes: Long
        get() = ((bitrateBps.toLong() + if (muteAudio) 0L else audioBitrateBps.toLong()) * effectiveDurationMs) / 8_000L
}

sealed interface ExportState {
    data object Idle : ExportState
    data object Preparing : ExportState
    data class Running(
        val jobId: String,
        val progress: Float,
        val processedMs: Long,
        val totalMs: Long,
        val outputName: String,
        val startedAtMs: Long = 0L,
        val batchIndex: Int = 0,
        val batchTotal: Int = 0,
    ) : ExportState {
        fun estimatedRemainingSeconds(nowMs: Long): Long? {
            if (startedAtMs <= 0L || progress < 0.05f || progress >= 0.99f) return null
            val elapsedMs = (nowMs - startedAtMs).coerceAtLeast(500L)
            val remainingMs = ((elapsedMs / progress.toDouble()) * (1.0 - progress.toDouble())).toLong()
            return (remainingMs / 1000L).coerceAtLeast(1L)
        }
    }

    data class Completed(
        val jobId: String,
        val outputUriString: String,
        val outputName: String,
        val metadata: VideoMetadata,
    ) : ExportState

    data object Cancelled : ExportState
    data class Failed(val error: AppError) : ExportState
}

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

        if (source == null || source.sizeBytes <= 0L || source.durationMs <= 0L) {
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
