package com.xrtm8.atharmotion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

/**
 * 100% Athar-matched TopStudioBar:
 * Back-to-Home circle + Brand + Compact action icons + Clean Export pill.
 */
@Composable
fun TopStudioBar(
    hasVideo: Boolean,
    isLocked: Boolean,
    hasBatchItems: Boolean,
    strings: StudioStrings,
    onBackToHome: () -> Unit,
    onPickVideo: () -> Unit,
    onOpenBatch: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleCleanPreview: () -> Unit,
    onExportClick: () -> Unit,
    modifier: Modifier = Modifier,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    showSafeZones: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onToggleSafeZones: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.glass)
            .border(0.5.dp, palette.border, RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (palette.isLight) StudioColors.WhiteSurfaceElevated else palette.surface)
                        .border(0.5.dp, palette.border, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackToHome()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.backToHome,
                        tint = palette.accentInk,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (strings.isArabic) "أثر موشن" else "ATHAR MOTION",
                    color = palette.textPrimary,
                    fontSize = if (strings.isArabic) 15.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (strings.isArabic) 0.sp else 0.8.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (hasVideo) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .border(0.5.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUndo()
                            },
                            enabled = canUndo && !isLocked,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = strings.undoLabel,
                                tint = if (canUndo && !isLocked) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRedo()
                            },
                            enabled = canRedo && !isLocked,
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = strings.redoLabel,
                                tint = if (canRedo && !isLocked) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSafeZones()
                            },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CropFree,
                                contentDescription = strings.safeZones,
                                tint = if (showSafeZones) palette.accentInk else palette.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleCleanPreview()
                            },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = strings.compare,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPickVideo()
                    },
                    enabled = !isLocked,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.replaceVideo,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenBatch()
                    },
                    enabled = !isLocked,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = strings.batchQueue,
                        tint = if (hasBatchItems) palette.accentInk else palette.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTheme()
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = if (palette.isLight) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = strings.toggleTheme,
                        tint = if (palette.isLight) palette.textPrimary else palette.accentInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (hasVideo && !isLocked) palette.accentFill else palette.elevated)
                        .clickable(enabled = hasVideo && !isLocked) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExportClick()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = if (hasVideo && !isLocked) StudioColors.PureWhite else palette.textMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (strings.isArabic) "تصدير" else "Export",
                            color = if (hasVideo && !isLocked) StudioColors.PureWhite else palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
