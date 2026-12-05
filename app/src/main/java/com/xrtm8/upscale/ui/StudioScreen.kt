package com.xrtm8.upscale.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Grain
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xrtm8.upscale.engine.LiveShaderParams
import com.xrtm8.upscale.engine.RecentExportItem
import com.xrtm8.upscale.model.CustomPreset
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportState
import com.xrtm8.upscale.model.FramingMode
import com.xrtm8.upscale.model.OutputResolution
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.ui.components.BatchQueueBottomSheet
import com.xrtm8.upscale.ui.components.ExportStatusStrip
import com.xrtm8.upscale.ui.components.RecentExportsBottomSheet
import com.xrtm8.upscale.ui.components.StudioConsoleDrawer
import com.xrtm8.upscale.ui.components.StudioDock
import com.xrtm8.upscale.ui.components.TopStudioBar
import com.xrtm8.upscale.ui.components.VideoPreviewStage
import com.xrtm8.upscale.ui.home.UpscaleHomeScreen
import com.xrtm8.upscale.ui.theme.LocalStudioPalette
import com.xrtm8.upscale.ui.theme.StudioColors
import java.util.concurrent.atomic.AtomicReference

@Composable
fun StudioScreen(
    state: StudioUiState,
    shaderParamsRef: AtomicReference<LiveShaderParams>,
    onNavigateHome: () -> Unit,
    onNavigateStudio: () -> Unit,
    onPickVideo: () -> Unit,
    onImportAthar: () -> Unit,
    onPickAudioTrack: () -> Unit,
    onClearAudioTrack: () -> Unit,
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
    onRemoveBatchItem: (String) -> Unit,
    onClearDoneBatch: () -> Unit,
    onRetryFailedBatch: () -> Unit,
    onStartBatchExport: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onOpenOutput: () -> Unit,
    onShareOutput: () -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
    onImportRecent: (RecentExportItem) -> Unit,
    onDeleteRecent: (RecentExportItem) -> Unit,
    onRefreshRecents: () -> Unit,
    onDismissError: () -> Unit,
    onCheckUpdate: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
) {
    val strings = stringsFor(state.language)
    val layoutDirection = if (state.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val palette = LocalStudioPalette.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var captureFrameAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isCleanPreviewMode by remember { mutableStateOf(false) }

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
                onSelectFormat = { fmt -> onUpdateOptions { it.copy(postFormat = fmt) } },
                onResumeActive = onNavigateStudio,
                onOpenBatch = { onOpenSheet(StudioSheet.BATCH) },
                onImportAthar = onImportAthar,
                onToggleTheme = onToggleTheme,
                onToggleLanguage = onToggleLanguage,
                onCheckUpdate = onCheckUpdate,
                onStartUpdateDownload = onStartUpdateDownload,
                onInstallUpdate = onInstallUpdate,
                onDismissUpdateBanner = onDismissUpdateBanner,
                onOpenRecent = onOpenRecent,
                onShareRecent = onShareRecent,
                onImportRecent = onImportRecent,
                onDeleteRecent = onDeleteRecent,
            )
        } else {
            BackHandler {
                when {
                    isCleanPreviewMode -> isCleanPreviewMode = false
                    state.isDrawerOpen -> onCloseDrawer()
                    else -> onNavigateHome()
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas)
                        .safeDrawingPadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .animateContentSize(),
                    ) {
                        AnimatedVisibility(visible = !isCleanPreviewMode) {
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
                            )
                        }

                        // Center Video Preview Stage (Clean, generous canvas)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.source != null && !isCleanPreviewMode) {
                                val meta = state.activePreviewMetadata
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = meta?.name?.let { "\u2066$it\u2069" } ?: strings.noVideoLoaded,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val (outW, outH) = state.targetDimensions()
                                    val fmtTxt = if (state.options.postFormat == PostFormat.ORIGINAL && meta != null) {
                                        "${meta.displayWidth}:${meta.displayHeight}"
                                    } else {
                                        state.options.postFormat.aspectLabel
                                    }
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
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )

                            if (state.source != null && !isCleanPreviewMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        if (!state.showResultPreview) {
                                            MiniChipButton(
                                                icon = Icons.Rounded.Compare,
                                                label = strings.compare,
                                                active = state.splitCompareEnabled,
                                                onClick = onToggleSplitCompare,
                                            )
                                            MiniChipButton(
                                                icon = Icons.Rounded.Grain,
                                                label = strings.simulateCompression,
                                                active = state.simulateCompression,
                                                onClick = onToggleSimulateCompression,
                                            )
                                            MiniChipButton(
                                                icon = Icons.Rounded.CropFree,
                                                label = strings.safeZones,
                                                active = state.showSafeZones,
                                                onClick = onToggleSafeZones,
                                            )
                                        }
                                        MiniChipButton(
                                            icon = Icons.Rounded.ZoomIn,
                                            label = if (state.previewZoom > 1.05f) "\u2066%.1fx\u2069".format(state.previewZoom) else strings.zoom,
                                            active = state.previewZoom > 1.05f,
                                            onClick = onToggleZoom,
                                        )
                                        if (captureFrameAction != null) {
                                            MiniChipButton(
                                                icon = Icons.Rounded.PhotoCamera,
                                                label = strings.saveFrame,
                                                active = false,
                                                onClick = { captureFrameAction?.invoke() },
                                            )
                                        }
                                    }

                                    if (state.completedOutput != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniChipButton(
                                                icon = null,
                                                label = strings.original,
                                                active = !state.showResultPreview,
                                                onClick = { onSetShowResult(false) },
                                            )
                                            MiniChipButton(
                                                icon = null,
                                                label = strings.result,
                                                active = state.showResultPreview,
                                                onClick = { onSetShowResult(true) },
                                            )
                                        }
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
                                Text(
                                    text = if (ok) strings.snapshotSaved else strings.snapshotFailed,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) palette.success else palette.danger,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                                )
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

                            // Athar-matched Console Drawer (swaps cleanly with StudioDock)
                            AnimatedVisibility(
                                visible = state.isDrawerOpen,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                StudioConsoleDrawer(
                                    selectedTab = state.activeDockTab,
                                    options = state.options,
                                    source = state.source,
                                    capabilities = state.capabilities,
                                    plan = state.currentPlan(),
                                    customPresets = state.customPresets,
                                    strings = strings,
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
                                    onClosePanel = onCloseDrawer,
                                )
                            }

                            AnimatedVisibility(
                                visible = !state.isDrawerOpen,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                StudioDock(
                                    selectedTab = state.activeDockTab,
                                    isPanelExpanded = state.isDrawerOpen,
                                    enabled = !state.isLocked,
                                    strings = strings,
                                    onTabSelected = onSelectDockTab,
                                )
                            }
                        }
                    }

                    // Athar-matched PreviewReturnButton in Clean Preview Mode
                    if (isCleanPreviewMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.glass)
                                .border(0.5.dp, palette.border, RoundedCornerShape(14.dp))
                                .clickable { isCleanPreviewMode = false }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = strings.close,
                                tint = palette.accentInk,
                                modifier = Modifier.size(18.dp),
                            )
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
                strings = strings,
                onAddVideos = onPickBatchVideos,
                onRemoveItem = onRemoveBatchItem,
                onClearDone = onClearDoneBatch,
                onRetryFailed = onRetryFailedBatch,
                onStartBatch = onStartBatchExport,
                onDismiss = onCloseSheet,
            )
            StudioSheet.NONE -> {}
        }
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
