package com.xrtm8.atharmotion.ui.components.preview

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.formatSizeMb
import com.xrtm8.atharmotion.ui.theme.LocalAmoledWhite
import com.xrtm8.atharmotion.ui.theme.StudioColors

@Composable
internal fun EmptyPreviewHeroCard(
    options: ExportOptions,
    recentExport: RecentExportItem?,
    isLocked: Boolean,
    strings: StudioStrings,
    onPickVideo: () -> Unit,
    onSelectQuickFormat: (PostFormat) -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isAmoledWhite = LocalAmoledWhite.current
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val cardBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val cardBorder = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder

    val heroGrad = if (isAmoledWhite) {
        Brush.verticalGradient(listOf(StudioColors.WhiteSurface, StudioColors.WhiteSurfaceElevated))
    } else {
        Brush.verticalGradient(listOf(StudioColors.BurgundyGlow, StudioColors.StudioSurface))
    }
    val heroBorder = if (isAmoledWhite) {
        Brush.horizontalGradient(listOf(accentFill.copy(alpha = 0.45f), StudioColors.WhiteBorder))
    } else {
        Brush.horizontalGradient(listOf(accentFill.copy(alpha = 0.7f), Color(0x33E02447)))
    }

    Column(
        modifier = Modifier.fillMaxWidth(0.94f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(heroGrad)
                .border(1.dp, heroBorder, RoundedCornerShape(22.dp))
                .padding(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val onAccent = com.xrtm8.atharmotion.ui.theme.LocalStudioPalette.current.onAccent
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accentFill),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(25.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = strings.heroTitle,
                        color = primaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = strings.heroSubtitle,
                        color = secondaryText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                val quickFormats = ExportOptions.allowedFormats(options.platform)
                    .filter { it != PostFormat.STORY }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickFormats.forEach { format ->
                        val selected = options.postFormat == format
                        val label = when (format) {
                            PostFormat.ORIGINAL -> strings.originalFormat
                            PostFormat.REEL -> "${strings.reel} · \u20669:16\u2069"
                            PostFormat.FEED -> "${strings.feed} · \u20664:5\u2069"
                            PostFormat.LANDSCAPE -> strings.landscape
                            PostFormat.STORY -> strings.story
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accentFill else if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioBackground,
                                )
                                .border(
                                    0.5.dp,
                                    if (selected) accentFill else cardBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectQuickFormat(format)
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = label,
                                color = if (selected) onAccent else primaryText,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPickVideo()
                    },
                    enabled = !isLocked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentFill,
                        contentColor = onAccent,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(
                        text = strings.chooseVideo,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (recentExport != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(0.5.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.latestExport,
                        color = accentText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${recentExport.name} · \u2066${recentExport.width}×${recentExport.height}\u2069 · \u2066${formatSizeMb(recentExport.sizeBytes)}\u2069",
                        color = secondaryText,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onOpenRecent(recentExport) },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = strings.openInGallery,
                            tint = primaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onShareRecent(recentExport) },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = strings.shareVideo,
                            tint = accentText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
