package com.xrtm8.atharmotion.ui.home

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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.xrtm8.atharmotion.BuildConfig
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.engine.ThumbnailCache
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.StudioUiState
import com.xrtm8.atharmotion.ui.components.UpdateNoticeStrip
import com.xrtm8.atharmotion.ui.components.formatMs
import com.xrtm8.atharmotion.ui.components.formatSizeMb
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors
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
    onPickImage: () -> Unit = {},
    onSelectFormat: (PostFormat) -> Unit,
    onResumeActive: () -> Unit,
    onOpenBatch: () -> Unit,
    onImportAthar: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
    onImportRecent: (RecentExportItem) -> Unit,
    onDeleteRecent: (RecentExportItem) -> Unit,
    onOpenSavedProject: (SavedProjectEntry) -> Unit = {},
    onRenameSavedProject: (String, String) -> Unit = { _, _ -> },
    onDuplicateSavedProject: (String) -> Unit = {},
    onDeleteSavedProject: (String) -> Unit = {},
    onDismissError: () -> Unit = {},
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

    var showProjectsManager by remember { mutableStateOf(false) }
    var projectSearchQuery by remember { mutableStateOf("") }
    var renamingProject by remember { mutableStateOf<SavedProjectEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val recentRows = remember(state.recentExports) { state.recentExports.chunked(2) }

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
            // 1. Update Notice Banner & Error / Importing Feedback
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
                if (state.isImporting) {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = palette.accentFill,
                        trackColor = palette.elevated,
                    )
                }
                state.error?.let { err ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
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

            // 2. Athar-Matched HomeHeader
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "UPSCALE",
                            color = palette.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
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

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (palette.isLight) StudioColors.WhiteSurfaceElevated else palette.surface)
                                .border(0.75.dp, palette.border, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenSettings()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = strings.settingsTitle,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // 3. Clean Pro Studio HomeHeroCard
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                ) {
                    Column {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = strings.heroTitle,
                                color = palette.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = strings.heroSubtitle,
                                color = palette.textMuted,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                            )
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
                        val normalizedFormat = if (state.options.postFormat == PostFormat.STORY) {
                            PostFormat.REEL
                        } else {
                            state.options.postFormat
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            quickFormats.forEach { fmt ->
                                val selected = normalizedFormat == fmt
                                val label = when (fmt) {
                                    PostFormat.ORIGINAL -> strings.originalFormat
                                    PostFormat.REEL -> if (strings.isArabic) "ريل 9:16" else "9:16"
                                    PostFormat.FEED -> if (strings.isArabic) "بورتريه 4:5" else "4:5"
                                    PostFormat.LANDSCAPE -> if (strings.isArabic) "عرضي 16:9" else "16:9"
                                    PostFormat.STORY -> strings.story
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) palette.accentSoft else palette.elevated)
                                        .border(
                                            if (selected) 1.dp else 0.5.dp,
                                            if (selected) palette.accentFill else palette.border.copy(alpha = 0.5f),
                                            RoundedCornerShape(8.dp),
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectFormat(fmt)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) {
                                            if (palette.isLight) palette.accentInk else palette.textPrimary
                                        } else {
                                            palette.textSecondary
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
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
                                contentColor = palette.onAccent,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(
                                text = strings.chooseVideo,
                                color = palette.onAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPickImage()
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (strings.isArabic) "أو تحويل صورة إلى فيديو" else "Or Convert Image to Video",
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // 4. Compact Recovery Draft & Active .athar Strips (below Hero Card)
            if (state.source != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.border, RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResumeActive()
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
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = palette.accentInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = strings.resumeSession,
                                    color = palette.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "\u2066${formatMs(state.source.durationMs)} · ${state.source.displayWidth}×${state.source.displayHeight} · ${formatDisplayMediaName(state.source.name, strings.isArabic)}\u2069",
                                    color = palette.textSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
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

            if (state.options.atharOverlayPath != null && state.options.atharOverlayEnabled && state.options.atharProjectTitle != null) {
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

            // 4c. Recent Saved Projects Grid (2-column with Thumbnails & Count, matching Athar)
            if (state.savedProjects.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (strings.isArabic) "المشاريع والمسودات الأخيرة" else "Recent Projects",
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (strings.isArabic) {
                                    "${formatArabicProjectCount(state.savedProjects.size)} · إدارة الكل"
                                } else {
                                    "${state.savedProjects.size} · Manage All"
                                },
                                color = palette.accentInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentSoft)
                                    .clickable {
                                        projectSearchQuery = ""
                                        showProjectsManager = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        val projectRows = state.savedProjects.take(4).chunked(2)
                        projectRows.forEach { rowProjects ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowProjects.forEach { project ->
                                    SavedProjectThumbCard(
                                        project = project,
                                        strings = strings,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenSavedProject(project)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowProjects.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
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
                                lineHeight = 14.5.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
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
                                lineHeight = 14.5.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(0.75.dp, palette.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings.noRecentExports,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                        )
                    }
                }
            } else {
                items(recentRows, key = { row -> row.joinToString("|") { it.uriString } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { item ->
                            RecentVideoGridCard(
                                item = item,
                                strings = strings,
                                onOpen = { onOpenRecent(item) },
                                onShare = { onShareRecent(item) },
                                onEdit = { onImportRecent(item) },
                                onDelete = { onDeleteRecent(item) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (showProjectsManager) {
            val filtered = remember(state.savedProjects, projectSearchQuery) {
                val q = projectSearchQuery.trim()
                if (q.isEmpty()) state.savedProjects
                else state.savedProjects.filter { it.title.contains(q, ignoreCase = true) }
            }
            AlertDialog(
                onDismissRequest = { showProjectsManager = false },
                title = {
                    Text(
                        text = if (strings.isArabic) "إدارة المشاريع" else "Projects Manager",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = projectSearchQuery,
                            onValueChange = { projectSearchQuery = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            placeholder = { Text(if (strings.isArabic) "بحث في المشاريع..." else "Search projects...", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(300.dp),
                        ) {
                            items(filtered, key = { it.id }) { proj ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.elevated)
                                        .border(0.5.dp, palette.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            showProjectsManager = false
                                            onOpenSavedProject(proj)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = proj.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val projFmt = when (proj.postFormat) {
                                            PostFormat.REEL -> strings.story
                                            PostFormat.FEED -> strings.feed
                                            PostFormat.STORY -> strings.story
                                            PostFormat.LANDSCAPE -> strings.landscape
                                            PostFormat.ORIGINAL -> strings.originalFormat
                                        }
                                        val projTextBadge = if (proj.textLayerCount > 0) {
                                            if (strings.isArabic) " · ${proj.textLayerCount} نص" else " · ${proj.textLayerCount}T"
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "$projFmt · ${strings.presetLabel(proj.preset)}$projTextBadge",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            renamingProject = proj
                                            renameDraft = proj.title
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = if (strings.isArabic) "إعادة تسمية" else "Rename",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDuplicateSavedProject(proj.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = if (strings.isArabic) "تكرار" else "Duplicate",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteSavedProject(proj.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = if (strings.isArabic) "حذف" else "Delete",
                                            tint = palette.danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showProjectsManager = false }) {
                        Text(strings.close)
                    }
                },
            )
        }

        renamingProject?.let { target ->
            AlertDialog(
                onDismissRequest = { renamingProject = null },
                title = {
                    Text(if (strings.isArabic) "إعادة تسمية المشروع" else "Rename Project", style = MaterialTheme.typography.titleMedium)
                },
                text = {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = renameDraft.trim().isNotEmpty(),
                        onClick = {
                            onRenameSavedProject(target.id, renameDraft)
                            renamingProject = null
                        },
                    ) {
                        Text(strings.save)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renamingProject = null }) {
                        Text(strings.cancel)
                    }
                },
            )
        }
    }
}

@Composable
private fun SavedProjectThumbCard(
    project: SavedProjectEntry,
    strings: StudioStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalStudioPalette.current
    val cacheKey = "proj:${project.uriString}"
    var thumb by remember(cacheKey) { mutableStateOf(ThumbnailCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (thumb != null) return@LaunchedEffect
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, project.uriString.toUri())
                    retriever.getScaledFrameAtTime(300_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 260, 260)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull() ?: runCatching {
                context.contentResolver.openInputStream(project.uriString.toUri())?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(
                        stream,
                        null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 },
                    )
                }
            }.getOrNull()
        }
        if (decoded != null) {
            ThumbnailCache.put(cacheKey, decoded)
            thumb = decoded
        }
    }

    val fmtLabel = when (project.postFormat) {
        PostFormat.ORIGINAL -> strings.originalFormat
        PostFormat.REEL -> "9:16"
        PostFormat.FEED -> "4:5"
        PostFormat.LANDSCAPE -> "16:9"
        PostFormat.STORY -> strings.story
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(0.75.dp, palette.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.canvas),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = project.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(
            text = "\u2066${project.title.ifBlank { "UPSCALE" }}\u2069",
            color = palette.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val textBadge = if (project.textLayerCount > 0) {
            if (strings.isArabic) " · ${project.textLayerCount} نص" else " · ${project.textLayerCount}T"
        } else {
            ""
        }
        val relTime = formatRelativeTimeShort(project.updatedAtMs, strings.isArabic)
        Text(
            text = "$fmtLabel$textBadge · $relTime",
            color = palette.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecentVideoGridCard(
    item: RecentExportItem,
    strings: StudioStrings,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalStudioPalette.current
    val cacheKey = "${item.uriString}:${item.sizeBytes}"
    var thumb by remember(cacheKey) { mutableStateOf(ThumbnailCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (thumb != null) return@LaunchedEffect
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, item.uriString.toUri())
                    retriever.getScaledFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 260, 260)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }
        if (decoded != null) {
            ThumbnailCache.put(cacheKey, decoded)
            thumb = decoded
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(0.5.dp, palette.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.canvas),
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
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Text(
            text = "\u2066${item.name}\u2069",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "\u2066${item.width}×${item.height} · ${formatMs(item.durationMs)}\u2069",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = strings.openInGallery, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onShare, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.Share, contentDescription = strings.shareVideo, tint = palette.accentInk, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deleteExport, tint = palette.danger, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun formatDisplayMediaName(rawName: String, isArabic: Boolean): String {
    val base = rawName.substringBeforeLast('.').trim()
    if (base.isEmpty()) return if (isArabic) "فيديو" else "Video"
    return if (base.all { it.isDigit() }) {
        if (isArabic) "مقطع #$base" else "Clip #$base"
    } else {
        base
    }
}

private fun formatArabicProjectCount(count: Int): String = when {
    count == 1 -> "مشروع واحد"
    count == 2 -> "مشروعان"
    count in 3..10 -> "$count مشاريع"
    else -> "$count مشروعاً"
}

private fun formatRelativeTimeShort(updatedAtMs: Long, isArabic: Boolean): String {
    val diffMin = ((System.currentTimeMillis() - updatedAtMs).coerceAtLeast(0L)) / 60_000L
    return when {
        diffMin < 1L -> if (isArabic) "الآن" else "now"
        diffMin < 60L -> if (isArabic) "منذ ${diffMin}د" else "${diffMin}m"
        diffMin < 1_440L -> {
            val h = diffMin / 60L
            if (isArabic) "منذ ${h}س" else "${h}h"
        }
        else -> {
            val d = diffMin / 1_440L
            if (isArabic) "منذ ${d}ي" else "${d}d"
        }
    }
}
