package com.xrtm8.atharmotion.model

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
    val isThermallyThrottled: Boolean get() = thermalStatus >= 3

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

data class NormalizedCropRect(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float,
)
