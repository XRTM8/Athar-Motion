package com.xrtm8.upscale.ui

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xrtm8.upscale.BuildConfig
import com.xrtm8.upscale.UpscaleApp
import com.xrtm8.upscale.data.PreferencesStore
import com.xrtm8.upscale.data.SavedProjectSession
import com.xrtm8.upscale.engine.AppUpdater
import com.xrtm8.upscale.engine.AtharProjectBridge
import com.xrtm8.upscale.engine.ExportForegroundService
import com.xrtm8.upscale.engine.ExportRepository
import com.xrtm8.upscale.engine.LiveShaderParams
import com.xrtm8.upscale.engine.MediaInspector
import com.xrtm8.upscale.engine.RecentExportItem
import com.xrtm8.upscale.engine.UpdateStatus
import com.xrtm8.upscale.model.AppError
import com.xrtm8.upscale.model.AppLanguage
import com.xrtm8.upscale.model.BatchItemStatus
import com.xrtm8.upscale.model.BatchQueueItem
import com.xrtm8.upscale.model.CustomPreset
import com.xrtm8.upscale.model.DeviceCapabilities
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportPlan
import com.xrtm8.upscale.model.ExportPlanCalculator
import com.xrtm8.upscale.model.ExportState
import com.xrtm8.upscale.model.LocalizedExportException
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

enum class AppScreen {
    HOME,
    STUDIO,
}

enum class StudioSheet {
    NONE,
    EXPORTS,
    BATCH,
    SETTINGS,
}

enum class SnapshotStatus {
    SAVED,
    FAILED,
}

