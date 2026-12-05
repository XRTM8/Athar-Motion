package com.xrtm8.atharmotion.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xrtm8.atharmotion.engine.LiveShaderParams
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportState
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.ui.components.BatchQueueBottomSheet
import com.xrtm8.atharmotion.ui.components.ExportStatusStrip
import com.xrtm8.atharmotion.ui.components.LocalSliderDragStateCallback
import com.xrtm8.atharmotion.ui.components.RecentExportsBottomSheet
import com.xrtm8.atharmotion.ui.components.SettingsInfoSheet
import com.xrtm8.atharmotion.ui.components.StudioConsoleDrawer
import com.xrtm8.atharmotion.ui.components.StudioDock
import com.xrtm8.atharmotion.ui.components.TopStudioBar
import com.xrtm8.atharmotion.ui.components.VideoPreviewStage
import com.xrtm8.atharmotion.ui.home.UpscaleHomeScreen
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors
import java.util.concurrent.atomic.AtomicReference

@Composable
fun StudioScreen(
    state: StudioUiState,
    shaderParamsRef: AtomicReference<LiveShaderParams>,
    onNavigateHome: () -> Unit,
    onNavigateStudio: () -> Unit,
    onPickVideo: () -> Unit,
    onPickImage: () -> Unit = {},
    onSetImageDurationMs: (Long) -> Unit = {},
    onImportAthar: () -> Unit,
    onExportAthar: () -> Unit,
    onPickAudioTrack: () -> Unit,
    onClearAudioTrack: () -> Unit,
    onAddExtraClip: () -> Unit = {},
    onRemoveExtraClip: (Int) -> Unit = {},
    onSendToAtharStudio: () -> Unit = {},
    onDetachAtharOverlay: () -> Unit = {},
    onSendSnapshotToAtharStudio: () -> Unit = {},
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectDockTab: (Int) -> Unit,
    onCloseDrawer: () -> Unit,
    onOpenSheet: (StudioSheet) -> Unit,
    onCloseSheet: () -> Unit,
    onToggleSplitCompare: () -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldCompareOriginal: (Boolean) -> Unit,
    onToggleSimulateCompression: () -> Unit,
    onApplySuggestedPreset: () -> Unit,
    onDismissSuggestedPreset: () -> Unit,
    onToggleSafeZones: () -> Unit,
    onToggleZoom: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onRotateFrame: () -> Unit,
    onSetShowResult: (Boolean) -> Unit,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onApplyPreset: (EnhancementPreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onResetFilters: () -> Unit,
    onSaveSnapshot: (Bitmap) -> Unit,
    onSnapshotFailed: () -> Unit,
    onStartExport: () -> Unit,
    onStartFullExportAfterSample: () -> Unit,
    onExportBundle: () -> Unit,
    onCancelExport: () -> Unit,
    onPickBatchVideos: () -> Unit,
    onAddCurrentVideoToBatch: () -> Unit,
    onRemoveBatchItem: (String) -> Unit,
    onCycleBatchItemFormat: (String) -> Unit,
    onClearDoneBatch: () -> Unit,
    onRetryFailedBatch: () -> Unit,
    onStartBatchExport: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectTextLayer: (String?) -> Unit,
    onMoveTextLayer: (String, Float, Float) -> Unit,
    onImportFont: () -> Unit,
    onFastPreviewChange: (Boolean) -> Unit,
    onSeekPreview: (Long) -> Unit,
    onOpenOutput: () -> Unit,
    onShareOutput: () -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
    onImportRecent: (RecentExportItem) -> Unit,
    onDeleteRecent: (RecentExportItem) -> Unit,
    onOpenSavedProject: (SavedProjectEntry) -> Unit = {},
    onRenameSavedProject: (String, String) -> Unit = { _, _ -> },
    onDuplicateSavedProject: (String) -> Unit = {},
    onDeleteSavedProject: (String) -> Unit = {},
    onRefreshRecents: () -> Unit,
    onDismissError: () -> Unit,
    onCheckUpdate: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onCalculateTempCacheBytes: () -> Long,
    onClearTempCache: () -> Long,
    onShareApp: () -> Unit,
) {
    val strings = stringsFor(state.language)
    val layoutDirection = if (state.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val palette = LocalStudioPalette.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var captureFrameAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isCleanPreviewMode by remember { mutableStateOf(false) }
    var showLayersDialog by remember { mutableStateOf(false) }

    DisposableEffect(state.isExportRunning, view) {
        view.keepScreenOn = state.isExportRunning
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshRecents()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        AnimatedContent(
            targetState = state.currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_nav",
        ) { screen ->
        if (screen == AppScreen.HOME) {
            UpscaleHomeScreen(
                state = state,
                strings = strings,
                onPickVideo = onPickVideo,
                onPickImage = onPickImage,
                onSelectFormat = { fmt -> onUpdateOptions { it.copy(postFormat = fmt) } },
                onResumeActive = onNavigateStudio,
                onOpenBatch = { onOpenSheet(StudioSheet.BATCH) },
                onImportAthar = onImportAthar,
                onToggleTheme = onToggleTheme,
                onOpenSettings = { onOpenSheet(StudioSheet.SETTINGS) },
                onStartUpdateDownload = onStartUpdateDownload,
                onInstallUpdate = onInstallUpdate,
                onDismissUpdateBanner = onDismissUpdateBanner,
                onOpenRecent = onOpenRecent,
                onShareRecent = onShareRecent,
                onImportRecent = onImportRecent,
                onDeleteRecent = onDeleteRecent,
                onOpenSavedProject = onOpenSavedProject,
                onRenameSavedProject = onRenameSavedProject,
                onDuplicateSavedProject = onDuplicateSavedProject,
                onDeleteSavedProject = onDeleteSavedProject,
                onDismissError = onDismissError,
            )
        } else {
            BackHandler {
                when {
                    isCleanPreviewMode -> isCleanPreviewMode = false
                    state.isDrawerOpen -> onCloseDrawer()
                    else -> onNavigateHome()
                }
            }

            CompositionLocalProvider(
                LocalSliderDragStateCallback provides onFastPreviewChange,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas)
                        .safeDrawingPadding(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        AnimatedVisibility(visible = !isCleanPreviewMode) {
                            Column {
                                TopStudioBar(
                                    hasVideo = state.source != null,
                                    isLocked = state.isLocked,
                                    hasBatchItems = state.batchQueue.isNotEmpty(),
                                    strings = strings,
                                    onBackToHome = onNavigateHome,
                                    onPickVideo = onPickVideo,
                                    onOpenBatch = { onOpenSheet(StudioSheet.BATCH) },
                                    onToggleTheme = onToggleTheme,
                                    onToggleCleanPreview = { isCleanPreviewMode = true },
                                    onExportClick = onStartExport,
                                    canUndo = state.canUndo,
                                    canRedo = state.canRedo,
                                    showSafeZones = state.showSafeZones,
                                    onUndo = onUndo,
                                    onRedo = onRedo,
                                    onToggleSafeZones = onToggleSafeZones,
                                )
                                if (state.source != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 2.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(palette.glass)
                                            .border(0.5.dp, palette.border, RoundedCornerShape(16.dp))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(palette.accentFill)
                                                    .clickable(enabled = !state.isLocked) {
                                                        onSelectDockTab(1)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text(
                                                    text = if (strings.isArabic) "+ نص" else "+ Text",
                                                    color = StudioColors.PureWhite,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            if (state.options.textLayers.isNotEmpty()) {
                                                val activeIdx = state.options.textLayers.indexOfFirst { it.id == state.selectedTextLayerId }
                                                    .let { if (it >= 0) it + 1 else 1 }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(palette.surface)
                                                        .border(0.75.dp, palette.borderActive, RoundedCornerShape(10.dp))
                                                        .clickable(enabled = !state.isLocked) {
                                                            onSelectDockTab(1)
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                                ) {
                                                    Text(
                                                        text = if (strings.isArabic) "نص $activeIdx" else "Text $activeIdx",
                                                        color = palette.textPrimary,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (state.options.textLayers.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { showLayersDialog = true },
                                                    enabled = !state.isLocked,
                                                    modifier = Modifier.size(28.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.FormatListBulleted,
                                                        contentDescription = if (strings.isArabic) "إدارة الطبقات" else "Manage Layers",
                                                        tint = palette.accentInk,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onOpenSheet(StudioSheet.BATCH) },
                                                enabled = !state.isLocked,
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Layers,
                                                    contentDescription = strings.batchQueue,
                                                    tint = if (state.batchQueue.isNotEmpty()) palette.accentInk else palette.textSecondary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = onPickVideo,
                                                enabled = !state.isLocked,
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = strings.replaceVideo,
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Center Video Preview Stage (Clean, generous canvas)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isCleanPreviewMode) 12.dp else 14.dp,
                                    vertical = if (isCleanPreviewMode) 10.dp else 4.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.source != null && !isCleanPreviewMode) {
                                val meta = state.activePreviewMetadata
                                val (outW, outH) = state.targetDimensions()
                                val fmtTxt = if (state.options.postFormat == PostFormat.ORIGINAL && meta != null) {
                                    "${meta.displayWidth}:${meta.displayHeight}"
                                } else {
                                    state.options.postFormat.aspectLabel
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "\u2066$fmtTxt · $outW×$outH\u2069",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surface)
                                            .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                    val fpsVal = state.options.targetFps.fps ?: meta?.frameRate?.toInt() ?: 30
                                    Text(
                                        text = "\u2066${fpsVal}fps\u2069",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }

                            VideoPreviewStage(
                                previewUri = state.activePreviewUri,
                                metadata = state.source,
                                options = state.options,
                                shaderParamsRef = shaderParamsRef,
                                splitCompareEnabled = state.splitCompareEnabled,
                                splitPosition = state.splitPosition,
                                isHoldComparingOriginal = state.isHoldComparingOriginal,
                                showSafeZones = state.showSafeZones,
                                previewZoom = state.previewZoom,
                                showResultPreview = state.showResultPreview,
                                isLocked = state.isLocked,
                                seekRequest = state.seekRequest,
                                recentExport = state.recentExport,
                                strings = strings,
                                onPickVideo = onPickVideo,
                                onSelectQuickFormat = { format ->
                                    onUpdateOptions { it.copy(postFormat = format) }
                                },
                                onSplitPositionChange = onSplitPositionChange,
                                onHoldCompareOriginal = onHoldCompareOriginal,
                                onCropOffsetChange = { ox, oy ->
                                    onUpdateOptions { it.copy(cropOffsetX = ox, cropOffsetY = oy) }
                                },
                                onZoomChange = onZoomChange,
                                onOpenRecent = onOpenRecent,
                                onShareRecent = onShareRecent,
                                onCaptureActionReady = { action -> captureFrameAction = action },
                                onSaveSnapshot = onSaveSnapshot,
                                onSnapshotFailed = onSnapshotFailed,
                                selectedTextLayerId = state.selectedTextLayerId,
                                onSelectTextLayer = onSelectTextLayer,
                                onMoveTextLayer = onMoveTextLayer,
                                onDoubleTapTextLayer = { id ->
                                    onSelectTextLayer(id)
                                    onSelectDockTab(1)
                                },
                                onTapStage = {
                                    when {
                                        isCleanPreviewMode -> isCleanPreviewMode = false
                                        state.isDrawerOpen -> onCloseDrawer()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )

                            if (state.source != null && !isCleanPreviewMode && !state.isDrawerOpen) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!state.showResultPreview) {
                                        CompactQuickToolButton(
                                            icon = Icons.Rounded.Compare,
                                            label = strings.compare,
                                            active = state.splitCompareEnabled,
                                            onClick = onToggleSplitCompare,
                                            modifier = Modifier.weight(1f),
                                        )
                                        CompactQuickToolButton(
                                            icon = Icons.Rounded.Grain,
                                            label = if (strings.isArabic) "ضغط" else "Codec",
                                            active = state.simulateCompression,
                                            onClick = onToggleSimulateCompression,
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else if (state.completedOutput != null) {
                                        MiniChipButton(
                                            icon = null,
                                            label = strings.original,
                                            active = false,
                                            onClick = { onSetShowResult(false) },
                                        )
                                        MiniChipButton(
                                            icon = null,
                                            label = strings.result,
                                            active = true,
                                            onClick = { onSetShowResult(true) },
                                        )
                                    }
                                    CompactQuickToolButton(
                                        icon = Icons.Rounded.ZoomIn,
                                        label = if (state.previewZoom > 1.05f) "\u2066${java.util.Locale.US.let { l -> "%.1fx".format(l, state.previewZoom) }}\u2069" else strings.zoom,
                                        active = state.previewZoom > 1.05f,
                                        onClick = onToggleZoom,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (captureFrameAction != null && (state.showResultPreview || state.completedOutput == null)) {
                                        CompactQuickToolButton(
                                            icon = Icons.Rounded.PhotoCamera,
                                            label = if (strings.isArabic) "لقطة" else "Frame",
                                            active = false,
                                            onClick = { captureFrameAction?.invoke() },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (!state.showResultPreview && state.completedOutput != null) {
                                        CompactQuickToolButton(
                                            icon = Icons.Default.VisibilityOff,
                                            label = strings.result,
                                            active = false,
                                            onClick = { onSetShowResult(true) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                val suggestion = state.suggestedPreset
                                if (!state.isDrawerOpen && suggestion != null && !state.showResultPreview && state.exportState is ExportState.Idle) {
                                    val suggestionText = when (suggestion) {
                                        EnhancementPreset.LOW_LIGHT -> strings.suggestLowLight
                                        EnhancementPreset.SOCIAL_POP -> strings.suggestSocialPop
                                        else -> null
                                    }
                                    if (suggestionText != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(palette.accentSoft)
                                                .border(0.5.dp, palette.borderActive, RoundedCornerShape(10.dp))
                                                .clickable(onClick = onApplySuggestedPreset)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = suggestionText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accentInk,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = strings.close,
                                                tint = palette.textSecondary,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable(onClick = onDismissSuggestedPreset),
                                            )
                                        }
                                    }
                                } else if (!state.isDrawerOpen && !state.showResultPreview && state.exportState is ExportState.Idle) {
                                    val srcShort = minOf(state.source.displayWidth, state.source.displayHeight)
                                    val isLandscapeSrc = state.source.displayWidth > state.source.displayHeight
                                    val hintText = when {
                                        isLandscapeSrc && state.options.postFormat == PostFormat.REEL && state.options.framing == FramingMode.CONTAIN ->
                                            strings.recommendCoverHint
                                        srcShort < 1080 && state.options.resolution == OutputResolution.FHD_1080P ->
                                            strings.recommendUpscaleHint
                                        else -> null
                                    }
                                    if (hintText != null) {
                                        Text(
                                            text = hintText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accentInk,
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        )
                                    }
                                }
                            }
                        }

                        if (!isCleanPreviewMode) {
                            AnimatedVisibility(
                                visible = state.snapshotStatus != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                val ok = state.snapshotStatus == SnapshotStatus.SAVED
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (ok) strings.snapshotSaved else strings.snapshotFailed,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ok) palette.success else palette.danger,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (ok && state.lastSnapshotUri != null) {
                                        Text(
                                            text = if (strings.isArabic) "تصميم في أثر استوديو" else "Design in Athar Studio",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accentInk,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.accentSoft)
                                                .clickable(onClick = onSendSnapshotToAtharStudio)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }

                            ExportStatusStrip(
                                exportState = state.exportState,
                                source = state.source,
                                strings = strings,
                                onCancel = onCancelExport,
                                onOpen = onOpenOutput,
                                onShare = onShareOutput,
                                onExportFull = onStartFullExportAfterSample,
                            )

                            AnimatedVisibility(visible = state.error != null) {
                                state.error?.let { err ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.errorContainer)
                                            .border(0.5.dp, palette.danger.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = strings.formatError(err),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.PureWhite,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = onDismissError, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = StudioColors.PureWhite, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = !isCleanPreviewMode && state.isDrawerOpen,
                                enter = fadeIn() + slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = 0.86f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ) { it / 2 },
                                exit = fadeOut() + slideOutVertically { it / 2 },
                            ) {
                                val memoizedPlan = remember(state.source, state.options, state.capabilities) {
                                    state.currentPlan()
                                }
                                StudioConsoleDrawer(
                                    selectedTab = state.activeDockTab,
                                    options = state.options,
                                    source = state.source,
                                    capabilities = state.capabilities,
                                    plan = memoizedPlan,
                                    customPresets = state.customPresets,
                                    selectedTextLayerId = state.selectedTextLayerId,
                                    canUndo = state.canUndo,
                                    canRedo = state.canRedo,
                                    strings = strings,
                                    onSelectTextLayer = onSelectTextLayer,
                                    onImportFont = onImportFont,
                                    onExportAthar = onExportAthar,
                                    onUndo = onUndo,
                                    onRedo = onRedo,
                                    onUpdateOptions = onUpdateOptions,
                                    onApplyPreset = onApplyPreset,
                                    onApplyCustomPreset = onApplyCustomPreset,
                                    onSaveCustomPreset = onSaveCustomPreset,
                                    onDeleteCustomPreset = onDeleteCustomPreset,
                                    onResetFilters = onResetFilters,
                                    onPickAudioTrack = onPickAudioTrack,
                                    onClearAudioTrack = onClearAudioTrack,
                                    onRotateFrame = onRotateFrame,
                                    onExportBundle = onExportBundle,
                                    onSeekPreview = onSeekPreview,
                                    onSetImageDurationMs = onSetImageDurationMs,
                                    onAddExtraClip = onAddExtraClip,
                                    onRemoveExtraClip = onRemoveExtraClip,
                                    onSendToAtharStudio = onSendToAtharStudio,
                                    onDetachAtharOverlay = onDetachAtharOverlay,
                                    onClosePanel = onCloseDrawer,
                                )
                            }

                            val activeBadges = remember(state.options, state.source) {
                                buildSet {
                                    if (state.options.preset != EnhancementPreset.NATURAL || state.options.atharOverlayPath != null) add(0)
                                    if (state.options.textLayers.isNotEmpty()) add(1)
                                    val isTrimmed = state.options.trimStartMs > 0L ||
                                        (state.source != null && state.options.trimEndMs != null && state.options.trimEndMs < state.source.durationMs)
                                    if (state.options.addedAudioUriString != null || state.options.muteAudio || isTrimmed) add(2)
                                    if (state.options.rotationDegrees != 0 ||
                                        state.options.flipHorizontal ||
                                        kotlin.math.abs(state.options.playbackSpeed - 1f) > 0.01f ||
                                        state.options.gradientScrimStrength > 0.01f ||
                                        state.options.cinemaMaskMode != com.xrtm8.atharmotion.model.CinemaMaskMode.NONE ||
                                        state.options.resolution != OutputResolution.FHD_1080P ||
                                        state.options.codec != com.xrtm8.atharmotion.model.VideoCodecChoice.H264 ||
                                        state.options.targetFps != com.xrtm8.atharmotion.model.TargetFps.SOURCE ||
                                        state.options.kenBurnsMode != com.xrtm8.atharmotion.model.KenBurnsMode.NONE ||
                                        state.options.atmosphereMask != com.xrtm8.atharmotion.model.AtmosphereMask.NONE ||
                                        state.options.proceduralPattern != com.xrtm8.atharmotion.model.ProceduralPattern.NONE ||
                                        state.options.keepHdr
                                    ) add(3)
                                }
                            }
                            StudioDock(
                                selectedTab = state.activeDockTab,
                                isPanelExpanded = state.isDrawerOpen,
                                enabled = !state.isLocked,
                                strings = strings,
                                onTabSelected = onSelectDockTab,
                                activeBadges = activeBadges,
                            )
                        }
                    }

                    if (showLayersDialog) {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { showLayersDialog = false },
                            containerColor = palette.surface,
                            title = {
                                Text(
                                    text = if (strings.isArabic) "إدارة طبقات النص" else "Text Layers",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.options.textLayers.forEachIndexed { idx, layer ->
                                        val isSel = layer.id == state.selectedTextLayerId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSel) palette.accentSoft else palette.elevated)
                                                .border(0.75.dp, if (isSel) palette.accentFill else palette.border, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    onSelectTextLayer(layer.id)
                                                    onSelectDockTab(1)
                                                    showLayersDialog = false
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${layer.text.lineSequence().firstOrNull().orEmpty().take(18)}",
                                                color = palette.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                IconButton(
                                                    onClick = {
                                                        val copyLayer = layer.copy(
                                                            id = java.util.UUID.randomUUID().toString(),
                                                            normY = (layer.normY + 0.08f).coerceAtMost(0.9f),
                                                        )
                                                        onUpdateOptions { it.copy(textLayers = it.textLayers + copyLayer) }
                                                        onSelectTextLayer(copyLayer.id)
                                                    },
                                                    modifier = Modifier.size(28.dp),
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        onUpdateOptions { opts ->
                                                            opts.copy(textLayers = opts.textLayers.filterNot { it.id == layer.id })
                                                        }
                                                    },
                                                    modifier = Modifier.size(28.dp),
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = { showLayersDialog = false }) {
                                    Text(strings.close, color = palette.accentInk, fontWeight = FontWeight.Bold)
                                }
                            },
                        )
                    }

                    // Clean Preview Mode: unmistakable top-center pill to restore studio controls
                    if (isCleanPreviewMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.surface.copy(alpha = 0.92f))
                                .border(0.75.dp, palette.borderActive, RoundedCornerShape(20.dp))
                                .clickable { isCleanPreviewMode = false }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = strings.close,
                                tint = palette.accentInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (strings.isArabic) "إظهار الأدوات" else "Show Controls",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    when (state.activeSheet) {
        StudioSheet.EXPORTS -> RecentExportsBottomSheet(
            items = state.recentExports,
            strings = strings,
            onOpen = onOpenRecent,
            onShare = onShareRecent,
            onImport = onImportRecent,
            onDelete = onDeleteRecent,
            onDismiss = onCloseSheet,
        )
        StudioSheet.BATCH -> BatchQueueBottomSheet(
            items = state.batchQueue,
            isBatchRunning = state.isBatchRunning,
            hasCurrentVideo = state.source != null,
            strings = strings,
            onAddVideos = onPickBatchVideos,
            onAddCurrentVideo = onAddCurrentVideoToBatch,
            onRemoveItem = onRemoveBatchItem,
            onCycleItemFormat = onCycleBatchItemFormat,
            onClearDone = onClearDoneBatch,
            onRetryFailed = onRetryFailedBatch,
            onStartBatch = onStartBatchExport,
            onDismiss = onCloseSheet,
        )
        StudioSheet.SETTINGS -> SettingsInfoSheet(
            language = state.language,
            options = state.options,
            onCalculateCacheBytes = onCalculateTempCacheBytes,
            strings = strings,
            onToggleLanguage = onToggleLanguage,
            onUpdateOptions = onUpdateOptions,
            onClearCache = onClearTempCache,
            onCheckUpdate = onCheckUpdate,
            onShareApp = onShareApp,
            onDismiss = onCloseSheet,
        )
        StudioSheet.NONE -> {}
    }
    }
}

@Composable
private fun CompactQuickToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) palette.accentSoft else palette.surface)
            .border(0.5.dp, if (active) palette.borderActive else palette.border, RoundedCornerShape(10.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 4.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.accentInk else palette.textSecondary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = if (active) palette.accentInk else palette.textPrimary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniChipButton(
    icon: ImageVector?,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current
    val bg = when {
        active -> palette.accentSoft
        else -> palette.surface
    }
    val border = when {
        active -> palette.accentFill
        else -> palette.border
    }
    val textColor = when {
        active -> if (palette.isLight) palette.accentInk else StudioColors.PureWhite
        else -> palette.textSecondary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (active) 0.8.dp else 0.5.dp, border, RoundedCornerShape(10.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) palette.accentInk else textColor,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
