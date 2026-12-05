package com.xrtm8.upscale.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.upscale.model.CustomPreset
import com.xrtm8.upscale.model.DeviceCapabilities
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportPlan
import com.xrtm8.upscale.model.VideoMetadata
import com.xrtm8.upscale.ui.StudioStrings
import com.xrtm8.upscale.ui.components.tabs.AudioAndTrimDrawerContent
import com.xrtm8.upscale.ui.components.tabs.DetailAndColorDrawerContent
import com.xrtm8.upscale.ui.components.tabs.OutputDrawerContent
import com.xrtm8.upscale.ui.components.tabs.PresetsDrawerContent
import com.xrtm8.upscale.ui.theme.LocalStudioPalette

/**
 * 100% Athar-matched StudioConsoleDrawer delegating each tab to its dedicated module.
 */
@Composable
fun StudioConsoleDrawer(
    selectedTab: Int,
    options: ExportOptions,
    source: VideoMetadata?,
    capabilities: DeviceCapabilities,
    plan: ExportPlan?,
    customPresets: List<CustomPreset>,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onApplyPreset: (EnhancementPreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onResetFilters: () -> Unit,
    onPickAudioTrack: () -> Unit,
    onClearAudioTrack: () -> Unit,
    onRotateFrame: () -> Unit,
    onExportBundle: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalStudioPalette.current
    val tabTitle = when (selectedTab) {
        0 -> strings.tabPresetsShort
        1 -> strings.tabDetailShort
        2 -> strings.tabAudioShort
        else -> strings.tabOutputShort
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.glass)
            .border(0.5.dp, palette.border, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tabTitle,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedTab == 0 || selectedTab == 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentSoft)
                            .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetFilters)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = strings.resetFilters,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentInk,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                IconButton(onClick = onClosePanel, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = strings.close,
                        tint = palette.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 250.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "drawer_tab_switch",
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (tab) {
                        0 -> PresetsDrawerContent(
                            options = options,
                            customPresets = customPresets,
                            strings = strings,
                            onUpdateOptions = onUpdateOptions,
                            onApplyPreset = onApplyPreset,
                            onApplyCustomPreset = onApplyCustomPreset,
                            onSaveCustomPreset = onSaveCustomPreset,
                            onDeleteCustomPreset = onDeleteCustomPreset,
                        )
                        1 -> DetailAndColorDrawerContent(
                            options = options,
                            strings = strings,
                            onUpdateOptions = onUpdateOptions,
                        )
                        2 -> AudioAndTrimDrawerContent(
                            options = options,
                            source = source,
                            strings = strings,
                            onUpdateOptions = onUpdateOptions,
                            onPickAudioTrack = onPickAudioTrack,
                            onClearAudioTrack = onClearAudioTrack,
                            onSeekPreview = onSeekPreview,
                        )
                        else -> OutputDrawerContent(
                            options = options,
                            source = source,
                            capabilities = capabilities,
                            plan = plan,
                            strings = strings,
                            onUpdateOptions = onUpdateOptions,
                            onRotateFrame = onRotateFrame,
                            onExportBundle = onExportBundle,
                        )
                    }
                }
            }
        }
    }
}
