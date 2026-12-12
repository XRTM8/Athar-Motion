package com.xrtm8.atharmotion.model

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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
            shadowWarmth = 0f,
            midtoneTint = 0f,
            highlightWarmth = 0f,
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
