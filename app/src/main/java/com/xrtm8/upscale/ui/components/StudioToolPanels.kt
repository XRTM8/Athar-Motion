package com.xrtm8.upscale.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xrtm8.upscale.engine.MediaInspector
import com.xrtm8.upscale.model.AudioQuality
import com.xrtm8.upscale.model.CustomPreset
import com.xrtm8.upscale.model.DeviceCapabilities
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportPlan
import com.xrtm8.upscale.model.FourKBlockReason
import com.xrtm8.upscale.model.FramingMode
import com.xrtm8.upscale.model.OutputResolution
import com.xrtm8.upscale.model.PlatformPreset
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.model.QualityMode
import com.xrtm8.upscale.model.TargetFps
import com.xrtm8.upscale.model.VideoCodecChoice
import com.xrtm8.upscale.model.VideoMetadata
import com.xrtm8.upscale.ui.StudioStrings
import com.xrtm8.upscale.ui.theme.LocalAmoledWhite
import com.xrtm8.upscale.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProcessingToolPanel(
    options: ExportOptions,
    source: VideoMetadata?,
    capabilities: DeviceCapabilities,
    customPresets: List<CustomPreset>,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onApplyPreset: (EnhancementPreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isAmoledWhite = LocalAmoledWhite.current
    val panelBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val borderColor = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark

    var activeTab by remember { mutableIntStateOf(0) }
    var showSavePresetRow by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(panelBg)
            .border(0.5.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                PanelTabPill(
                    label = strings.tabPresets,
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                )
                PanelTabPill(
                    label = strings.tabEnhance,
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                )
                PanelTabPill(
                    label = strings.tabColor,
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioColors.BurgundyMuted)
                        .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetFilters)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = strings.resetFilters,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentText,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
                        tint = secondaryText,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 235.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.presets, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioColors.BurgundyMuted)
                                .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable { showSavePresetRow = !showSavePresetRow }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = strings.savePreset,
                                tint = accentText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = strings.savePreset,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentText,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (showSavePresetRow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newPresetName,
                                onValueChange = { newPresetName = it.take(24) },
                                placeholder = { Text(strings.presetNameHint, style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (newPresetName.isNotBlank()) {
                                        onSaveCustomPreset(newPresetName)
                                        newPresetName = ""
                                        showSavePresetRow = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentFill),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(strings.save, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            EnhancementPreset.NATURAL,
                            EnhancementPreset.SOCIAL_POP,
                            EnhancementPreset.CRISP_TEXT,
                            EnhancementPreset.LOW_LIGHT,
                            EnhancementPreset.CINEMA,
                        ).forEach { preset ->
                            ChoiceChip(
                                label = strings.presetLabel(preset),
                                selected = options.preset == preset,
                                onClick = { onApplyPreset(preset) },
                            )
                        }
                        if (options.preset == EnhancementPreset.CUSTOM && options.activeCustomPresetId == null) {
                            ChoiceChip(
                                label = strings.presetCustom,
                                selected = true,
                                onClick = {},
                            )
                        }
                    }

                    if (customPresets.isNotEmpty()) {
                        Text(strings.customPresets, style = MaterialTheme.typography.labelSmall, color = secondaryText)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            customPresets.forEach { custom ->
                                val isActiveCustom = options.preset == EnhancementPreset.CUSTOM &&
                                    options.activeCustomPresetId == custom.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isActiveCustom) {
                                                StudioColors.BurgundyMuted
                                            } else if (isAmoledWhite) {
                                                StudioColors.WhiteSurfaceElevated
                                            } else {
                                                StudioColors.StudioSurfaceElevated
                                            },
                                        )
                                        .border(
                                            if (isActiveCustom) 1.dp else 0.5.dp,
                                            if (isActiveCustom) accentFill else borderColor,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onApplyCustomPreset(custom) }
                                        .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                ) {
                                    Text(
                                        text = custom.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActiveCustom && !isAmoledWhite) StudioColors.PureWhite else primaryText,
                                        fontWeight = if (isActiveCustom) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    IconButton(
                                        onClick = { onDeleteCustomPreset(custom.id) },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "${strings.deletePreset} ${custom.name}",
                                            tint = secondaryText,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(strings.qualityMode, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ChoiceChip(
                            label = strings.maximum,
                            selected = options.quality == QualityMode.MAXIMUM,
                            onClick = { onUpdateOptions { it.copy(quality = QualityMode.MAXIMUM) } },
                            modifier = Modifier.weight(1f),
                        )
                        ChoiceChip(
                            label = strings.balanced,
                            selected = options.quality == QualityMode.BALANCED,
                            onClick = { onUpdateOptions { it.copy(quality = QualityMode.BALANCED) } },
                            modifier = Modifier.weight(1f),
                        )
                        ChoiceChip(
                            label = strings.compact,
                            selected = options.quality == QualityMode.COMPACT,
                            onClick = { onUpdateOptions { it.copy(quality = QualityMode.COMPACT) } },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.antiBandingLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = primaryText,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = options.antiBanding,
                            onCheckedChange = { checked ->
                                onUpdateOptions { it.copy(antiBanding = checked) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = StudioColors.PureWhite, checkedTrackColor = accentFill),
                        )
                    }

                    Text(
                        text = strings.gpuEngineNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                    )
                }
                1 -> {
                    StudioSlider(
                        title = strings.deblock,
                        value = options.deblockStrength,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, deblockStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.denoise,
                        value = options.denoiseStrength,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, denoiseStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.detailCas,
                        value = options.detailStrength,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, detailStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.clarity,
                        value = options.clarityStrength,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, clarityStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.vibrance,
                        value = options.vibranceStrength,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, vibranceStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                }
                else -> {
                    StudioSlider(
                        title = strings.exposure,
                        value = options.exposureStrength,
                        valueRange = -1f..1f,
                        isBipolar = true,
                        step = 0.08f,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, exposureStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.warmth,
                        value = options.warmthStrength,
                        valueRange = -1f..1f,
                        isBipolar = true,
                        step = 0.08f,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, warmthStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.contrast,
                        value = options.contrastStrength,
                        valueRange = -1f..1f,
                        isBipolar = true,
                        step = 0.08f,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, contrastStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                    StudioSlider(
                        title = strings.shadows,
                        value = options.shadowsStrength,
                        valueRange = -1f..1f,
                        isBipolar = true,
                        step = 0.08f,
                        onValueChange = { v ->
                            onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, shadowsStrength = v) }
                        },
                        decreaseDescription = strings.decrease,
                        increaseDescription = strings.increase,
                    )
                }
            }

            if (source?.isHdr == true) {
                Text(
                    text = strings.hdrToneMapNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.Success,
                )
            }
            if (capabilities.isThermallyThrottled) {
                Text(
                    text = strings.thermalWarning,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.Warning,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OutputToolPanel(
    options: ExportOptions,
    source: VideoMetadata?,
    capabilities: DeviceCapabilities,
    plan: ExportPlan?,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onRotateFrame: () -> Unit,
    onExportBundle: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isAmoledWhite = LocalAmoledWhite.current
    val panelBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val mutedText = if (isAmoledWhite) StudioColors.DarkTextSubtle else StudioColors.SubtleGray
    val borderColor = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark
    val trackInactive = if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else StudioColors.StudioSurfaceElevated

    var activeTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(panelBg)
            .border(0.5.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                PanelTabPill(
                    label = strings.tabFormat,
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                )
                PanelTabPill(
                    label = strings.tabCodec,
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                )
                PanelTabPill(
                    label = strings.tabTrim,
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.close,
                    tint = secondaryText,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 235.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.platform, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlatformPreset.entries.forEach { preset ->
                                ChoiceChip(
                                    label = preset.label,
                                    selected = options.platform == preset,
                                    onClick = { onUpdateOptions { it.copy(platform = preset) } },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.postType, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        val allowedFormats = ExportOptions.allowedFormats(options.platform)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            allowedFormats.forEach { format ->
                                val title = when (format) {
                                    PostFormat.ORIGINAL -> strings.originalFormat
                                    PostFormat.REEL -> strings.reel
                                    PostFormat.FEED -> strings.feed
                                    PostFormat.STORY -> strings.story
                                    PostFormat.LANDSCAPE -> strings.landscape
                                }
                                ChoiceChip(
                                    label = title,
                                    selected = options.postFormat == format,
                                    onClick = { onUpdateOptions { it.copy(postFormat = format) } },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(strings.framing, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.BurgundyMuted)
                                    .border(0.5.dp, borderColor, RoundedCornerShape(8.dp))
                                    .clickable(onClick = onRotateFrame)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                    contentDescription = strings.rotateFrame,
                                    tint = accentText,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (options.rotationDegrees == 0) strings.rotateFrame else "${options.rotationDegrees}°",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentText,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ChoiceChip(
                                label = strings.contain,
                                selected = options.framing == FramingMode.CONTAIN,
                                onClick = { onUpdateOptions { it.copy(framing = FramingMode.CONTAIN) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = strings.cover,
                                selected = options.framing == FramingMode.COVER,
                                onClick = { onUpdateOptions { it.copy(framing = FramingMode.COVER) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (options.framing == FramingMode.COVER) {
                            Text(strings.cropPanHint, style = MaterialTheme.typography.labelSmall, color = secondaryText)
                        }
                        if (source != null) {
                            OutlinedButton(
                                onClick = onExportBundle,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp),
                            ) {
                                Text(
                                    text = strings.bundleExport,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentText,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                1 -> {
                    val blockReason = capabilities.fourKBlockReason(options.platform)
                    val allow4k = blockReason == FourKBlockReason.NONE
                    val allowHevc = capabilities.supportsHevcFor(options.resolution)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.resolution, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            ChoiceChip(
                                label = strings.originalFormat,
                                selected = options.resolution == OutputResolution.SOURCE,
                                onClick = { onUpdateOptions { it.copy(resolution = OutputResolution.SOURCE) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = "1080p",
                                selected = options.resolution == OutputResolution.FHD_1080P,
                                onClick = { onUpdateOptions { it.copy(resolution = OutputResolution.FHD_1080P) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = "4K",
                                selected = options.resolution == OutputResolution.UHD_4K,
                                enabled = allow4k,
                                onClick = { onUpdateOptions { it.copy(resolution = OutputResolution.UHD_4K) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (blockReason != FourKBlockReason.NONE) {
                            Text(
                                text = when (blockReason) {
                                    FourKBlockReason.PLATFORM_LIMIT -> strings.fourKBlockedPlatform
                                    FourKBlockReason.DEVICE_UNSUPPORTED -> strings.fourKBlockedDevice
                                    FourKBlockReason.NONE -> ""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.codec, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ChoiceChip(
                                label = "H.264",
                                selected = options.codec == VideoCodecChoice.H264,
                                onClick = { onUpdateOptions { it.copy(codec = VideoCodecChoice.H264) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = "HEVC",
                                selected = options.codec == VideoCodecChoice.HEVC,
                                enabled = allowHevc,
                                onClick = { onUpdateOptions { it.copy(codec = VideoCodecChoice.HEVC) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.frameRate, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ChoiceChip(
                                label = strings.fpsSource,
                                selected = options.targetFps == TargetFps.SOURCE,
                                onClick = { onUpdateOptions { it.copy(targetFps = TargetFps.SOURCE) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = strings.fps30,
                                selected = options.targetFps == TargetFps.FPS_30,
                                onClick = { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_30) } },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChip(
                                label = strings.fps60,
                                selected = options.targetFps == TargetFps.FPS_60,
                                onClick = { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_60) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        val reqFps = options.targetFps.fps
                        if (reqFps != null && source != null && source.frameRate <= reqFps + 1.0) {
                            Text(
                                text = strings.fpsCapOnlyNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText,
                            )
                        }
                    }

                    if (source?.isHdr == true) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(strings.hdrModeLabel, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ChoiceChip(
                                    label = strings.hdrToneMapSdr,
                                    selected = !options.keepHdr,
                                    onClick = { onUpdateOptions { it.copy(keepHdr = false) } },
                                    modifier = Modifier.weight(1f),
                                )
                                ChoiceChip(
                                    label = strings.hdrKeepOriginal,
                                    selected = options.keepHdr,
                                    onClick = { onUpdateOptions { it.copy(keepHdr = true) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (source != null && source.durationMs > 1_000L) {
                        val totalMs = source.durationMs.toFloat()
                        val committedStart = options.trimStartMs.coerceIn(0L, source.durationMs - 500L)
                        val committedEnd = (options.trimEndMs ?: source.durationMs).coerceIn(committedStart + 500L, source.durationMs)
                        var draftStartMs by remember(source.uriString, committedStart) { mutableLongStateOf(committedStart) }
                        var draftEndMs by remember(source.uriString, committedEnd) { mutableLongStateOf(committedEnd) }
                        var thumbnails by remember(source.uriString) { mutableStateOf<List<Bitmap>>(emptyList()) }

                        LaunchedEffect(committedStart, committedEnd) {
                            draftStartMs = committedStart
                            draftEndMs = committedEnd
                        }

                        LaunchedEffect(source.uriString, source.durationMs) {
                            val frames = withContext(Dispatchers.IO) {
                                MediaInspector.extractTrimThumbnails(context, source.uriString, source.durationMs, count = 9)
                            }
                            thumbnails = frames
                        }

                        val isShortTest = draftStartMs == 0L && draftEndMs <= 5_200L && source.durationMs > 6_000L

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(strings.trimClip, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (source.durationMs > 6_000L) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(StudioColors.BurgundyMuted)
                                                .border(0.5.dp, borderColor, RoundedCornerShape(7.dp))
                                                .clickable {
                                                    val nextStart = 0L
                                                    val nextEnd = if (isShortTest) source.durationMs else 5_000L
                                                    draftStartMs = nextStart
                                                    draftEndMs = nextEnd
                                                    onUpdateOptions {
                                                        it.copy(trimStartMs = nextStart, trimEndMs = nextEnd)
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = if (isShortTest) strings.fullLength else strings.fiveSecTest,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accentText,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "\u2066${formatMs(draftStartMs)} – ${formatMs(draftEndMs)} (${formatMs(draftEndMs - draftStartMs)})\u2069",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentText,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            if (thumbnails.isNotEmpty()) {
                                val startFrac = (draftStartMs.toFloat() / totalMs).coerceIn(0f, 1f)
                                val endFrac = (draftEndMs.toFloat() / totalMs).coerceIn(startFrac, 1f)
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(0.5.dp, borderColor, RoundedCornerShape(10.dp)),
                                ) {
                                    val fullW = maxWidth
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        thumbnails.forEach { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                            )
                                        }
                                    }
                                    if (startFrac > 0.01f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(fullW * startFrac)
                                                .fillMaxHeight()
                                                .background(Color(0x99000000)),
                                        )
                                    }
                                    if (endFrac < 0.99f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .width(fullW * (1f - endFrac))
                                                .fillMaxHeight()
                                                .background(Color(0x99000000)),
                                        )
                                    }
                                }
                            }

                            RangeSlider(
                                value = draftStartMs.toFloat()..draftEndMs.toFloat(),
                                valueRange = 0f..totalMs,
                                onValueChange = { range ->
                                    val newStart = range.start.toLong().coerceIn(0L, source.durationMs - 500L)
                                    val newEnd = range.endInclusive.toLong().coerceIn(newStart + 500L, source.durationMs)
                                    val seekTarget = if (newStart != draftStartMs) newStart else newEnd
                                    draftStartMs = newStart
                                    draftEndMs = newEnd
                                    onSeekPreview(seekTarget)
                                },
                                onValueChangeFinished = {
                                    onUpdateOptions { it.copy(trimStartMs = draftStartMs, trimEndMs = draftEndMs) }
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = accentFill,
                                    activeTrackColor = accentFill,
                                    inactiveTrackColor = trackInactive,
                                ),
                            )
                        }
                    }

                    if (source == null || source.hasAudio) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.audioTrack, style = MaterialTheme.typography.labelMedium, color = secondaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ChoiceChip(
                                    label = strings.keepAudio,
                                    selected = !options.muteAudio,
                                    onClick = { onUpdateOptions { it.copy(muteAudio = false) } },
                                    modifier = Modifier.weight(1f),
                                )
                                ChoiceChip(
                                    label = strings.muteAudio,
                                    selected = options.muteAudio,
                                    onClick = { onUpdateOptions { it.copy(muteAudio = true) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (!options.muteAudio) {
                                Text(strings.audioQualityLabel, style = MaterialTheme.typography.labelSmall, color = secondaryText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    AudioQuality.entries.forEach { aq ->
                                        ChoiceChip(
                                            label = aq.label,
                                            selected = options.audioQuality == aq,
                                            onClick = { onUpdateOptions { it.copy(audioQuality = aq) } },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = strings.audioNormalizeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = primaryText,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = options.audioNormalize,
                                        onCheckedChange = { checked ->
                                            onUpdateOptions { it.copy(audioNormalize = checked) }
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = StudioColors.PureWhite, checkedTrackColor = accentFill),
                                    )
                                }
                            }
                        }
                    }

                    if (plan != null) {
                        val estMb = (plan.estimatedBytes / (1024.0 * 1024.0)).coerceAtLeast(0.1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(strings.estimatedSize, style = MaterialTheme.typography.bodySmall, color = secondaryText)
                            Text(
                                text = "\u2066~%.1f MB\u2069".format(estMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isAmoledWhite = LocalAmoledWhite.current
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark
    val bg = when {
        selected -> StudioColors.BurgundyMuted
        isAmoledWhite -> StudioColors.WhiteSurfaceElevated
        else -> StudioColors.StudioSurfaceElevated
    }
    val border = when {
        selected -> accentFill
        isAmoledWhite -> StudioColors.WhiteBorder
        else -> StudioColors.StudioBorder
    }
    val textColor = when {
        selected -> if (isAmoledWhite) accentText else StudioColors.PureWhite
        isAmoledWhite -> StudioColors.DarkTextMuted
        else -> StudioColors.MutedWhite
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(if (selected) 1.dp else 0.5.dp, border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
