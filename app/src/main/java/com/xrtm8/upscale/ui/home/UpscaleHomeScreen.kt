package com.xrtm8.upscale.ui.home

import android.app.Activity
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.xrtm8.upscale.BuildConfig
import com.xrtm8.upscale.engine.RecentExportItem
import com.xrtm8.upscale.model.AppLanguage
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.ui.StudioStrings
import com.xrtm8.upscale.ui.StudioUiState
import com.xrtm8.upscale.ui.components.UpdateNoticeStrip
import com.xrtm8.upscale.ui.components.formatMs
import com.xrtm8.upscale.ui.components.formatSizeMb
import com.xrtm8.upscale.ui.theme.LocalStudioPalette
import com.xrtm8.upscale.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 100% Athar-matched Home Screen:
 * HomeHeader -> GentleUpdateBanner -> HomeHeroCard -> HomeActionCards -> Recovery -> RecentProjects.
 */
@Composable
fun UpscaleHomeScreen(
    state: StudioUiState,
    strings: StudioStrings,
    onPickVideo: () -> Unit,
    onSelectFormat: (PostFormat) -> Unit,
    onResumeActive: () -> Unit,
    onOpenBatch: () -> Unit,
    onImportAthar: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCheckUpdate: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
    onImportRecent: (RecentExportItem) -> Unit,
    onDeleteRecent: (RecentExportItem) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current
    val layoutDirection = if (state.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = now
            val msg = if (strings.isArabic) "اضغط مرة أخرى للخروج" else "Press back again to exit"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
                .safeDrawingPadding()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Update Notice Banner
            item {
                AnimatedVisibility(visible = state.updateBannerVisible) {
                    UpdateNoticeStrip(
                        status = state.updateStatus,
                        strings = strings,
                        onDownload = onStartUpdateDownload,
                        onInstall = onInstallUpdate,
                        onDismiss = onDismissUpdateBanner,
                    )
                }
            }

            // 2. Athar-Matched HomeHeader
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "UPSCALE",
                                color = palette.textPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            )
                            Text(
                                text = "\u2066v${BuildConfig.VERSION_NAME}\u2069",
                                color = palette.accentInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentSoft)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCheckUpdate()
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = strings.studioTitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(if (palette.isLight) StudioColors.WhiteSurfaceElevated else palette.surface)
                                .border(0.75.dp, palette.border, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleLanguage()
                                }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (state.language == AppLanguage.AR) "EN" else "عربي",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (palette.isLight) StudioColors.WhiteSurfaceElevated else palette.surface)
                                .border(0.75.dp, palette.border, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleTheme()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (palette.isLight) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = strings.toggleTheme,
                                tint = if (palette.isLight) palette.textPrimary else palette.accentFill,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // 3. Recovery Draft / Active Session Banner
            if (state.source != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.accentSoft)
                            .border(0.75.dp, palette.borderActive, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResumeActive()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = palette.accentInk,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = strings.resumeSession,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "\u2066${state.source.name}\u2069",
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = palette.accentInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 3b. Active .athar Template Ready Strip
            if (state.options.atharProjectTitle != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.elevated)
                            .border(0.75.dp, palette.borderActive, RoundedCornerShape(14.dp))
                            .clickable {
                                if (state.source != null) onResumeActive() else onPickVideo()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.accentInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${strings.atharOverlayLabel}: \u2066${state.options.atharProjectTitle}\u2069",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = palette.accentInk,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // 4. Athar-Matched HomeHeroCard
            item {
                val heroGrad = if (palette.isLight) {
                    Brush.verticalGradient(listOf(StudioColors.WhiteSurface, StudioColors.WhiteSurfaceElevated))
                } else {
                    Brush.verticalGradient(listOf(StudioColors.BurgundyGlow, StudioColors.StudioSurface))
                }
                val heroBorder = if (palette.isLight) {
                    Brush.horizontalGradient(listOf(palette.accentFill.copy(alpha = 0.5f), palette.border))
                } else {
                    Brush.horizontalGradient(listOf(palette.accentFill.copy(alpha = 0.7f), Color(0x33E02447)))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(heroGrad)
                        .border(1.dp, heroBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentFill),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = StudioColors.PureWhite,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.heroTitle,
                                    color = palette.textPrimary,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = strings.heroSubtitle,
                                    color = palette.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = strings.postType,
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        val quickFormats = ExportOptions.allowedFormats(state.options.platform)
                            .filter { it != PostFormat.STORY }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickFormats.forEach { fmt ->
                                val selected = state.options.postFormat == fmt
                                val label = when (fmt) {
                                    PostFormat.ORIGINAL -> strings.originalFormat
                                    PostFormat.REEL -> "${strings.reel} · \u20669:16\u2069"
                                    PostFormat.FEED -> "${strings.feed} · \u20664:5\u2069"
                                    PostFormat.LANDSCAPE -> strings.landscape
                                    PostFormat.STORY -> strings.story
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) palette.accentFill else palette.recessed)
                                        .border(0.5.dp, if (selected) palette.accentFill else palette.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectFormat(fmt)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) StudioColors.PureWhite else palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPickVideo()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentFill,
                                contentColor = StudioColors.PureWhite,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(
                                text = strings.chooseVideo,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // 5. Athar-Matched HomeActionCards (Batch + .athar Import)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.border, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenBatch()
                            }
                            .padding(14.dp),
                    ) {
                        Column {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = palette.accentFill,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.batchCardTitle,
                                color = palette.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.batchCardSub,
                                color = palette.textMuted,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.border, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onImportAthar()
                            }
                            .padding(14.dp),
                    ) {
                        Column {
                            Icon(
                                imageVector = Icons.Default.FolderZip,
                                contentDescription = null,
                                tint = palette.accentFill,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.importAtharTitle,
                                color = palette.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.importAtharSub,
                                color = palette.textMuted,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            // 6. Recent Exports Section
            item {
                Text(
                    text = strings.exportsHistory,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (state.recentExports.isEmpty()) {
                item {
                    Text(
                        text = strings.noRecentExports,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(state.recentExports, key = { it.uriString }) { item ->
                    RecentVideoCard(
                        item = item,
                        strings = strings,
                        onOpen = { onOpenRecent(item) },
                        onShare = { onShareRecent(item) },
                        onEdit = { onImportRecent(item) },
                        onDelete = { onDeleteRecent(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentVideoCard(
    item: RecentExportItem,
    strings: StudioStrings,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalStudioPalette.current
    var thumb by remember(item.uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.uriString) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, item.uriString.toUri())
                    retriever.getScaledFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 140, 140)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(0.5.dp, palette.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.canvas)
                .border(0.5.dp, palette.border, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "\u2066${item.name}\u2069",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "\u2066${item.width}×${item.height} · ${formatMs(item.durationMs)} · ${formatSizeMb(item.sizeBytes)}\u2069",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = strings.useAsInput, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = strings.openInGallery, tint = palette.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Share, contentDescription = strings.shareVideo, tint = palette.accentInk, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deleteExport, tint = palette.danger, modifier = Modifier.size(17.dp))
            }
        }
    }
}
