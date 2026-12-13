package com.xrtm8.atharmotion.ui

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xrtm8.atharmotion.BuildConfig
import com.xrtm8.atharmotion.UpscaleApp
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.data.SavedProjectSession
import com.xrtm8.atharmotion.engine.AppUpdater
import com.xrtm8.atharmotion.engine.AtharProjectBridge
import com.xrtm8.atharmotion.engine.ExportForegroundService
import com.xrtm8.atharmotion.engine.ExportRepository
import com.xrtm8.atharmotion.engine.LiveShaderParams
import com.xrtm8.atharmotion.engine.MediaInspector
import com.xrtm8.atharmotion.engine.MediaShareHelper
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.engine.UpdateStatus
import com.xrtm8.atharmotion.engine.VideoFontManager
import com.xrtm8.atharmotion.model.AppError
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.ExportState
import com.xrtm8.atharmotion.model.LocalizedExportException
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.model.VideoMetadata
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
    val lastSnapshotUri: String? = null,
    val recentExports: List<RecentExportItem> = emptyList(),
    val customPresets: List<CustomPreset> = emptyList(),
    val savedProjects: List<SavedProjectEntry> = emptyList(),
    val selectedTextLayerId: String? = null,
    val batchQueue: List<BatchQueueItem> = emptyList(),
    val isBatchRunning: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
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
        currentPlan()?.let { return it.targetWidth to it.targetHeight }
        val w = source?.let { if (options.rotationDegrees % 180 != 0) it.displayHeight else it.displayWidth } ?: 0
        val h = source?.let { if (options.rotationDegrees % 180 != 0) it.displayWidth else it.displayHeight } ?: 0
        return ExportPlanCalculator.targetDimensions(
            format = options.postFormat,
            resolution = options.normalizedForPlatform(capabilities).resolution,
            sourceWidth = w,
            sourceHeight = h,
        )
    }

    fun currentPlan(): ExportPlan? {
        val meta = source ?: return null
        return ExportPlanCalculator.buildPlan(meta, options, capabilities).getOrNull()
    }
}

