package com.xrtm8.atharmotion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.xrtm8.atharmotion.engine.AppUpdater
import com.xrtm8.atharmotion.engine.UpdateStatus
import com.xrtm8.atharmotion.ui.StudioScreen
import com.xrtm8.atharmotion.ui.StudioViewModel
import com.xrtm8.atharmotion.ui.theme.UpscaleStudioTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            handleIncomingVideoIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.isAmoledWhite) {
                val style = if (state.isAmoledWhite) {
                    SystemBarStyle.light(Color.WHITE, Color.WHITE)
                } else {
                    SystemBarStyle.dark(Color.BLACK)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            val pickVideoLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importVideo(uri)
                }
            }

            val pickImageLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importImage(uri)
                }
            }

            val pickBatchVideosLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickMultipleVisualMedia(50),
            ) { uris ->
                if (uris.isNotEmpty()) {
                    viewModel.enqueueBatchVideos(uris)
                }
            }

            val pickExtraClipLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia(),
            ) { uri ->
                if (uri != null) {
                    viewModel.addExtraClip(uri)
                }
            }

            val pickAudioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    viewModel.attachAudioTrack(uri)
                }
            }

            val importAtharLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importAtharProject(uri)
                }
            }

            val importFontLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importFontUri(uri)
                }
            }

            val exportAtharLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
            ) { uri ->
                if (uri != null) {
                    viewModel.exportAtharProject(uri)
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) {
                viewModel.startExport()
            }

            val installPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) {
                val ready = viewModel.uiState.value.updateStatus as? UpdateStatus.ReadyToInstall
                if (ready != null && AppUpdater.canRequestPackageInstalls(this)) {
                    startActivity(AppUpdater.createInstallIntent(this, ready.apkFile))
                }
            }

            UpscaleStudioTheme(isAmoledWhite = state.isAmoledWhite) {
                StudioScreen(
                    state = state,
                    shaderParamsRef = viewModel.liveShaderParams,
                    onNavigateHome = viewModel::navigateToHome,
                    onNavigateStudio = viewModel::navigateToStudio,
                    onPickVideo = {
                        pickVideoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                        )
                    },
                    onPickImage = {
                        pickImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onSetImageDurationMs = viewModel::setImageDurationMs,
                    onImportAthar = { importAtharLauncher.launch(arrayOf("*/*")) },
                    onExportAthar = {
                        val base = state.source?.name?.substringBeforeLast('.') ?: "AtharMotion"
                        exportAtharLauncher.launch("$base.athar")
                    },
                    onPickAudioTrack = { pickAudioLauncher.launch(arrayOf("audio/*")) },
                    onClearAudioTrack = viewModel::clearAddedAudioTrack,
                    onAddExtraClip = {
                        pickExtraClipLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                        )
                    },
                    onRemoveExtraClip = viewModel::removeExtraClip,
                    onSendToAtharStudio = viewModel::sendProjectToAtharStudio,
                    onDetachAtharOverlay = viewModel::detachAtharOverlay,
                    onSendSnapshotToAtharStudio = viewModel::sendLastSnapshotToAtharStudio,
                    onToggleLanguage = viewModel::toggleLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onSelectDockTab = viewModel::selectDockTab,
                    onCloseDrawer = viewModel::closeDrawer,
                    onOpenSheet = viewModel::openSheet,
                    onCloseSheet = viewModel::closeSheet,
                    onToggleSplitCompare = viewModel::toggleSplitCompare,
                    onSplitPositionChange = viewModel::updateSplitPosition,
                    onHoldCompareOriginal = viewModel::setHoldCompareOriginal,
                    onToggleSimulateCompression = viewModel::toggleSimulateCompression,
                    onApplySuggestedPreset = viewModel::applySuggestedPreset,
                    onDismissSuggestedPreset = viewModel::dismissSuggestedPreset,
                    onToggleSafeZones = viewModel::toggleSafeZones,
                    onToggleZoom = viewModel::toggleZoom,
                    onZoomChange = viewModel::updateZoom,
                    onRotateFrame = viewModel::rotateFrame90,
                    onSetShowResult = viewModel::setShowResultPreview,
                    onUpdateOptions = viewModel::updateOptions,
                    onApplyPreset = viewModel::applyPreset,
                    onApplyCustomPreset = viewModel::applyCustomPreset,
                    onSaveCustomPreset = viewModel::saveCustomPreset,
                    onDeleteCustomPreset = viewModel::deleteCustomPreset,
                    onResetFilters = viewModel::resetEnhancementDefaults,
                    onSaveSnapshot = viewModel::saveSnapshot,
                    onSnapshotFailed = viewModel::reportSnapshotFailed,
                    onStartExport = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.startExport()
                        }
                    },
                    onStartFullExportAfterSample = viewModel::startFullExportAfterSample,
                    onExportBundle = viewModel::exportSocialBundle,
                    onCancelExport = viewModel::cancelExport,
                    onPickBatchVideos = {
                        pickBatchVideosLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                        )
                    },
                    onAddCurrentVideoToBatch = viewModel::addCurrentVideoToBatch,
                    onRemoveBatchItem = viewModel::removeBatchItem,
                    onCycleBatchItemFormat = viewModel::cycleBatchItemFormat,
                    onClearDoneBatch = viewModel::clearCompletedBatchItems,
                    onRetryFailedBatch = viewModel::retryFailedBatchItems,
                    onStartBatchExport = viewModel::startBatchExport,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onSelectTextLayer = viewModel::selectTextLayer,
                    onMoveTextLayer = viewModel::moveTextLayer,
                    onImportFont = { importFontLauncher.launch(arrayOf("*/*")) },
                    onFastPreviewChange = viewModel::setFastPreview,
                    onSeekPreview = viewModel::requestPreviewSeek,
                    onOpenOutput = viewModel::openCompletedOutput,
                    onShareOutput = viewModel::shareCompletedOutput,
                    onOpenRecent = { item -> viewModel.openVideoUri(item.uriString) },
                    onShareRecent = { item -> viewModel.shareVideoUri(item.uriString, item.name) },
                    onImportRecent = { item ->
                        viewModel.closeSheet()
                        viewModel.importVideo(item.uriString.toUri())
                    },
                    onDeleteRecent = viewModel::deleteRecentExport,
                    onOpenSavedProject = viewModel::openSavedProject,
                    onRenameSavedProject = viewModel::renameSavedProject,
                    onDuplicateSavedProject = viewModel::duplicateSavedProject,
                    onDeleteSavedProject = viewModel::deleteSavedProject,
                    onRefreshRecents = viewModel::refreshRecentExports,
                    onDismissError = viewModel::dismissError,
                    onCheckUpdate = { viewModel.checkForUpdates(manual = true) },
                    onStartUpdateDownload = viewModel::startUpdateDownload,
                    onInstallUpdate = {
                        val ready = state.updateStatus as? UpdateStatus.ReadyToInstall
                        if (ready != null) {
                            if (AppUpdater.canRequestPackageInstalls(this)) {
                                startActivity(AppUpdater.createInstallIntent(this, ready.apkFile))
                            } else {
                                installPermissionLauncher.launch(AppUpdater.createUnknownSourcesSettingsIntent(this))
                            }
                        }
                    },
                    onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                    onCalculateTempCacheBytes = viewModel::calculateTempCacheBytes,
                    onClearTempCache = viewModel::clearTempCache,
                    onShareApp = viewModel::shareAppWithFriends,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingVideoIntent(intent)
    }

    private fun handleIncomingVideoIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            if (!uris.isNullOrEmpty()) {
                viewModel.enqueueBatchVideos(uris)
            }
            return
        }
        val incomingUri: Uri? = when (intent.action) {
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
        if (incomingUri != null) {
            viewModel.handleIncomingExternalUri(incomingUri)
        }
    }
}
