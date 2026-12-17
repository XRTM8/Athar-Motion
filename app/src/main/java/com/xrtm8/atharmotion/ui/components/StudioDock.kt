package com.xrtm8.atharmotion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
 * ZOETX-inspired Floating Pill Studio Dock.
 * Clean high-contrast active pill with 48dp+ touch height.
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
        StudioDockTab(0, if (strings.isArabic) "الترقية" else "Upscale", Icons.Rounded.AutoAwesome),
        StudioDockTab(3, if (strings.isArabic) "المنصة" else "Platform", Icons.Rounded.AspectRatio),
        StudioDockTab(2, if (strings.isArabic) "قص وصوت" else "Trim & Audio", Icons.Rounded.MusicNote),
        StudioDockTab(1, strings.tabTextShort, Icons.Rounded.Title),
    )

    Surface(
        color = palette.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(0.5.dp, palette.border.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val isSelected = selectedTab == tab.index && isPanelExpanded
                val contentTint = when {
                    !enabled -> palette.textMuted.copy(alpha = 0.45f)
                    isSelected -> palette.onAccent
                    else -> palette.textSecondary
                }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isSelected) palette.accentFill else Color.Transparent)
                        .clickable(enabled = enabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTabSelected(tab.index)
                        }
                        .padding(vertical = 11.dp, horizontal = 6.dp),
                ) {
                    Box {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            tint = contentTint,
                            modifier = Modifier.size(18.dp),
                        )
                        if (tab.index in activeBadges) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-2).dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) palette.onAccent else palette.accentFill),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = tab.title,
                        color = contentTint,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
