package com.xrtm8.atharmotion.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.core.net.toUri
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.model.AppError
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.ExportState
import com.xrtm8.atharmotion.model.LocalizedExportException
import com.xrtm8.atharmotion.model.VideoMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class ActiveExportRequest(
    val jobId: String,
    val source: VideoMetadata,
    val options: ExportOptions,
    val plan: ExportPlan,
    val batchItemId: String? = null,
    val batchIndex: Int = 0,
    val batchTotal: Int = 0,
)

object ExportRepository {
    const val EXPORT_CHANNEL_ID = "upscale_export_channel"

    private val _state = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = _state.asStateFlow()

    private val _batchQueue = MutableStateFlow<List<BatchQueueItem>>(emptyList())
    val batchQueue: StateFlow<List<BatchQueueItem>> = _batchQueue.asStateFlow()

    private val _isBatchRunning = MutableStateFlow(false)
    val isBatchRunning: StateFlow<Boolean> = _isBatchRunning.asStateFlow()

    private val pendingSingleJobs = ConcurrentHashMap<String, ActiveExportRequest>()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefsLock = Any()

    @Volatile
    private var prefsInitialized = false

    @Volatile
    private var activeBatchOptions: ExportOptions? = null

    @Volatile
    private var activeCancelCallback: (() -> Unit)? = null

    fun initFromPrefs(context: Context) {
        if (prefsInitialized) return
        synchronized(prefsLock) {
            if (!prefsInitialized) {
                if (_batchQueue.value.isEmpty()) {
                    _batchQueue.value = PreferencesStore(context).loadBatchQueue()
                }
                prefsInitialized = true
            }
        }
    }

    fun setState(next: ExportState) {
        _state.value = next
    }

    fun setBatchRunning(running: Boolean) {
        _isBatchRunning.value = running
    }

    fun enqueueSingleJob(request: ActiveExportRequest) {
        pendingSingleJobs[request.jobId] = request
    }

    fun takeSingleJob(jobId: String): ActiveExportRequest? = pendingSingleJobs.remove(jobId)

    fun clearPendingSingleJobs() {
        pendingSingleJobs.clear()
    }

    fun setActiveBatchOptions(options: ExportOptions?) {
        activeBatchOptions = options
    }

    fun getActiveBatchOptions(): ExportOptions? = activeBatchOptions

    fun updateBatchQueue(context: Context, transform: (List<BatchQueueItem>) -> List<BatchQueueItem>) {
        var snapshot: List<BatchQueueItem> = emptyList()
        _batchQueue.update { current ->
            transform(current).also { snapshot = it }
        }
        val appContext = context.applicationContext
        ioScope.launch {
            PreferencesStore(appContext).saveBatchQueue(snapshot)
        }
    }

    fun registerCancel(callback: (() -> Unit)?) {
        activeCancelCallback = callback
    }

    fun cancelActiveExport() {
        activeCancelCallback?.invoke()
    }

    fun resetIfTerminal() {
        val current = _state.value
        if (current is ExportState.Completed || current is ExportState.Cancelled || current is ExportState.Failed) {
            _state.value = ExportState.Idle
        }
    }

    fun cleanupStaleCache(context: Context) {
        val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
        val dir = File(context.cacheDir, "upscale-exports")
        if (!dir.exists()) return
        dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    fun isVerifiedDimensions(actualWidth: Int, actualHeight: Int, expectedWidth: Int, expectedHeight: Int): Boolean {
        // Hardware encoders sometimes align odd/non-mod16 heights (e.g., 1350 -> 1344 or 1360).
        return abs(actualWidth - expectedWidth) <= 16 && abs(actualHeight - expectedHeight) <= 16
    }

    fun publishVerifiedExport(
        context: Context,
        tempFile: File,
        outputName: String,
        plan: ExportPlan,
        hadAudio: Boolean,
        isCancelled: () -> Boolean,
    ): Result<Pair<Uri, VideoMetadata>> = runCatching {
        val info = MediaInspector.inspectFile(tempFile.absolutePath, outputName, tempFile.length())
            .getOrThrow()

        if (!isVerifiedDimensions(info.displayWidth, info.displayHeight, plan.targetWidth, plan.targetHeight)) {
            throw LocalizedExportException(
                AppError.ExportDimensionMismatch(info.displayWidth, info.displayHeight, plan.targetWidth, plan.targetHeight),
                "Encoder returned ${info.displayWidth}x${info.displayHeight} instead of ${plan.targetWidth}x${plan.targetHeight}.",
            )
        }
        val toleranceMs = maxOf(
            2_500L,
            (plan.effectiveDurationMs * 0.08).toLong(),
            (6_000.0 / info.frameRate.coerceAtLeast(1.0)).toLong(),
        )
        if (abs(info.durationMs - plan.effectiveDurationMs) > toleranceMs) {
            throw LocalizedExportException(
                AppError.ExportDurationMismatch,
                "Exported duration (${info.durationMs}ms) does not match expected (${plan.effectiveDurationMs}ms).",
            )
        }
        if (!plan.muteAudio && hadAudio && !info.hasAudio) {
            throw LocalizedExportException(
                AppError.ExportMissingAudio,
                "Exported video is missing its audio track.",
            )
        }
        check(!isCancelled()) { "Cancelled" }

        val resolver = context.contentResolver
        val metadata = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, outputName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AtharMotion")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, metadata)) {
            "Could not create entry in MediaStore."
        }
        var published = false
        try {
            val out = requireNotNull(resolver.openOutputStream(uri, "w")) {
                "Could not open MediaStore output stream."
            }
            out.use { sink ->
                tempFile.inputStream().use { input ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        check(!isCancelled()) { "Cancelled" }
                        val read = input.read(buffer)
                        if (read < 0) break
                        sink.write(buffer, 0, read)
                    }
                }
            }
            check(!isCancelled()) { "Cancelled" }
            val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) == 1) {
                "Could not finalize MediaStore video."
            }
            published = true
        } finally {
            if (!published) {
                runCatching { resolver.delete(uri, null, null) }
            }
        }
        uri to info
    }

    fun saveSnapshotBitmap(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
    ): Result<Uri> = runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AtharMotion")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) {
            "Could not create snapshot entry."
        }
        var saved = false
        try {
            requireNotNull(resolver.openOutputStream(uri, "w")).use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    "Failed to encode snapshot PNG."
                }
            }
            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) == 1) {
                "Could not finalize snapshot."
            }
            saved = true
        } finally {
            if (!saved) {
                runCatching { resolver.delete(uri, null, null) }
            }
        }
        uri
    }

    fun retryFailedBatchItems(context: Context) {
        updateBatchQueue(context) { list ->
            list.map { item ->
                if (item.status == BatchItemStatus.FAILED || item.status == BatchItemStatus.CANCELLED) {
                    item.copy(status = BatchItemStatus.QUEUED, error = null, errorMessage = null)
                } else {
                    item
                }
            }
        }
    }

    fun hasQueuedBatchItems(): Boolean = _batchQueue.value.any { it.status == BatchItemStatus.QUEUED }

    fun markPendingBatchCancelled(context: Context) {
        updateBatchQueue(context) { list ->
            list.map { item ->
                if (item.status == BatchItemStatus.RUNNING) {
                    item.copy(status = BatchItemStatus.CANCELLED)
                } else {
                    item
                }
            }
        }
    }
}
