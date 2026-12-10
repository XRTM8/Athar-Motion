package com.xrtm8.atharmotion.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.xrtm8.atharmotion.engine.ExportForegroundService
import com.xrtm8.atharmotion.engine.ExportRepository
import com.xrtm8.atharmotion.engine.MediaInspector
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.PostFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Manages batch queue ingestion, per-item format/edit overrides, and foreground batch dispatch.
 */
internal class BatchQueueController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<StudioUiState>,
) {
    fun enqueueBatchVideos(uris: List<Uri>) {
        if (uris.isEmpty() || uiState.value.isLocked || uiState.value.isBatchRunning) return
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                ExportRepository.initFromPrefs(app)
                uris.mapNotNull { uri ->
                    runCatching {
                        runCatching {
                            app.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        }
                        val meta = MediaInspector.inspectUri(app, uri).getOrThrow()
                        BatchQueueItem(
                            id = UUID.randomUUID().toString(),
                            metadata = meta,
                        )
                    }.getOrNull()
                }
            }
            if (added.isNotEmpty()) {
                ExportRepository.updateBatchQueue(app) { current ->
                    val existingUris = current.map { it.metadata.uriString }.toSet()
                    current + added.filterNot { it.metadata.uriString in existingUris }
                }
                uiState.update { it.copy(activeSheet = StudioSheet.BATCH) }
            }
        }
    }

    fun addCurrentVideoToBatch() {
        val state = uiState.value
        if (state.isLocked || state.isBatchRunning) return
        val source = state.source ?: return
        val opts = state.options
        val item = BatchQueueItem(
            id = UUID.randomUUID().toString(),
            metadata = source,
            postFormatOverride = opts.postFormat,
            trimStartMsOverride = opts.trimStartMs,
            trimEndMsOverride = opts.trimEndMs,
            cropOffsetXOverride = opts.cropOffsetX,
            cropOffsetYOverride = opts.cropOffsetY,
            rotationDegreesOverride = opts.rotationDegrees,
            presetOverride = opts.preset.takeIf { it != EnhancementPreset.CUSTOM },
        )
        ExportRepository.updateBatchQueue(app) { current ->
            current + item
        }
    }

    fun removeBatchItem(id: String) {
        if (uiState.value.isBatchRunning) return
        ExportRepository.updateBatchQueue(app) { list -> list.filterNot { it.id == id } }
    }

    fun clearCompletedBatchItems() {
        ExportRepository.updateBatchQueue(app) { list ->
            list.filter { it.status == BatchItemStatus.QUEUED || it.status == BatchItemStatus.RUNNING }
        }
    }

    fun retryFailedBatchItems() {
        if (uiState.value.isBatchRunning) return
        ExportRepository.retryFailedBatchItems(app)
    }

    fun cycleBatchItemFormat(id: String) {
        if (uiState.value.isBatchRunning) return
        val allowed = ExportOptions.allowedFormats(uiState.value.options.platform)
        ExportRepository.updateBatchQueue(app) { list ->
            list.map { item ->
                if (item.id == id && item.status == BatchItemStatus.QUEUED) {
                    val curIdx = item.postFormatOverride?.let { allowed.indexOf(it) } ?: -1
                    val nextFmt = if (curIdx + 1 < allowed.size) allowed[curIdx + 1] else null
                    item.copy(postFormatOverride = nextFmt)
                } else {
                    item
                }
            }
        }
    }

    @androidx.media3.common.util.UnstableApi
    fun startBatchExport() {
        val state = uiState.value
        if (state.isLocked) return
        if (!ExportRepository.hasQueuedBatchItems()) return
        uiState.update { it.copy(activeSheet = StudioSheet.NONE, error = null) }
        ExportForegroundService.startBatch(app, state.options)
    }

    @androidx.media3.common.util.UnstableApi
    fun exportSocialBundle() {
        val state = uiState.value
        if (state.isLocked) return
        val source = state.source ?: return
        val allowed = ExportOptions.allowedFormats(state.options.platform)
        val formats = listOf(PostFormat.REEL, PostFormat.FEED).filter { it in allowed }
            .ifEmpty { listOf(state.options.postFormat) }
        val bundleItems = formats.map { fmt ->
            BatchQueueItem(
                id = UUID.randomUUID().toString(),
                metadata = source,
                postFormatOverride = fmt,
                trimStartMsOverride = state.options.trimStartMs,
                trimEndMsOverride = state.options.trimEndMs,
                cropOffsetXOverride = state.options.cropOffsetX,
                cropOffsetYOverride = state.options.cropOffsetY,
                rotationDegreesOverride = state.options.rotationDegrees,
                presetOverride = state.options.preset,
            )
        }
        ExportRepository.updateBatchQueue(app) { current ->
            current + bundleItems
        }
        uiState.update { it.copy(activeSheet = StudioSheet.NONE, showResultPreview = false, error = null) }
        ExportForegroundService.startBatch(app, state.options)
    }
}
