package com.xrtm8.atharmotion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalAmoledWhite
import com.xrtm8.atharmotion.ui.theme.StudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentExportsBottomSheet(
    items: List<RecentExportItem>,
    strings: StudioStrings,
    onOpen: (RecentExportItem) -> Unit,
    onShare: (RecentExportItem) -> Unit,
    onImport: (RecentExportItem) -> Unit,
    onDelete: (RecentExportItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val isAmoledWhite = LocalAmoledWhite.current
    val sheetBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val itemBg = StudioColors.StudioSurfaceElevated.let { if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else it }
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val borderColor = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = primaryText,
        scrimColor = Color(0x99000000),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(strings.exportsHistory, style = MaterialTheme.typography.titleMedium)

            if (items.isEmpty()) {
                Text(
                    text = strings.noRecentExports,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(itemBg)
                            .border(0.5.dp, borderColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "\u2066${item.width}×${item.height} · ${formatMs(item.durationMs)} · ${formatSizeMb(item.sizeBytes)}\u2069",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { onImport(item) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = strings.useAsInput,
                                    tint = secondaryText,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            IconButton(onClick = { onOpen(item) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = strings.openInGallery,
                                    tint = primaryText,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            IconButton(onClick = { onShare(item) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = strings.shareVideo,
                                    tint = accentText,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.deleteExport,
                                    tint = StudioColors.Danger,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentFill,
                    contentColor = com.xrtm8.atharmotion.ui.theme.LocalStudioPalette.current.onAccent,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Text(strings.close, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val isAmoledWhite = LocalAmoledWhite.current
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark
    val bg = when {
        !enabled -> if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioBackground
        selected -> StudioColors.BurgundyMuted
        else -> if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else StudioColors.StudioSurfaceElevated
    }
    val borderColor = when {
        !enabled -> if (isAmoledWhite) StudioColors.WhiteBorderSubtle else StudioColors.StudioBorder
        selected -> accentFill
        else -> if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    }
    val textColor = when {
        !enabled -> if (isAmoledWhite) StudioColors.DarkTextSubtle else StudioColors.SubtleGray
        selected -> if (isAmoledWhite) accentText else StudioColors.PureWhite
        else -> if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (selected) 1.dp else 0.5.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchQueueBottomSheet(
    items: List<BatchQueueItem>,
    isBatchRunning: Boolean,
    hasCurrentVideo: Boolean,
    strings: StudioStrings,
    onAddVideos: () -> Unit,
    onAddCurrentVideo: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onCycleItemFormat: (String) -> Unit,
    onClearDone: () -> Unit,
    onRetryFailed: () -> Unit,
    onStartBatch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isAmoledWhite = LocalAmoledWhite.current
    val sheetBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val itemBg = if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else StudioColors.StudioSurfaceElevated
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val borderColor = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark

    val hasFailedOrCancelled = items.any {
        it.status == BatchItemStatus.FAILED || it.status == BatchItemStatus.CANCELLED
    }
    val hasTerminal = items.any {
        it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED || it.status == BatchItemStatus.CANCELLED
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = primaryText,
        scrimColor = Color(0x99000000),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.close,
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(strings.batchQueue, style = MaterialTheme.typography.titleMedium)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    if (hasFailedOrCancelled && !isBatchRunning) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(itemBg)
                                .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable(onClick = onRetryFailed)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(strings.retryFailed, style = MaterialTheme.typography.labelSmall, color = accentText, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (hasTerminal) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(itemBg)
                                .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable(enabled = !isBatchRunning, onClick = onClearDone)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(strings.clearDone, style = MaterialTheme.typography.labelSmall, color = secondaryText)
                        }
                    }
                    if (hasCurrentVideo && !isBatchRunning) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(itemBg)
                                .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable(onClick = onAddCurrentVideo)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (strings.isArabic) "+ الحالي" else "+ Current",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentText,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.BurgundyMuted)
                            .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                            .clickable(enabled = !isBatchRunning, onClick = onAddVideos)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(strings.addVideos, style = MaterialTheme.typography.labelSmall, color = accentText, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (items.isEmpty()) {
                Text(
                    text = strings.batchEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                items.forEach { item ->
                    val statusLabel = when (item.status) {
                        BatchItemStatus.QUEUED -> strings.batchQueued
                        BatchItemStatus.RUNNING -> strings.batchRunning
                        BatchItemStatus.COMPLETED -> strings.batchCompleted
                        BatchItemStatus.FAILED -> strings.batchFailed
                        BatchItemStatus.CANCELLED -> strings.exportCancelled
                    }
                    val statusColor = when (item.status) {
                        BatchItemStatus.COMPLETED -> StudioColors.Success
                        BatchItemStatus.FAILED -> StudioColors.Danger
                        BatchItemStatus.RUNNING -> accentText
                        else -> secondaryText
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(itemBg)
                            .border(0.5.dp, borderColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.metadata.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sizeInfo = if (item.outputSizeBytes > 0L) {
                                "${formatSizeMb(item.metadata.sizeBytes)} → ${formatSizeMb(item.outputSizeBytes)}"
                            } else {
                                formatSizeMb(item.metadata.sizeBytes)
                            }
                            Text(
                                text = "\u2066${item.metadata.displayWidth}×${item.metadata.displayHeight} · $sizeInfo\u2069 · $statusLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                            )
                            val errText = item.error?.let { strings.formatError(it) } ?: item.errorMessage
                            if (item.status == BatchItemStatus.FAILED && !errText.isNullOrBlank()) {
                                Text(
                                    text = errText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.Danger,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!isBatchRunning && item.status == BatchItemStatus.QUEUED) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.BurgundyMuted)
                                    .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                    .clickable { onCycleItemFormat(item.id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = item.postFormatOverride?.aspectLabel ?: if (strings.isArabic) "تلقائي" else "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentText,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (!isBatchRunning && item.status != BatchItemStatus.RUNNING) {
                            IconButton(
                                onClick = { onRemoveItem(item.id) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.close,
                                    tint = secondaryText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (items.any { it.status == BatchItemStatus.QUEUED }) {
                Button(
                    onClick = onStartBatch,
                    enabled = !isBatchRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentFill,
                        contentColor = com.xrtm8.atharmotion.ui.theme.LocalStudioPalette.current.onAccent,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text(strings.startBatch, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
