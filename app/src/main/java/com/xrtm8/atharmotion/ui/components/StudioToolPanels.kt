package com.xrtm8.atharmotion.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.tabs.AudioAndTrimDrawerContent
import com.xrtm8.atharmotion.ui.components.tabs.DetailAndColorDrawerContent
import com.xrtm8.atharmotion.ui.components.tabs.OutputDrawerContent
import com.xrtm8.atharmotion.ui.components.tabs.PresetsDrawerContent
import com.xrtm8.atharmotion.ui.components.tabs.TextLayersDrawerContent
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette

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
    selectedTextLayerId: String?,
    canUndo: Boolean,
    canRedo: Boolean,
    strings: StudioStrings,
    onSelectTextLayer: (String?) -> Unit,
    onImportFont: () -> Unit,
    onExportAthar: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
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
    onSetImageDurationMs: (Long) -> Unit = {},
    onAddExtraClip: () -> Unit = {},
    onRemoveExtraClip: (Int) -> Unit = {},
    onSendToAtharStudio: () -> Unit = {},
    onDetachAtharOverlay: () -> Unit = {},
) {
    val palette = LocalStudioPalette.current
    val tabTitle = when (selectedTab) {
        0 -> if (strings.isArabic) "المظهر والألوان" else "Look & Color"
        1 -> strings.tabTextShort
        2 -> strings.tabAudioShort
        else -> strings.tabOutputShort
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface)
            .border(0.75.dp, palette.border, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var totalDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            totalDrag += dragAmount
                            if (totalDrag > 48f) {
                                onClosePanel()
                                totalDrag = 0f
                            }
                        },
                    )
                },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.borderActive),
            )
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = strings.undoLabel,
                            tint = if (canUndo) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = canRedo,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = strings.redoLabel,
                            tint = if (canRedo) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (selectedTab == 0) {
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
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 290.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "drawer_tab_switch",
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (tab) {
                        0 -> {
                            var appearanceSubTab by remember { mutableIntStateOf(0) }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                ChoiceChip(
                                    label = if (strings.isArabic) "الأوضاع" else "Presets",
                                    selected = appearanceSubTab == 0,
                                    onClick = { appearanceSubTab = 0 },
                                    modifier = Modifier.weight(1f),
                                )
                                ChoiceChip(
                                    label = if (strings.isArabic) "الألوان والتفاصيل" else "Color & Detail",
                                    selected = appearanceSubTab == 1,
                                    onClick = { appearanceSubTab = 1 },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (appearanceSubTab == 0) {
                                PresetsDrawerContent(
                                    options = options,
                                    customPresets = customPresets,
                                    strings = strings,
                                    onUpdateOptions = onUpdateOptions,
                                    onApplyPreset = onApplyPreset,
                                    onApplyCustomPreset = onApplyCustomPreset,
                                    onSaveCustomPreset = onSaveCustomPreset,
                                    onDeleteCustomPreset = onDeleteCustomPreset,
                                    onExportAthar = onExportAthar,
                                    onSendToAtharStudio = onSendToAtharStudio,
                                    onDetachAtharOverlay = onDetachAtharOverlay,
                                )
                            } else {
                                DetailAndColorDrawerContent(
                                    options = options,
                                    strings = strings,
                                    onUpdateOptions = onUpdateOptions,
                                )
                            }
                        }
                        1 -> TextLayersDrawerContent(
                            options = options,
                            source = source,
                            selectedTextLayerId = selectedTextLayerId,
                            strings = strings,
                            onSelectTextLayer = onSelectTextLayer,
                            onImportFont = onImportFont,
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
                            onSetImageDurationMs = onSetImageDurationMs,
                            onAddExtraClip = onAddExtraClip,
                            onRemoveExtraClip = onRemoveExtraClip,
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
