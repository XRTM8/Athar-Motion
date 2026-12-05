package com.xrtm8.atharmotion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette

data class StudioDockTab(
    val index: Int,
    val title: String,
    val icon: ImageVector,
)

/**
 * 100% Athar-matched 4-Tool Ergonomic Studio Dock.
 * Single-line concise labels, never wraps onto 2 lines.
 */
@Composable
fun StudioDock(
    selectedTab: Int,
    isPanelExpanded: Boolean,
    enabled: Boolean,
    strings: StudioStrings,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeBadges: Set<Int> = emptySet(),
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current

    val tabs = listOf(
        StudioDockTab(0, strings.tabPresetsShort, Icons.Rounded.AutoAwesome),
        StudioDockTab(1, strings.tabTextShort, Icons.Rounded.Title),
        StudioDockTab(2, strings.tabDetailShort, Icons.Rounded.Tune),
        StudioDockTab(3, strings.tabAudioShort, Icons.Rounded.MusicNote),
        StudioDockTab(4, strings.tabOutputShort, Icons.Rounded.AspectRatio),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.glass)
            .border(0.5.dp, palette.border, RoundedCornerShape(20.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val isSelected = selectedTab == tab.index && isPanelExpanded
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) palette.accentFill.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable(enabled = enabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTabSelected(tab.index)
                    }
                    .padding(vertical = 6.dp),
            ) {
                Box {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title,
                        tint = if (!enabled) palette.textMuted.copy(alpha = 0.5f) else if (isSelected) palette.accentInk else palette.textMuted,
                        modifier = Modifier.size(19.dp),
                    )
                    if (tab.index in activeBadges) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-1).dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(palette.accentFill),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tab.title,
                    color = if (!enabled) palette.textMuted.copy(alpha = 0.5f) else if (isSelected) palette.accentInk else palette.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