data class StudioUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val language: AppLanguage = AppLanguage.AR,
    val isAmoledWhite: Boolean = false,
    val options: ExportOptions = ExportOptions(),
    val capabilities: DeviceCapabilities = DeviceCapabilities(),
    val source: VideoMetadata? = null,
    val exportState: ExportState = ExportState.Idle,
    val activeDockTab: Int = 0,
    val isDrawerOpen: Boolean = false,
    val activeSheet: StudioSheet = StudioSheet.NONE,
    val splitCompareEnabled: Boolean = false,
    val splitPosition: Float = 0.5f,
    val isHoldComparingOriginal: Boolean = false,
    val simulateCompression: Boolean = false,
    val suggestedPreset: EnhancementPreset? = null,
    val showSafeZones: Boolean = false,
    val previewZoom: Float = 1f,
    val showResultPreview: Boolean = false,
    val seekRequest: Pair<Long, Long>? = null,
    val isImporting: Boolean = false,
    val error: AppError? = null,
    val snapshotStatus: SnapshotStatus? = null,
    val recentExports: List<RecentExportItem> = emptyList(),
    val customPresets: List<CustomPreset> = emptyList(),
    val batchQueue: List<BatchQueueItem> = emptyList(),
    val isBatchRunning: Boolean = false,
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val updateBannerVisible: Boolean = false,
) {
    val recentExport: RecentExportItem?
        get() = recentExports.firstOrNull()

    val isExportRunning: Boolean
        get() = isBatchRunning || exportState is ExportState.Preparing || exportState is ExportState.Running

    val isLocked: Boolean
        get() = isImporting || isExportRunning

    val completedOutput: ExportState.Completed?
        get() = exportState as? ExportState.Completed

    val activePreviewUri: String?
        get() = if (showResultPreview && completedOutput != null) {
            completedOutput?.outputUriString
        } else {
            source?.uriString
        }

    val activePreviewMetadata: VideoMetadata?
        get() = if (showResultPreview && completedOutput != null) {
            completedOutput?.metadata
        } else {
            source
        }

    fun targetDimensions(): Pair<Int, Int> {
        val w = source?.let { if (options.rotationDegrees % 180 != 0) it.displayHeight else it.displayWidth } ?: 0
        val h = source?.let { if (options.rotationDegrees % 180 != 0) it.displayWidth else it.displayHeight } ?: 0
        return ExportPlanCalculator.targetDimensions(
            format = options.postFormat,
            resolution = options.resolution,
            sourceWidth = w,
            sourceHeight = h,
        )
    }

    fun currentPlan(): ExportPlan? {
        val meta = source ?: return null
        return ExportPlanCalculator.buildPlan(meta, options, capabilities).getOrNull()
    }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PreferencesStore(application)
    val liveShaderParams = AtomicReference(LiveShaderParams())
    private val updateDownloadCancelled = AtomicBoolean(false)

    private val _uiState = MutableStateFlow(
        StudioUiState(
            language = prefs.loadLanguage(),
            isAmoledWhite = prefs.loadAmoledWhite(),
            options = prefs.loadOptions(),
            customPresets = prefs.loadCustomPresets(),
        ),
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedSession = prefs.loadProjectSession()
            val (caps, recents, restoredMeta) = withContext(Dispatchers.IO) {
                ExportRepository.initFromPrefs(application)
                ExportRepository.cleanupStaleCache(application)
                AppUpdater.cleanupUpdateCache(application)
                val caps = MediaInspector.inspectDeviceCapabilities(application)
                val recents = MediaInspector.queryRecentExports(application)
                val restored = if (savedSession != null) {
                    MediaInspector.inspectUri(application, savedSession.uriString.toUri()).getOrNull()
                } else {
                    null
                }
                Triple(caps, recents, restored)
            }
            _uiState.update { state ->
                val baseOpts = if (state.source == null && restoredMeta != null && savedSession != null) {
                    state.options.copy(
                        trimStartMs = savedSession.trimStartMs.coerceIn(0L, (restoredMeta.durationMs - 500L).coerceAtLeast(0L)),
                        trimEndMs = (savedSession.trimEndMs ?: restoredMeta.durationMs).coerceIn(500L.coerceAtMost(restoredMeta.durationMs), restoredMeta.durationMs),
                        cropOffsetX = savedSession.cropOffsetX,
                        cropOffsetY = savedSession.cropOffsetY,
                        rotationDegrees = savedSession.rotationDegrees,
                    )
                } else {
                    state.options
                }
                val normalized = baseOpts.normalizedForPlatform(caps)
                syncShaderParams(
                    options = normalized,
                    splitEnabled = state.splitCompareEnabled,
                    splitPos = state.splitPosition,
                    showingExportedResult = state.showResultPreview,
                    holdOriginal = state.isHoldComparingOriginal,
                )
                state.copy(
                    capabilities = caps,
                    options = normalized,
                    recentExports = recents,
                    source = state.source ?: restoredMeta,
                )
            }

            if (BuildConfig.ENABLE_SELF_UPDATE) {
                delay(1_500L)
                val elapsed = System.currentTimeMillis() - prefs.lastUpdateCheckMs()
                if (elapsed >= 6L * 3600L * 1000L) {
                    checkForUpdates(manual = false)
                }
            }
        }

        viewModelScope.launch {
            ExportRepository.state.collect { nextExportState ->
                val recents = if (nextExportState is ExportState.Completed) {
                    withContext(Dispatchers.IO) { MediaInspector.queryRecentExports(application) }
                } else {
                    _uiState.value.recentExports
                }
                _uiState.update { state ->
                    val autoShowResult = nextExportState is ExportState.Completed &&
                        state.exportState !is ExportState.Completed &&
                        !state.isBatchRunning
                    val showResult = if (autoShowResult) true else if (nextExportState is ExportState.Idle) false else state.showResultPreview
                    val next = state.copy(
                        exportState = nextExportState,
                        showResultPreview = showResult,
                        recentExports = recents,
                    )
                    syncShaderParams(
                        options = next.options,
                        splitEnabled = next.splitCompareEnabled,
                        splitPos = next.splitPosition,
                        showingExportedResult = next.showResultPreview,
                        holdOriginal = next.isHoldComparingOriginal,
                        simulateCompression = next.simulateCompression,
                    )
                    next
                }
            }
        }

        viewModelScope.launch {
            ExportRepository.batchQueue.collect { queue ->
                _uiState.update { it.copy(batchQueue = queue) }
            }
        }

        viewModelScope.launch {
            ExportRepository.isBatchRunning.collect { running ->
                _uiState.update { it.copy(isBatchRunning = running) }
            }
        }
    }

    fun refreshRecentExports() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val recents = withContext(Dispatchers.IO) {
                MediaInspector.queryRecentExports(app)
            }
            _uiState.update { it.copy(recentExports = recents) }
        }
    }

    fun deleteRecentExport(item: RecentExportItem) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                MediaInspector.deleteRecentExport(app, item.uriString)
            }
            if (deleted) {
                val recents = withContext(Dispatchers.IO) {
                    MediaInspector.queryRecentExports(app)
                }
                _uiState.update { it.copy(recentExports = recents) }
            }
        }
    }

    fun toggleLanguage() {
        val app = getApplication<Application>()
        _uiState.update { state ->
            val nextLang = if (state.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
            prefs.saveLanguage(nextLang)
            UpscaleApp.syncNotificationChannel(app, nextLang)
            state.copy(language = nextLang)
        }
    }

    fun toggleTheme() {
        _uiState.update { state ->
            val nextWhite = !state.isAmoledWhite
            prefs.saveAmoledWhite(nextWhite)
            state.copy(isAmoledWhite = nextWhite)
        }
    }

    fun navigateToHome() {
        _uiState.update { it.copy(currentScreen = AppScreen.HOME, isDrawerOpen = false, activeSheet = StudioSheet.NONE) }
    }

    fun navigateToStudio() {
        _uiState.update { it.copy(currentScreen = AppScreen.STUDIO, activeSheet = StudioSheet.NONE) }
    }

    fun selectDockTab(tab: Int) {
        _uiState.update { state ->
            if (state.isDrawerOpen && state.activeDockTab == tab) {
                state.copy(isDrawerOpen = false)
            } else {
                state.copy(activeDockTab = tab, isDrawerOpen = true, activeSheet = StudioSheet.NONE)
            }
        }
    }

    fun closeDrawer() {
        _uiState.update { it.copy(isDrawerOpen = false) }
    }

    fun openSheet(sheet: StudioSheet) {
        _uiState.update { it.copy(activeSheet = if (it.activeSheet == sheet) StudioSheet.NONE else sheet) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = StudioSheet.NONE) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (!BuildConfig.ENABLE_SELF_UPDATE) return
        val current = _uiState.value.updateStatus
        if (current is UpdateStatus.Checking || current is UpdateStatus.Downloading) return
        if (manual) {
            _uiState.update { it.copy(updateStatus = UpdateStatus.Checking, updateBannerVisible = true) }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AppUpdater.checkLatestRelease()
            }
            prefs.saveLastUpdateCheckMs(System.currentTimeMillis())
            result.onSuccess { info ->
                if (info == null) {
                    _uiState.update {
                        it.copy(
                            updateStatus = if (manual) UpdateStatus.UpToDate else UpdateStatus.Idle,
                            updateBannerVisible = manual,
                        )
                    }
                } else {
                    val dismissed = prefs.dismissedUpdateVersionCode() == info.versionCode
                    _uiState.update {
                        it.copy(
                            updateStatus = UpdateStatus.Available(info),
                            updateBannerVisible = manual || !dismissed,
                        )
                    }
                }
            }.onFailure { error ->
                if (manual) {
                    _uiState.update {
                        it.copy(
                            updateStatus = UpdateStatus.Error(error.message ?: "Update check failed."),
                            updateBannerVisible = true,
                        )
                    }
                }
            }
        }
    }

    fun startUpdateDownload() {
        val available = _uiState.value.updateStatus as? UpdateStatus.Available ?: return
        val app = getApplication<Application>()
        updateDownloadCancelled.set(false)
        _uiState.update {
            it.copy(
                updateStatus = UpdateStatus.Downloading(available.info, 0f),
                updateBannerVisible = true,
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AppUpdater.downloadAndVerify(
                    context = app,
                    info = available.info,
                    isCancelled = { updateDownloadCancelled.get() },
                ) { progress ->
                    _uiState.update { state ->
                        if (state.updateStatus is UpdateStatus.Downloading) {
                            state.copy(updateStatus = UpdateStatus.Downloading(available.info, progress))
                        } else {
                            state
                        }
                    }
                }
            }
            result.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        updateStatus = UpdateStatus.ReadyToInstall(available.info, apkFile),
                        updateBannerVisible = true,
                    )
                }
            }.onFailure { error ->
                if (updateDownloadCancelled.get()) {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.Available(available.info), updateBannerVisible = false) }
                } else {
                    _uiState.update {
                        it.copy(
                            updateStatus = UpdateStatus.Error(error.message ?: "Update verification failed."),
                            updateBannerVisible = true,
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        val current = _uiState.value.updateStatus
        if (current is UpdateStatus.Downloading) {
            updateDownloadCancelled.set(true)
        } else if (current is UpdateStatus.Available) {
            prefs.saveDismissedUpdateVersionCode(current.info.versionCode)
        }
        _uiState.update { it.copy(updateBannerVisible = false) }
    }

    fun toggleSplitCompare() {
        _uiState.update { state ->
            val nextEnabled = !state.splitCompareEnabled
            syncShaderParams(state.options, nextEnabled, state.splitPosition, state.showResultPreview, state.isHoldComparingOriginal, state.simulateCompression)
            state.copy(splitCompareEnabled = nextEnabled)
        }
    }

    fun updateSplitPosition(fraction: Float) {
        val clamped = fraction.coerceIn(0.05f, 0.95f)
        _uiState.update { state ->
            syncShaderParams(state.options, state.splitCompareEnabled, clamped, state.showResultPreview, state.isHoldComparingOriginal, state.simulateCompression)
            state.copy(splitPosition = clamped)
        }
    }

    fun setHoldCompareOriginal(active: Boolean) {
        _uiState.update { state ->
            if (state.isHoldComparingOriginal == active) return@update state
            syncShaderParams(state.options, state.splitCompareEnabled, state.splitPosition, state.showResultPreview, active, state.simulateCompression)
            state.copy(isHoldComparingOriginal = active)
        }
    }

    fun toggleSimulateCompression() {
        _uiState.update { state ->
            val nextSim = !state.simulateCompression
            syncShaderParams(state.options, state.splitCompareEnabled, state.splitPosition, state.showResultPreview, state.isHoldComparingOriginal, nextSim)
            state.copy(simulateCompression = nextSim)
        }
    }

    fun applySuggestedPreset() {
        val suggestion = _uiState.value.suggestedPreset ?: return
        applyPreset(suggestion)
        _uiState.update { it.copy(suggestedPreset = null) }
    }

    fun dismissSuggestedPreset() {
        _uiState.update { it.copy(suggestedPreset = null) }
    }

    fun toggleSafeZones() {
        _uiState.update { it.copy(showSafeZones = !it.showSafeZones) }
    }

    fun toggleZoom() {
        _uiState.update { state ->
            val next = if (state.previewZoom > 1.05f) 1f else 2f
            state.copy(previewZoom = next)
        }
    }

    fun updateZoom(scale: Float) {
        _uiState.update { it.copy(previewZoom = scale.coerceIn(1f, 3f)) }
    }

    fun rotateFrame90() {
        updateOptions { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360, cropOffsetX = 0f, cropOffsetY = 0f) }
    }

    fun applyPreset(preset: EnhancementPreset) {
        updateOptions { it.withPreset(preset) }
    }

    fun applyCustomPreset(custom: CustomPreset) {
        updateOptions { it.withCustomPreset(custom) }
    }

    fun saveCustomPreset(rawName: String) {
        val name = rawName.trim().take(24)
        if (name.isBlank()) return
        val opts = _uiState.value.options
        val presetId = UUID.randomUUID().toString()
        val preset = CustomPreset(
            id = presetId,
            name = name,
            deblockStrength = opts.deblockStrength,
            denoiseStrength = opts.denoiseStrength,
            detailStrength = opts.detailStrength,
            clarityStrength = opts.clarityStrength,
            vibranceStrength = opts.vibranceStrength,
            exposureStrength = opts.exposureStrength,
            warmthStrength = opts.warmthStrength,
            contrastStrength = opts.contrastStrength,
            shadowsStrength = opts.shadowsStrength,
            filmGrainStrength = opts.filmGrainStrength,
            opticalGlowStrength = opts.opticalGlowStrength,
        )
        _uiState.update { state ->
            val next = (listOf(preset) + state.customPresets).take(12)
            prefs.saveCustomPresets(next)
            val nextOpts = state.options.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = presetId)
            prefs.saveOptions(nextOpts)
            state.copy(customPresets = next, options = nextOpts)
        }
    }

    fun deleteCustomPreset(id: String) {
        _uiState.update { state ->
            val next = state.customPresets.filterNot { it.id == id }
            prefs.saveCustomPresets(next)
            val nextOpts = if (state.options.activeCustomPresetId == id) {
                state.options.copy(activeCustomPresetId = null)
            } else {
                state.options
            }
            state.copy(customPresets = next, options = nextOpts)
        }
    }

    fun resetEnhancementDefaults() {
        updateOptions { it.withPreset(EnhancementPreset.NATURAL) }
    }

    fun setShowResultPreview(showResult: Boolean) {
        _uiState.update { state ->
            syncShaderParams(state.options, state.splitCompareEnabled, state.splitPosition, showResult, state.isHoldComparingOriginal, state.simulateCompression)
            state.copy(showResultPreview = showResult)
        }
    }

    fun requestPreviewSeek(positionMs: Long) {
        _uiState.update { it.copy(seekRequest = positionMs.coerceAtLeast(0L) to System.nanoTime()) }
    }

    fun enqueueBatchVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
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
            }
        }
    }

    fun removeBatchItem(id: String) {
        if (_uiState.value.isBatchRunning) return
        val app = getApplication<Application>()
        ExportRepository.updateBatchQueue(app) { list -> list.filterNot { it.id == id } }
    }

    fun clearCompletedBatchItems() {
        val app = getApplication<Application>()
        ExportRepository.updateBatchQueue(app) { list ->
            list.filter { it.status == BatchItemStatus.QUEUED || it.status == BatchItemStatus.RUNNING }
        }
    }

    fun retryFailedBatchItems() {
        if (_uiState.value.isBatchRunning) return
        ExportRepository.retryFailedBatchItems(getApplication())
    }

    @androidx.media3.common.util.UnstableApi
    fun startBatchExport() {
        val state = _uiState.value
        if (state.isLocked) return
        if (!ExportRepository.hasQueuedBatchItems()) return
        val app = getApplication<Application>()
        _uiState.update { it.copy(activeSheet = StudioSheet.NONE, error = null) }
        ExportForegroundService.startBatch(app, state.options)
    }

    @androidx.media3.common.util.UnstableApi
    fun exportSocialBundle() {
        val state = _uiState.value
        if (state.isLocked) return
        val source = state.source ?: return
        val app = getApplication<Application>()
        val formats = listOf(PostFormat.REEL, PostFormat.FEED)
        val bundleItems = formats.map { fmt ->
            BatchQueueItem(
                id = UUID.randomUUID().toString(),
                metadata = source,
                postFormatOverride = fmt,
            )
        }
        ExportRepository.updateBatchQueue(app) { current ->
            val kept = current.filter { it.status == BatchItemStatus.QUEUED }
            kept + bundleItems
        }
        _uiState.update { it.copy(activeSheet = StudioSheet.NONE, showResultPreview = false, error = null) }
        ExportForegroundService.startBatch(app, state.options)
    }

    fun updateOptions(transform: (ExportOptions) -> ExportOptions) {
        _uiState.update { state ->
            if (state.isLocked) return@update state
            val updated = transform(state.options).normalizedForPlatform(state.capabilities)
            prefs.saveOptions(updated)
            state.source?.let { src ->
                prefs.saveProjectSession(
                    SavedProjectSession(
                        uriString = src.uriString,
                        trimStartMs = updated.trimStartMs,
                        trimEndMs = updated.trimEndMs,
                        cropOffsetX = updated.cropOffsetX,
                        cropOffsetY = updated.cropOffsetY,
                        rotationDegrees = updated.rotationDegrees,
                    ),
                )
            }
            syncShaderParams(updated, state.splitCompareEnabled, state.splitPosition, state.showResultPreview, state.isHoldComparingOriginal, state.simulateCompression)
            state.copy(options = updated)
        }
    }

    fun saveSnapshot(bitmap: Bitmap) {
        val app = getApplication<Application>()
        val sourceName = _uiState.value.activePreviewMetadata?.name
            ?.substringBeforeLast('.')
            ?.replace(Regex("[^A-Za-z0-9\\u0600-\\u06FF_-]+"), "_")
            ?.take(24)
            ?.ifBlank { "Frame" } ?: "Frame"
        val fileName = "UPSCALE_${sourceName}_${System.currentTimeMillis() % 100_000}.png"

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    ExportRepository.saveSnapshotBitmap(app, bitmap, fileName)
                } finally {
                    bitmap.recycle()
                }
            }
            _uiState.update {
                it.copy(snapshotStatus = if (saved.isSuccess) SnapshotStatus.SAVED else SnapshotStatus.FAILED)
            }
            delay(2_600L)
            _uiState.update { it.copy(snapshotStatus = null) }
        }
    }

    fun reportSnapshotFailed() {
        viewModelScope.launch {
            _uiState.update { it.copy(snapshotStatus = SnapshotStatus.FAILED) }
            delay(2_400L)
            _uiState.update { it.copy(snapshotStatus = null) }
        }
    }

    fun attachAudioTrack(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val audioName = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                var display = "audio.mp3"
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && !c.isNull(idx)) display = c.getString(idx)
                    }
                }
                display
            }
            updateOptions {
                it.copy(
                    addedAudioUriString = uri.toString(),
                    addedAudioName = audioName,
                    muteAudio = false,
                )
            }
            _uiState.update { it.copy(activeDockTab = 2, isDrawerOpen = true) }
        }
    }

    fun clearAddedAudioTrack() {
        updateOptions {
            it.copy(
                addedAudioUriString = null,
                addedAudioName = null,
                replaceOriginalAudio = false,
            )
        }
    }

    fun importAtharProject(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AtharProjectBridge.importAtharUri(app, uri)
            }
            result.onSuccess { project ->
                if (!_uiState.value.isLocked) {
                    withContext(Dispatchers.IO) {
                        AtharProjectBridge.cleanupStaleCache(app, setOfNotNull(project.overlayPngPath))
                    }
                }
                updateOptions { current ->
                    AtharProjectBridge.applyToOptions(project, current).copy(
                        atharProjectTitle = project.title,
                        atharOverlayPath = project.overlayPngPath,
                        atharOverlayEnabled = project.overlayPngPath != null,
                    )
                }
                if (_uiState.value.source != null) {
                    _uiState.update { it.copy(currentScreen = AppScreen.STUDIO, activeDockTab = 0, isDrawerOpen = true) }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(error = AppError.GenericFailure(err.message ?: "Invalid .athar file.")) }
            }
        }
    }

    fun importVideo(uri: Uri) {
        if (_uiState.value.isLocked) return
        val app = getApplication<Application>()
        _uiState.update { it.copy(isImporting = true, error = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    val caps = MediaInspector.inspectDeviceCapabilities(app)
                    val meta = MediaInspector.inspectUri(app, uri).getOrThrow()
                    val profile = MediaInspector.analyzeVideoProfile(app, meta.uriString, meta.durationMs)
                    Triple(caps, meta, profile)
                }
            }

            result.onSuccess { (caps, meta, profile) ->
                ExportRepository.resetIfTerminal()
                _uiState.update { state ->
                    val nextOptions = state.options.copy(
                        cropOffsetX = 0f,
                        cropOffsetY = 0f,
                        rotationDegrees = 0,
                        trimStartMs = 0L,
                        trimEndMs = meta.durationMs,
                    ).normalizedForPlatform(caps)
                    prefs.saveOptions(nextOptions)
                    val suggestion = when {
                        profile != null && profile.averageLuma < 0.28f && nextOptions.preset != EnhancementPreset.LOW_LIGHT ->
                            EnhancementPreset.LOW_LIGHT
                        minOf(meta.displayWidth, meta.displayHeight) < 720 && nextOptions.preset == EnhancementPreset.NATURAL ->
                            EnhancementPreset.SOCIAL_POP
                        else -> null
                    }
                    prefs.saveProjectSession(
                        SavedProjectSession(
                            uriString = meta.uriString,
                            trimStartMs = 0L,
                            trimEndMs = meta.durationMs,
                            cropOffsetX = 0f,
                            cropOffsetY = 0f,
                            rotationDegrees = 0,
                        ),
                    )
                    syncShaderParams(nextOptions, state.splitCompareEnabled, state.splitPosition, false, false, state.simulateCompression)
                    state.copy(
                        currentScreen = AppScreen.STUDIO,
                        source = meta,
                        capabilities = caps,
                        options = nextOptions,
                        suggestedPreset = suggestion,
                        exportState = ExportState.Idle,
                        showResultPreview = false,
                        isHoldComparingOriginal = false,
                        isDrawerOpen = false,
                        activeSheet = StudioSheet.NONE,
                        isImporting = false,
                        previewZoom = 1f,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        error = AppError.UnableToReadVideo(error.message),
                    )
                }
            }
        }
    }

    @androidx.media3.common.util.UnstableApi
    fun startFullExportAfterSample() {
        val source = _uiState.value.source ?: return
        updateOptions { it.copy(trimStartMs = 0L, trimEndMs = source.durationMs) }
        startExport()
    }

    @androidx.media3.common.util.UnstableApi
    fun startExport() {
        val state = _uiState.value
        if (state.isLocked) return
        val source = state.source ?: return
        val app = getApplication<Application>()

        viewModelScope.launch {
            val audioUriStr = state.options.addedAudioUriString
            if (!state.options.muteAudio && !audioUriStr.isNullOrBlank()) {
                val audioReadable = withContext(Dispatchers.IO) {
                    runCatching {
                        app.contentResolver.openInputStream(audioUriStr.toUri())?.use { true } ?: false
                    }.getOrDefault(false)
                }
                if (!audioReadable) {
                    clearAddedAudioTrack()
                    _uiState.update {
                        it.copy(error = AppError.UnableToPrepareExport("Added audio track is no longer accessible."))
                    }
                    return@launch
                }
            }
            val caps = withContext(Dispatchers.IO) {
                MediaInspector.inspectDeviceCapabilities(app)
            }
            val planResult = ExportPlanCalculator.buildPlan(source, state.options, caps)
            planResult.onSuccess { plan ->
                _uiState.update {
                    it.copy(
                        capabilities = caps,
                        isDrawerOpen = false,
                        activeSheet = StudioSheet.NONE,
                        showResultPreview = false,
                        error = null,
                    )
                }
                ExportRepository.setState(ExportState.Preparing)
                ExportForegroundService.start(app, source, state.options, plan)
            }.onFailure { error ->
                val appError = (error as? LocalizedExportException)?.appError
                    ?: AppError.UnableToPrepareExport(error.message)
                _uiState.update {
                    it.copy(
                        capabilities = caps,
                        error = appError,
                    )
                }
            }
        }
    }

    @androidx.media3.common.util.UnstableApi
    fun cancelExport() {
        if (_uiState.value.exportState is ExportState.Preparing && !_uiState.value.isBatchRunning) {
            ExportForegroundService.cancelPendingIfPreparing()
        } else {
            ExportRepository.cancelActiveExport()
        }
    }

    fun shareCompletedOutput() {
        val completed = _uiState.value.completedOutput ?: return
        shareVideoUri(completed.outputUriString, completed.outputName)
    }

    fun shareVideoUri(uriString: String, name: String) {
        val app = getApplication<Application>()
        val uri = uriString.toUri()
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(app.contentResolver, name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(share, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(chooser)
    }

    fun openCompletedOutput() {
        val completed = _uiState.value.completedOutput ?: return
        openVideoUri(completed.outputUriString)
    }

    fun openVideoUri(uriString: String) {
        val app = getApplication<Application>()
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriString.toUri(), "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(viewIntent) }
            .onFailure {
                _uiState.update { it.copy(error = AppError.NoVideoPlayerFound) }
            }
    }

    fun calculateTempCacheBytes(): Long {
        val app = getApplication<Application>()
        fun dirSize(dir: java.io.File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        return dirSize(app.cacheDir)
    }

    fun clearTempCache(): Long {
        val app = getApplication<Application>()
        val activeOverlay = _uiState.value.options.atharOverlayPath
        val keepPaths = setOfNotNull(activeOverlay)
        AtharProjectBridge.cleanupStaleCache(app, keepPaths)
        app.cacheDir.listFiles()?.forEach { child ->
            if (child.name != "athar_bridge" && !_uiState.value.isLocked) {
                child.deleteRecursively()
            }
        }
        return calculateTempCacheBytes()
    }

    fun shareAppWithFriends() {
        val app = getApplication<Application>()
        val shareText = "UPSCALE Studio — 100% Local Video Upscaler & Athar Companion\nhttps://github.com/XRTM8/UPSCALE/releases/latest"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(chooser) }
    }

    private fun syncShaderParams(
        options: ExportOptions,
        splitEnabled: Boolean,
        splitPos: Float,
        showingExportedResult: Boolean,
        holdOriginal: Boolean,
        simulateCompression: Boolean = false,
    ) {
        liveShaderParams.set(
            LiveShaderParams(
                deblock = options.deblockStrength,
                denoise = options.denoiseStrength,
                detail = options.detailStrength,
                clarity = options.clarityStrength,
                vibrance = options.vibranceStrength,
                exposure = options.exposureStrength,
                warmth = options.warmthStrength,
                contrast = options.contrastStrength,
                shadows = options.shadowsStrength,
                filmGrain = options.filmGrainStrength,
                opticalGlow = options.opticalGlowStrength,
                antiBanding = options.antiBanding,
                simulateCompression = simulateCompression && !showingExportedResult && !holdOriginal,
                splitX = if (splitEnabled && !showingExportedResult && !holdOriginal) splitPos else -1f,
                showOriginalOnly = showingExportedResult || holdOriginal,
            ),
        )
    }
}