class StudioViewModel @JvmOverloads constructor(
    application: Application,
    private val prefs: com.xrtm8.atharmotion.di.PreferencesGateway = PreferencesStore(application),
) : AndroidViewModel(application) {
    val liveShaderParams = AtomicReference(LiveShaderParams())
    private val history = com.xrtm8.atharmotion.ui.state.UndoHistoryManager<ExportOptions>(25)
    private val libraryCoordinator = com.xrtm8.atharmotion.ui.state.ProjectLibraryCoordinator(prefs)
    private val optionsLock = Any()
    private val pendingExternalAthar = AtomicBoolean(false)
    private val exportPrepCancelled = AtomicBoolean(false)
    private var snapshotStatusJob: kotlinx.coroutines.Job? = null
    private var activeSavedProjectId: String? = null

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()
    private val updateController = UpdateController(application, prefs as PreferencesStore, viewModelScope, _uiState)
    private val batchController = BatchQueueController(application, viewModelScope, _uiState)

    init {
        viewModelScope.launch {
            val (loadedLang, loadedAmoled, loadedOpts, loadedPresets, loadedProjects, savedSession, caps, recents, restoredMeta) =
                withContext(Dispatchers.IO) {
                    prefs.preload()
                    ExportRepository.initFromPrefs(application)
                    ExportRepository.cleanupStaleCache(application)
                    AppUpdater.cleanupUpdateCache(application)
                    val lang = prefs.loadLanguage()
                    val amoled = prefs.loadAmoledWhite()
                    val opts = prefs.loadOptions()
                    val presets = prefs.loadCustomPresets()
                    val projects = prefs.loadSavedProjects()
                    val session = prefs.loadProjectSession()
                    val caps = MediaInspector.inspectDeviceCapabilities(application)
                    val recents = MediaInspector.queryRecentExports(application)
                    val restored = if (session != null && !pendingExternalAthar.get()) {
                        MediaInspector.inspectUri(application, session.uriString.toUri()).getOrNull()
                    } else {
                        null
                    }
                    InitBundle(lang, amoled, opts, presets, projects, session, caps, recents, restored)
                }
            _uiState.update { state ->
                val allowRestore = !pendingExternalAthar.get() && state.source == null && restoredMeta != null && savedSession != null
                val baseOpts = if (allowRestore) {
                    loadedOpts.copy(
                        trimStartMs = savedSession.trimStartMs.coerceIn(0L, (restoredMeta.durationMs - 500L).coerceAtLeast(0L)),
                        trimEndMs = (savedSession.trimEndMs ?: restoredMeta.durationMs).coerceIn(500L.coerceAtMost(restoredMeta.durationMs), restoredMeta.durationMs),
                        cropOffsetX = savedSession.cropOffsetX,
                        cropOffsetY = savedSession.cropOffsetY,
                        rotationDegrees = savedSession.rotationDegrees,
                    )
                } else {
                    if (state.options != StudioUiState().options) state.options else loadedOpts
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
                    language = loadedLang,
                    isAmoledWhite = loadedAmoled,
                    customPresets = loadedPresets,
                    capabilities = caps,
                    options = normalized,
                    selectedTextLayerId = normalized.textLayers.firstOrNull()?.id,
                    recentExports = recents,
                    savedProjects = loadedProjects,
                    source = if (pendingExternalAthar.get()) null else (state.source ?: restoredMeta),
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

    fun checkForUpdates(manual: Boolean = true) = updateController.checkForUpdates(manual)

    fun startUpdateDownload() = updateController.startUpdateDownload()

    fun dismissUpdateBanner() = updateController.dismissUpdateBanner()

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

    fun setFastPreview(active: Boolean) {
        liveShaderParams.updateAndGet { it.copy(fastPreview = active) }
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
        val opts = _uiState.value.options
        val preset = libraryCoordinator.buildCustomPreset(rawName, opts) ?: return
        synchronized(optionsLock) {
            _uiState.update { state ->
                val next = libraryCoordinator.addCustomPreset(state.customPresets, preset)
                val nextOpts = state.options.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = preset.id)
                prefs.saveOptions(nextOpts)
                syncShaderParams(nextOpts, state.splitCompareEnabled, state.splitPosition, state.showResultPreview, state.isHoldComparingOriginal, state.simulateCompression)
                state.copy(customPresets = next, options = nextOpts)
            }
        }
    }

    fun deleteCustomPreset(id: String) {
        synchronized(optionsLock) {
            _uiState.update { state ->
                val next = libraryCoordinator.deleteCustomPreset(state.customPresets, id)
                val nextOpts = if (state.options.activeCustomPresetId == id) {
                    state.options.copy(activeCustomPresetId = null).also { prefs.saveOptions(it) }
                } else {
                    state.options
                }
                syncShaderParams(nextOpts, state.splitCompareEnabled, state.splitPosition, state.showResultPreview, state.isHoldComparingOriginal, state.simulateCompression)
                state.copy(customPresets = next, options = nextOpts)
            }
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

    fun enqueueBatchVideos(uris: List<Uri>) = batchController.enqueueBatchVideos(uris)

    fun addCurrentVideoToBatch() = batchController.addCurrentVideoToBatch()

    fun removeBatchItem(id: String) = batchController.removeBatchItem(id)

    fun clearCompletedBatchItems() = batchController.clearCompletedBatchItems()

    fun retryFailedBatchItems() = batchController.retryFailedBatchItems()

    fun cycleBatchItemFormat(id: String) = batchController.cycleBatchItemFormat(id)

    @androidx.media3.common.util.UnstableApi
    fun startBatchExport() = batchController.startBatchExport()

    @androidx.media3.common.util.UnstableApi
    fun exportSocialBundle() = batchController.exportSocialBundle()

    fun updateOptions(transform: (ExportOptions) -> ExportOptions) {
        synchronized(optionsLock) {
            val state = _uiState.value
            if (state.isLocked) return
            val updated = transform(state.options).normalizedForPlatform(state.capabilities)
            if (updated == state.options) return
            history.record(state.options)
            applyOptionsState(state, updated)
        }
    }

    fun undo() {
        synchronized(optionsLock) {
            val state = _uiState.value
            if (state.isLocked) return
            val previous = history.undo(state.options) ?: return
            applyOptionsState(state, previous.normalizedForPlatform(state.capabilities))
        }
    }

    fun redo() {
        synchronized(optionsLock) {
            val state = _uiState.value
            if (state.isLocked) return
            val next = history.redo(state.options) ?: return
            applyOptionsState(state, next.normalizedForPlatform(state.capabilities))
        }
    }

    private fun applyOptionsState(state: StudioUiState, updated: ExportOptions) {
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
        syncShaderParams(
            updated,
            state.splitCompareEnabled,
            state.splitPosition,
            state.showResultPreview,
            state.isHoldComparingOriginal,
            state.simulateCompression,
        )
        val updatedProjects = state.source?.let { src ->
            libraryCoordinator.updateExistingProjectSnapshot(state.savedProjects, activeSavedProjectId, src, updated)
        } ?: state.savedProjects
        _uiState.update {
            val validSelectedTextId = it.selectedTextLayerId?.takeIf { id ->
                updated.textLayers.any { layer -> layer.id == id }
            }
            it.copy(
                options = updated,
                savedProjects = updatedProjects,
                selectedTextLayerId = validSelectedTextId,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
            )
        }
    }

    fun saveSnapshot(bitmap: Bitmap) {
        val app = getApplication<Application>()
        val sourceName = _uiState.value.activePreviewMetadata?.name
            ?.substringBeforeLast('.')
            ?.replace(Regex("[^A-Za-z0-9\\u0600-\\u06FF_-]+"), "_")
            ?.take(24)
            ?.ifBlank { "Frame" } ?: "Frame"
        val fileName = "AtharMotion_${sourceName}_${System.currentTimeMillis() % 100_000}.png"

        snapshotStatusJob?.cancel()
        snapshotStatusJob = viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    ExportRepository.saveSnapshotBitmap(app, bitmap, fileName)
                } finally {
                    bitmap.recycle()
                }
            }
            _uiState.update {
                it.copy(
                    snapshotStatus = if (saved.isSuccess) SnapshotStatus.SAVED else SnapshotStatus.FAILED,
                    lastSnapshotUri = saved.getOrNull()?.toString() ?: it.lastSnapshotUri,
                )
            }
            delay(4_000L)
            _uiState.update { it.copy(snapshotStatus = null) }
        }
    }

    fun sendLastSnapshotToAtharStudio() {
        val uriStr = _uiState.value.lastSnapshotUri ?: return
        val app = getApplication<Application>()
        val uri = uriStr.toUri()
        val directIntent = Intent(Intent.ACTION_SEND).apply {
            setPackage("app.xrtm8.athar")
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val target = if (directIntent.resolveActivity(app.packageManager) != null) {
            directIntent
        } else {
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Athar Studio",
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { app.startActivity(target) }
    }

    fun sendProjectToAtharStudio() {
        val state = _uiState.value
        val app = getApplication<Application>()
        val title = state.options.atharProjectTitle
            ?: state.source?.name?.substringBeforeLast('.')
            ?: "Athar Motion"
        viewModelScope.launch {
            val fileResult = withContext(Dispatchers.IO) {
                AtharProjectBridge.exportToTempAtharFile(app, state.options, title)
            }
            fileResult.onSuccess { file ->
                runCatching {
                    AtharProjectBridge.launchAtharStudioWithFile(app, file, "application/octet-stream")
                }
            }
        }
    }

    fun detachAtharOverlay() {
        updateOptions {
            it.copy(
                atharOverlayPath = null,
                atharProjectTitle = null,
                atharOverlayEnabled = false,
            )
        }
    }

    fun reportSnapshotFailed() {
        snapshotStatusJob?.cancel()
        snapshotStatusJob = viewModelScope.launch {
            _uiState.update { it.copy(snapshotStatus = SnapshotStatus.FAILED) }
            delay(2_400L)
            _uiState.update { it.copy(snapshotStatus = null) }
        }
    }

    fun attachAudioTrack(uri: Uri) {
        if (_uiState.value.isLocked) return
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
            if (_uiState.value.isLocked) return@launch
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
                addedAudioStartMs = 0L,
                replaceOriginalAudio = false,
            )
        }
    }

    fun addExtraClip(uri: Uri) {
        if (_uiState.value.isLocked) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val mime = app.contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("image/")) {
                    MediaInspector.inspectImageUri(app, uri, 4_000L).getOrNull()
                } else {
                    MediaInspector.inspectUri(app, uri).getOrNull()
                }
            }
            if (meta != null && !_uiState.value.isLocked) {
                updateOptions { it.copy(extraClips = it.extraClips + meta) }
            }
        }
    }

    fun removeExtraClip(index: Int) {
        if (_uiState.value.isLocked) return
        updateOptions { opts ->
            if (index in opts.extraClips.indices) {
                opts.copy(extraClips = opts.extraClips.toMutableList().apply { removeAt(index) })
            } else {
                opts
            }
        }
    }

    fun selectTextLayer(id: String?) {
        _uiState.update { it.copy(selectedTextLayerId = id) }
    }

    fun moveTextLayer(id: String, normX: Float, normY: Float) {
        updateOptions { opts ->
            opts.copy(
                textLayers = opts.textLayers.map { layer ->
                    if (layer.id == id) {
                        layer.copy(normX = normX.coerceIn(0.05f, 0.95f), normY = normY.coerceIn(0.05f, 0.95f))
                    } else {
                        layer
                    }
                },
            )
        }
    }

    fun importFontUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                VideoFontManager.importFontUri(app, uri)
            }
            res.onSuccess { font ->
                val selId = _uiState.value.selectedTextLayerId
                if (selId != null) {
                    updateOptions { opts ->
                        opts.copy(
                            textLayers = opts.textLayers.map {
                                if (it.id == selId) it.copy(fontKey = font.key) else it
                            },
                        )
                    }
                }
            }.onFailure { err ->
                val isAr = _uiState.value.language.isRtl
                val fallback = if (isAr) "تعذر استيراد الخط." else "Unable to import font."
                _uiState.update { it.copy(isImporting = false, error = AppError.GenericFailure(err.message ?: fallback)) }
            }
        }
    }

    fun exportAtharProject(destUri: Uri) {
        val app = getApplication<Application>()
        val state = _uiState.value
        val title = state.source?.name?.substringBeforeLast('.') ?: state.options.atharProjectTitle ?: "Athar Motion"
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                AtharProjectBridge.exportToAtharUri(app, state.options, title, destUri)
            }
            res.onFailure { err ->
                val isAr = _uiState.value.language.isRtl
                val fallback = if (isAr) "فشل تصدير ملف .athar." else "Failed to export .athar."
                _uiState.update { it.copy(isImporting = false, error = AppError.GenericFailure(err.message ?: fallback)) }
            }
        }
    }

    fun handleIncomingExternalUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val mime = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
            }
            val path = uri.path.orEmpty()
            val isImage = mime.startsWith("image/", ignoreCase = true) ||
                path.endsWith(".png", ignoreCase = true) ||
                path.endsWith(".jpg", ignoreCase = true) ||
                path.endsWith(".jpeg", ignoreCase = true) ||
                path.endsWith(".webp", ignoreCase = true)
            if (isImage) {
                importImage(uri)
                return@launch
            }
            val isAthar = withContext(Dispatchers.IO) {
                if (path.endsWith(".athar", ignoreCase = true)) return@withContext true
                if (mime.startsWith("video/", ignoreCase = true)) return@withContext false
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        val header = ByteArray(4)
                        val read = stream.read(header)
                        read == 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
                    } ?: false
                }.getOrDefault(false)
            }
            if (isAthar) {
                importAtharProject(uri, fromExternalIntent = true)
            } else {
                importVideo(uri)
            }
        }
    }

    fun importAtharProject(uri: Uri, fromExternalIntent: Boolean = false) {
        if (_uiState.value.isLocked) return
        val app = getApplication<Application>()
        if (fromExternalIntent) {
            pendingExternalAthar.set(true)
            ExportRepository.resetIfTerminal()
            synchronized(optionsLock) {
                history.clear()
            }
            prefs.saveProjectSession(null)
            _uiState.update { state ->
                val resetOpts = state.options.copy(
                    trimStartMs = 0L,
                    trimEndMs = null,
                    cropOffsetX = 0f,
                    cropOffsetY = 0f,
                    rotationDegrees = 0,
                    flipHorizontal = false,
                    addedAudioUriString = null,
                    addedAudioName = null,
                    addedAudioStartMs = 0L,
                    replaceOriginalAudio = false,
                )
                state.copy(
                    source = null,
                    isImporting = true,
                    options = resetOpts,
                    selectedTextLayerId = null,
                    currentScreen = AppScreen.HOME,
                    isDrawerOpen = false,
                    activeSheet = StudioSheet.NONE,
                    exportState = ExportState.Idle,
                    showResultPreview = false,
                    canUndo = false,
                    canRedo = false,
                )
            }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AtharProjectBridge.importAtharUri(app, uri)
            }
            result.onSuccess { project ->
                if (fromExternalIntent) {
                    pendingExternalAthar.set(false)
                }
                if (_uiState.value.isLocked) return@onSuccess
                withContext(Dispatchers.IO) {
                    val keepPaths = setOfNotNull(project.overlayPngPath, project.thumbnailPngPath)
                    AtharProjectBridge.cleanupStaleCache(app, keepPaths)
                }
                if (fromExternalIntent) {
                    synchronized(optionsLock) {
                        history.clear()
                    }
                    val fallbackImagePath = project.thumbnailPngPath ?: project.overlayPngPath
                    val imageSourceMeta = if (fallbackImagePath != null) {
                        withContext(Dispatchers.IO) {
                            MediaInspector.inspectImageUri(app, java.io.File(fallbackImagePath).toUri(), 5_000L).getOrNull()
                        }
                    } else {
                        null
                    }
                    val updated = AtharProjectBridge.applyToOptions(project, _uiState.value.options).copy(
                        atharProjectTitle = project.title,
                        atharOverlayPath = if (imageSourceMeta != null) null else project.overlayPngPath,
                        atharOverlayEnabled = imageSourceMeta == null && project.overlayPngPath != null,
                        trimStartMs = 0L,
                        trimEndMs = imageSourceMeta?.durationMs,
                    ).normalizedForPlatform(_uiState.value.capabilities)
                    applyOptionsState(_uiState.value, updated)
                    _uiState.update {
                        it.copy(
                            source = imageSourceMeta ?: it.source,
                            isImporting = false,
                            currentScreen = if (imageSourceMeta != null) AppScreen.STUDIO else it.currentScreen,
                            isDrawerOpen = imageSourceMeta != null,
                            activeDockTab = if (imageSourceMeta != null) 0 else it.activeDockTab,
                            selectedTextLayerId = updated.textLayers.firstOrNull()?.id,
                            canUndo = false,
                            canRedo = false,
                        )
                    }
                    imageSourceMeta?.let { imgMeta ->
                        prefs.saveProjectSession(
                            SavedProjectSession(
                                uriString = imgMeta.uriString,
                                trimStartMs = 0L,
                                trimEndMs = imgMeta.durationMs,
                                cropOffsetX = updated.cropOffsetX,
                                cropOffsetY = updated.cropOffsetY,
                                rotationDegrees = updated.rotationDegrees,
                            ),
                        )
                    }
                } else {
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
                }
            }.onFailure { err ->
                if (fromExternalIntent) {
                    pendingExternalAthar.set(false)
                }
                val isAr = _uiState.value.language.isRtl
                val fallback = if (isAr) "ملف .athar غير صالح." else "Invalid .athar file."
                _uiState.update { it.copy(isImporting = false, error = AppError.GenericFailure(err.message ?: fallback)) }
            }
        }
    }

    fun setImageDurationMs(durationMs: Long) {
        val state = _uiState.value
        if (state.isLocked) return
        val src = state.source ?: return
        if (!src.isImageSource) return
        val clamped = durationMs.coerceIn(1_000L, 60_000L)
        _uiState.update { it.copy(source = src.copy(durationMs = clamped)) }
        updateOptions { it.copy(trimStartMs = 0L, trimEndMs = clamped) }
    }

    fun importImage(
        uri: Uri,
        initialDurationMs: Long = 5_000L,
        restoredOptions: ExportOptions? = null,
    ) {
        if (_uiState.value.isLocked) return
        pendingExternalAthar.set(false)
        val app = getApplication<Application>()
        _uiState.update { it.copy(isImporting = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val persistable = uri.scheme == "file" || runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                        true
                    }.getOrDefault(false)
                    val caps = MediaInspector.inspectDeviceCapabilities(app)
                    val meta = MediaInspector.inspectImageUri(app, uri, initialDurationMs).getOrThrow()
                    Triple(caps, meta, persistable)
                }
            }
            result.onSuccess { (caps, meta, persistable) ->
                ExportRepository.resetIfTerminal()
                synchronized(optionsLock) {
                    history.clear()
                }
                _uiState.update { state ->
                    val nextOptions = (restoredOptions ?: state.options.copy(
                        cropOffsetX = 0f,
                        cropOffsetY = 0f,
                        rotationDegrees = 0,
                        flipHorizontal = false,
                        trimStartMs = 0L,
                        trimEndMs = meta.durationMs,
                        playbackSpeed = 1.0f,
                        kenBurnsMode = com.xrtm8.atharmotion.model.KenBurnsMode.NONE,
                        atmosphereMask = com.xrtm8.atharmotion.model.AtmosphereMask.NONE,
                        cinemaMaskMode = com.xrtm8.atharmotion.model.CinemaMaskMode.NONE,
                        gradientScrimStrength = 0f,
                        textLayers = emptyList(),
                        extraClips = emptyList(),
                        atharOverlayPath = null,
                        atharProjectTitle = null,
                        atharOverlayEnabled = false,
                        addedAudioUriString = null,
                        addedAudioName = null,
                        addedAudioStartMs = 0L,
                        replaceOriginalAudio = false,
                    )).normalizedForPlatform(caps)
                    prefs.saveOptions(nextOptions)
                    if (persistable) {
                        prefs.saveProjectSession(
                            SavedProjectSession(
                                uriString = meta.uriString,
                                trimStartMs = 0L,
                                trimEndMs = meta.durationMs,
                                cropOffsetX = nextOptions.cropOffsetX,
                                cropOffsetY = nextOptions.cropOffsetY,
                                rotationDegrees = nextOptions.rotationDegrees,
                            ),
                        )
                    } else {
                        prefs.saveProjectSession(null)
                    }
                    val updatedProjects = if (persistable) {
                        val targetId = if (restoredOptions != null) activeSavedProjectId else null
                        val existingEntry = targetId?.let { id -> state.savedProjects.firstOrNull { it.id == id } }
                        val entry = SavedProjectEntry(
                            id = existingEntry?.id ?: java.util.UUID.randomUUID().toString(),
                            title = existingEntry?.title ?: meta.name,
                            uriString = meta.uriString,
                            updatedAtMs = System.currentTimeMillis(),
                            postFormat = nextOptions.postFormat,
                            preset = nextOptions.preset,
                            textLayerCount = nextOptions.textLayers.size,
                            isImageSource = true,
                            optionsSnapshotJson = prefs.encodeOptionsSnapshot(nextOptions),
                        )
                        activeSavedProjectId = entry.id
                        val remaining = if (existingEntry != null) {
                            state.savedProjects.filterNot { it.id == existingEntry.id }
                        } else {
                            state.savedProjects
                        }
                        (listOf(entry) + remaining)
                            .take(24)
                            .also { prefs.saveSavedProjects(it) }
                    } else {
                        activeSavedProjectId = null
                        state.savedProjects
                    }
                    syncShaderParams(nextOptions, state.splitCompareEnabled, state.splitPosition, false, false, state.simulateCompression)
                    state.copy(
                        source = meta,
                        capabilities = caps,
                        options = nextOptions,
                        savedProjects = updatedProjects,
                        selectedTextLayerId = nextOptions.textLayers.firstOrNull()?.id,
                        suggestedPreset = null,
                        currentScreen = AppScreen.STUDIO,
                        activeDockTab = 0,
                        isDrawerOpen = false,
                        isImporting = false,
                        showResultPreview = false,
                        previewZoom = 1f,
                        canUndo = false,
                        canRedo = false,
                        error = null,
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

    fun openSavedProject(entry: SavedProjectEntry) {
        if (_uiState.value.isLocked) return
        activeSavedProjectId = entry.id
        val restored = prefs.decodeOptionsSnapshot(entry.optionsSnapshotJson, _uiState.value.options)
        if (entry.isImageSource) {
            importImage(
                uri = entry.uriString.toUri(),
                initialDurationMs = restored?.trimEndMs ?: 5_000L,
                restoredOptions = restored,
            )
        } else {
            importVideo(
                uri = entry.uriString.toUri(),
                initialPostFormat = entry.postFormat,
                initialPreset = entry.preset,
                restoredOptions = restored,
            )
        }
    }

    fun renameSavedProject(projectId: String, newTitle: String) {
        val updated = libraryCoordinator.renameProject(_uiState.value.savedProjects, projectId, newTitle) ?: return
        _uiState.update { it.copy(savedProjects = updated) }
    }

    fun duplicateSavedProject(projectId: String) {
        val updated = libraryCoordinator.duplicateProject(_uiState.value.savedProjects, projectId, _uiState.value.language) ?: return
        _uiState.update { it.copy(savedProjects = updated) }
    }

    fun deleteSavedProject(projectId: String) {
        val updated = libraryCoordinator.deleteProject(_uiState.value.savedProjects, projectId)
        _uiState.update { it.copy(savedProjects = updated) }
    }

    fun importVideo(
        uri: Uri,
        initialPostFormat: PostFormat? = null,
        initialPreset: EnhancementPreset? = null,
        restoredOptions: ExportOptions? = null,
    ) {
        if (_uiState.value.isLocked) return
        pendingExternalAthar.set(false)
        val app = getApplication<Application>()
        _uiState.update { it.copy(isImporting = true, error = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val persistable = uri.scheme == "file" || runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                        true
                    }.getOrDefault(false)
                    val caps = MediaInspector.inspectDeviceCapabilities(app)
                    val meta = MediaInspector.inspectUri(app, uri).getOrThrow()
                    val profile = MediaInspector.analyzeVideoProfile(app, meta.uriString, meta.durationMs)
                    ImportVideoResult(caps, meta, profile, persistable)
                }
            }

            result.onSuccess { (caps, meta, profile, persistable) ->
                if (com.xrtm8.atharmotion.engine.ThumbnailCache.getTrimStrip(meta.uriString) == null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val frames = MediaInspector.extractTrimThumbnails(app, meta.uriString, meta.durationMs, count = 9)
                        if (frames.isNotEmpty()) {
                            com.xrtm8.atharmotion.engine.ThumbnailCache.putTrimStrip(meta.uriString, frames)
                        }
                    }
                }
                ExportRepository.resetIfTerminal()
                synchronized(optionsLock) {
                    history.clear()
                }
                _uiState.update { state ->
                    val base = initialPreset?.let { state.options.withPreset(it) } ?: state.options
                    val nextOptions = (restoredOptions ?: base.copy(
                        postFormat = initialPostFormat ?: base.postFormat,
                        cropOffsetX = 0f,
                        cropOffsetY = 0f,
                        rotationDegrees = 0,
                        flipHorizontal = false,
                        trimStartMs = 0L,
                        trimEndMs = meta.durationMs,
                        playbackSpeed = 1.0f,
                        kenBurnsMode = com.xrtm8.atharmotion.model.KenBurnsMode.NONE,
                        atmosphereMask = com.xrtm8.atharmotion.model.AtmosphereMask.NONE,
                        cinemaMaskMode = com.xrtm8.atharmotion.model.CinemaMaskMode.NONE,
                        gradientScrimStrength = 0f,
                        textLayers = emptyList(),
                        extraClips = emptyList(),
                        atharOverlayPath = null,
                        atharProjectTitle = null,
                        atharOverlayEnabled = false,
                        addedAudioUriString = null,
                        addedAudioName = null,
                        addedAudioStartMs = 0L,
                        replaceOriginalAudio = false,
                    )).normalizedForPlatform(caps)
                    prefs.saveOptions(nextOptions)
                    val suggestion = when {
                        profile != null && profile.averageLuma < 0.28f && nextOptions.preset != EnhancementPreset.LOW_LIGHT ->
                            EnhancementPreset.LOW_LIGHT
                        minOf(meta.displayWidth, meta.displayHeight) < 720 && nextOptions.preset == EnhancementPreset.NATURAL ->
                            EnhancementPreset.SOCIAL_POP
                        else -> null
                    }
                    if (persistable) {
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
                    } else {
                        prefs.saveProjectSession(null)
                    }
                    val updatedProjects = if (persistable) {
                        val targetId = if (restoredOptions != null) activeSavedProjectId else null
                        val existingEntry = targetId?.let { id -> state.savedProjects.firstOrNull { it.id == id } }
                        val entry = SavedProjectEntry(
                            id = existingEntry?.id ?: java.util.UUID.randomUUID().toString(),
                            title = existingEntry?.title ?: meta.name,
                            uriString = meta.uriString,
                            updatedAtMs = System.currentTimeMillis(),
                            postFormat = nextOptions.postFormat,
                            preset = nextOptions.preset,
                            textLayerCount = nextOptions.textLayers.size,
                            isImageSource = false,
                            optionsSnapshotJson = prefs.encodeOptionsSnapshot(nextOptions),
                        )
                        activeSavedProjectId = entry.id
                        val remaining = if (existingEntry != null) {
                            state.savedProjects.filterNot { it.id == existingEntry.id }
                        } else {
                            state.savedProjects
                        }
                        (listOf(entry) + remaining).take(24).also {
                            prefs.saveSavedProjects(it)
                        }
                    } else {
                        activeSavedProjectId = null
                        state.savedProjects
                    }
                    syncShaderParams(nextOptions, state.splitCompareEnabled, state.splitPosition, false, false, state.simulateCompression)
                    state.copy(
                        currentScreen = AppScreen.STUDIO,
                        source = meta,
                        capabilities = caps,
                        options = nextOptions,
                        savedProjects = updatedProjects,
                        selectedTextLayerId = nextOptions.textLayers.firstOrNull()?.id,
                        suggestedPreset = suggestion,
                        exportState = ExportState.Idle,
                        showResultPreview = false,
                        isHoldComparingOriginal = false,
                        isDrawerOpen = false,
                        activeSheet = StudioSheet.NONE,
                        isImporting = false,
                        previewZoom = 1f,
                        canUndo = false,
                        canRedo = false,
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
        val exportOptions = state.options
        val app = getApplication<Application>()
        exportPrepCancelled.set(false)
        ExportRepository.setState(ExportState.Preparing)

        viewModelScope.launch {
            val audioUriStr = exportOptions.addedAudioUriString
            if (!exportOptions.muteAudio && !audioUriStr.isNullOrBlank()) {
                val audioReadable = withContext(Dispatchers.IO) {
                    runCatching {
                        app.contentResolver.openInputStream(audioUriStr.toUri())?.use { true } ?: false
                    }.getOrDefault(false)
                }
                if (exportPrepCancelled.get()) return@launch
                if (!audioReadable) {
                    ExportRepository.setState(ExportState.Idle)
                    _uiState.update { it.copy(exportState = ExportState.Idle) }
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
            if (exportPrepCancelled.get()) return@launch
            val planResult = ExportPlanCalculator.buildPlan(source, exportOptions, caps)
            planResult.onSuccess { plan ->
                if (exportPrepCancelled.get()) return@onSuccess
                _uiState.update {
                    it.copy(
                        capabilities = caps,
                        isDrawerOpen = false,
                        activeSheet = StudioSheet.NONE,
                        showResultPreview = false,
                        error = null,
                    )
                }
                ExportForegroundService.start(app, source, exportOptions, plan)
            }.onFailure { error ->
                ExportRepository.setState(ExportState.Idle)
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
        exportPrepCancelled.set(true)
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
        MediaShareHelper.shareVideoUri(getApplication(), uriString, name)
    }

    fun openCompletedOutput() {
        val completed = _uiState.value.completedOutput ?: return
        openVideoUri(completed.outputUriString)
    }

    fun openVideoUri(uriString: String) {
        if (!MediaShareHelper.openVideoUri(getApplication(), uriString)) {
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
        if (!_uiState.value.isLocked) {
            val activeOverlay = _uiState.value.options.atharOverlayPath
            val activeSourcePath = _uiState.value.source?.uriString?.let { uriStr ->
                runCatching { android.net.Uri.parse(uriStr).takeIf { it.scheme == "file" }?.path }.getOrNull()
            }
            val keepPaths = setOfNotNull(activeOverlay, activeSourcePath)
            AtharProjectBridge.cleanupStaleCache(app, keepPaths)
            app.cacheDir.listFiles()?.forEach { child ->
                if (child.name != "athar_bridge" && child.name != "updates") {
                    child.deleteRecursively()
                }
            }
        }
        return calculateTempCacheBytes()
    }

    fun shareAppWithFriends() {
        MediaShareHelper.shareAppWithFriends(getApplication())
    }

    @androidx.media3.common.util.UnstableApi
    fun dispatch(action: com.xrtm8.atharmotion.ui.state.StudioAction) {
        when (action) {
            is com.xrtm8.atharmotion.ui.state.StudioAction.NavigateHome -> navigateToHome()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ToggleTheme -> toggleTheme()
            is com.xrtm8.atharmotion.ui.state.StudioAction.Undo -> undo()
            is com.xrtm8.atharmotion.ui.state.StudioAction.Redo -> redo()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ToggleSafeZones -> toggleSafeZones()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ToggleSplitCompare -> toggleSplitCompare()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ToggleSimulateCompression -> toggleSimulateCompression()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ToggleZoom -> toggleZoom()
            is com.xrtm8.atharmotion.ui.state.StudioAction.SetShowResult -> setShowResultPreview(action.show)
            is com.xrtm8.atharmotion.ui.state.StudioAction.SelectDockTab -> selectDockTab(action.tab)
            is com.xrtm8.atharmotion.ui.state.StudioAction.CloseDrawer -> closeDrawer()
            is com.xrtm8.atharmotion.ui.state.StudioAction.OpenSheet -> openSheet(action.sheet)
            is com.xrtm8.atharmotion.ui.state.StudioAction.DismissSheet -> closeSheet()
            is com.xrtm8.atharmotion.ui.state.StudioAction.DismissError -> dismissError()
            is com.xrtm8.atharmotion.ui.state.StudioAction.UpdateOptions -> updateOptions(action.transform)
            is com.xrtm8.atharmotion.ui.state.StudioAction.ApplyPreset -> applyPreset(action.preset)
            is com.xrtm8.atharmotion.ui.state.StudioAction.ApplyCustomPreset -> applyCustomPreset(action.custom)
            is com.xrtm8.atharmotion.ui.state.StudioAction.SaveCustomPreset -> saveCustomPreset(action.name)
            is com.xrtm8.atharmotion.ui.state.StudioAction.DeleteCustomPreset -> deleteCustomPreset(action.id)
            is com.xrtm8.atharmotion.ui.state.StudioAction.ResetFilters -> resetEnhancementDefaults()
            is com.xrtm8.atharmotion.ui.state.StudioAction.StartExport -> startExport()
            is com.xrtm8.atharmotion.ui.state.StudioAction.CancelExport -> cancelExport()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ExportBundle -> exportSocialBundle()
            is com.xrtm8.atharmotion.ui.state.StudioAction.SelectTextLayer -> selectTextLayer(action.id)
            is com.xrtm8.atharmotion.ui.state.StudioAction.MoveTextLayer -> moveTextLayer(action.id, action.normX, action.normY)
            is com.xrtm8.atharmotion.ui.state.StudioAction.RotateFrame -> rotateFrame90()
            is com.xrtm8.atharmotion.ui.state.StudioAction.ClearAudioTrack -> clearAddedAudioTrack()
            is com.xrtm8.atharmotion.ui.state.StudioAction.SeekPreview -> requestPreviewSeek(action.positionMs)
            is com.xrtm8.atharmotion.ui.state.StudioAction.SetImageDurationMs -> setImageDurationMs(action.durationMs)
            is com.xrtm8.atharmotion.ui.state.StudioAction.RemoveExtraClip -> removeExtraClip(action.index)
            is com.xrtm8.atharmotion.ui.state.StudioAction.DetachAtharOverlay -> detachAtharOverlay()
            is com.xrtm8.atharmotion.ui.state.StudioAction.OpenRecent -> {
                if (!MediaShareHelper.openVideoUri(getApplication(), action.item.uriString)) {
                    _uiState.update { it.copy(error = AppError.NoVideoPlayerFound) }
                }
            }
            is com.xrtm8.atharmotion.ui.state.StudioAction.ShareRecent -> {
                MediaShareHelper.shareVideoUri(getApplication(), action.item.uriString, action.item.name)
            }
        }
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
                vignette = options.vignetteStrength,
                glitch = options.glitchStrength,
                flutedGlass = options.flutedGlassStrength,
                splitTone = options.splitToneWarmth,
                shadowWarmth = options.shadowWarmth,
                midtoneTint = options.midtoneTint,
                highlightWarmth = options.highlightWarmth,
                gradientScrim = options.gradientScrimStrength,
                cinemaMaskMode = options.cinemaMaskMode.ordinal,
                monochrome = options.preset == EnhancementPreset.BW_NOIR,
                antiBanding = options.antiBanding,
                simulateCompression = simulateCompression && !showingExportedResult && !holdOriginal,
                splitX = if (splitEnabled && !showingExportedResult && !holdOriginal) splitPos else -1f,
                showOriginalOnly = showingExportedResult || holdOriginal,
                fastPreview = liveShaderParams.get().fastPreview,
            ),
        )
    }

    private data class InitBundle(
        val lang: AppLanguage,
        val amoled: Boolean,
        val opts: ExportOptions,
        val presets: List<CustomPreset>,
        val projects: List<SavedProjectEntry>,
        val session: SavedProjectSession?,
        val caps: DeviceCapabilities,
        val recents: List<RecentExportItem>,
        val restored: VideoMetadata?,
    )

    private data class ImportVideoResult(
        val caps: DeviceCapabilities,
        val meta: VideoMetadata,
        val profile: com.xrtm8.atharmotion.engine.VideoVisualProfile?,
        val persistable: Boolean,
    )
}
