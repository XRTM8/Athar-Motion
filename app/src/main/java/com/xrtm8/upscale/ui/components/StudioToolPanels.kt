package com.xrtm8.upscale.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.xrtm8.upscale.ui.theme.LocalStudioPalette
import com.xrtm8.upscale.ui.theme.StudioColors

/**
 * 100% Athar-matched StudioConsoleDrawer replacing stacked bottom bars.
 */
@OptIn(ExperimentalLayoutApi::class)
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
        // Drawer Header (Athar style)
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
            when (selectedTab) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetsDrawerContent(
    options: ExportOptions,
    customPresets: List<CustomPreset>,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onApplyPreset: (EnhancementPreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
) {
    val palette = LocalStudioPalette.current
    var showSaveRow by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(strings.presets, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.accentSoft)
                .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                .clickable { showSaveRow = !showSaveRow }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = strings.savePreset, tint = palette.accentInk, modifier = Modifier.size(14.dp))
            Text(strings.savePreset, style = MaterialTheme.typography.labelSmall, color = palette.accentInk, fontWeight = FontWeight.Bold)
        }
    }

    if (showSaveRow) {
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
                        showSaveRow = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentFill),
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
            ChoiceChip(label = strings.presetCustom, selected = true, onClick = {})
        }
    }

    if (customPresets.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            customPresets.forEach { custom ->
                val active = options.preset == EnhancementPreset.CUSTOM && options.activeCustomPresetId == custom.id
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) palette.accentSoft else palette.elevated)
                        .border(if (active) 1.dp else 0.5.dp, if (active) palette.accentFill else palette.border, RoundedCornerShape(10.dp))
                        .clickable { onApplyCustomPreset(custom) }
                        .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                ) {
                    Text(
                        text = custom.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active && !palette.isLight) StudioColors.PureWhite else palette.textPrimary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                    IconButton(onClick = { onDeleteCustomPreset(custom.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.deletePreset, tint = palette.textSecondary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }

    Text(strings.qualityMode, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.maximum, options.quality == QualityMode.MAXIMUM, { onUpdateOptions { it.copy(quality = QualityMode.MAXIMUM) } }, Modifier.weight(1f))
        ChoiceChip(strings.balanced, options.quality == QualityMode.BALANCED, { onUpdateOptions { it.copy(quality = QualityMode.BALANCED) } }, Modifier.weight(1f))
        ChoiceChip(strings.compact, options.quality == QualityMode.COMPACT, { onUpdateOptions { it.copy(quality = QualityMode.COMPACT) } }, Modifier.weight(1f))
    }

    if (options.atharOverlayPath != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${strings.atharOverlayLabel}${options.atharProjectTitle?.let { " · $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = options.atharOverlayEnabled,
                onCheckedChange = { checked -> onUpdateOptions { it.copy(atharOverlayEnabled = checked) } },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioColors.PureWhite, checkedTrackColor = palette.accentFill),
            )
        }
    }
}

@Composable
private fun DetailAndColorDrawerContent(
    options: ExportOptions,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
) {
    val palette = LocalStudioPalette.current
    var subTab by remember { mutableIntStateOf(0) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.tabEnhance, subTab == 0, { subTab = 0 }, Modifier.weight(1f))
        ChoiceChip(strings.tabColor, subTab == 1, { subTab = 1 }, Modifier.weight(1f))
    }

    if (subTab == 0) {
        StudioSlider(strings.deblock, options.deblockStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, deblockStrength = v) } }, defaultValue = 0.12f)
        StudioSlider(strings.denoise, options.denoiseStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, denoiseStrength = v) } }, defaultValue = 0.18f)
        StudioSlider(strings.detailCas, options.detailStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, detailStrength = v) } }, defaultValue = 0.68f)
        StudioSlider(strings.clarity, options.clarityStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, clarityStrength = v) } }, defaultValue = 0.34f)
        StudioSlider(strings.vibrance, options.vibranceStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, vibranceStrength = v) } }, defaultValue = 0.16f)
        StudioSlider(strings.filmGrain, options.filmGrainStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, filmGrainStrength = v) } }, defaultValue = 0f)
        StudioSlider(strings.opticalGlow, options.opticalGlowStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, opticalGlowStrength = v) } }, defaultValue = 0f)
    } else {
        StudioSlider(strings.exposure, options.exposureStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, exposureStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
        StudioSlider(strings.warmth, options.warmthStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, warmthStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
        StudioSlider(strings.contrast, options.contrastStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, contrastStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0.10f)
        StudioSlider(strings.shadows, options.shadowsStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, shadowsStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.antiBandingLabel, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
            Switch(
                checked = options.antiBanding,
                onCheckedChange = { checked -> onUpdateOptions { it.copy(antiBanding = checked) } },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioColors.PureWhite, checkedTrackColor = palette.accentFill),
            )
        }
    }
}

@Composable
private fun AudioAndTrimDrawerContent(
    options: ExportOptions,
    source: VideoMetadata?,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onPickAudioTrack: () -> Unit,
    onClearAudioTrack: () -> Unit,
    onSeekPreview: (Long) -> Unit,
) {
    val palette = LocalStudioPalette.current

    if (source != null && source.durationMs > 1_000L) {
        TrimWaveformTimeline(
            source = source,
            trimStartMs = options.trimStartMs,
            trimEndMs = options.trimEndMs,
            strings = strings,
            onCommitTrim = { s, e -> onUpdateOptions { it.copy(trimStartMs = s, trimEndMs = e) } },
            onSeekPreview = onSeekPreview,
        )
    }

    // Add / Mix Audio Track
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.elevated)
            .border(0.5.dp, palette.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onPickAudioTrack)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.accentInk, modifier = Modifier.size(18.dp))
            Text(
                text = options.addedAudioName?.let { "\u2066$it\u2069" } ?: strings.addAudioTrack,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (options.addedAudioUriString != null) {
            IconButton(onClick = onClearAudioTrack, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = strings.removeAudio, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
            }
        }
    }

    if (options.addedAudioUriString != null && !options.muteAudio) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ChoiceChip(strings.mixAudio, !options.replaceOriginalAudio, { onUpdateOptions { it.copy(replaceOriginalAudio = false) } }, Modifier.weight(1f))
            ChoiceChip(strings.replaceOriginalAudio, options.replaceOriginalAudio, { onUpdateOptions { it.copy(replaceOriginalAudio = true) } }, Modifier.weight(1f))
        }
        if (!options.replaceOriginalAudio && source?.hasAudio == true) {
            StudioSlider(strings.originalVolumeLabel, options.originalAudioVolume, { v -> onUpdateOptions { it.copy(originalAudioVolume = v) } }, defaultValue = 1.0f)
        }
        StudioSlider(strings.addedAudioVolumeLabel, options.addedAudioVolume, { v -> onUpdateOptions { it.copy(addedAudioVolume = v) } }, defaultValue = 0.85f)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.keepAudio, !options.muteAudio, { onUpdateOptions { it.copy(muteAudio = false) } }, Modifier.weight(1f))
        ChoiceChip(strings.muteAudio, options.muteAudio, { onUpdateOptions { it.copy(muteAudio = true) } }, Modifier.weight(1f))
    }

    if (!options.muteAudio) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AudioQuality.entries.forEach { aq ->
                ChoiceChip(aq.label, options.audioQuality == aq, { onUpdateOptions { it.copy(audioQuality = aq) } }, Modifier.weight(1f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.audioNormalizeLabel, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
            Switch(
                checked = options.audioNormalize,
                onCheckedChange = { checked -> onUpdateOptions { it.copy(audioNormalize = checked) } },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioColors.PureWhite, checkedTrackColor = palette.accentFill),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputDrawerContent(
    options: ExportOptions,
    source: VideoMetadata?,
    capabilities: DeviceCapabilities,
    plan: ExportPlan?,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onRotateFrame: () -> Unit,
    onExportBundle: () -> Unit,
) {
    val palette = LocalStudioPalette.current

    Text(strings.platform, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlatformPreset.entries.forEach { preset ->
            ChoiceChip(preset.label, options.platform == preset, { onUpdateOptions { it.copy(platform = preset) } })
        }
    }

    Text(strings.postType, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExportOptions.allowedFormats(options.platform).forEach { format ->
            val title = when (format) {
                PostFormat.ORIGINAL -> strings.originalFormat
                PostFormat.REEL -> strings.reel
                PostFormat.FEED -> strings.feed
                PostFormat.STORY -> strings.story
                PostFormat.LANDSCAPE -> strings.landscape
            }
            ChoiceChip(title, options.postFormat == format, { onUpdateOptions { it.copy(postFormat = format) } })
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(strings.framing, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.accentSoft)
                .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onRotateFrame)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = strings.rotateFrame, tint = palette.accentInk, modifier = Modifier.size(14.dp))
            Text(
                text = if (options.rotationDegrees == 0) strings.rotateFrame else "${options.rotationDegrees}°",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentInk,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.contain, options.framing == FramingMode.CONTAIN, { onUpdateOptions { it.copy(framing = FramingMode.CONTAIN) } }, Modifier.weight(1f))
        ChoiceChip(strings.cover, options.framing == FramingMode.COVER, { onUpdateOptions { it.copy(framing = FramingMode.COVER) } }, Modifier.weight(1f))
    }

    val blockReason = capabilities.fourKBlockReason(options.platform)
    val allow4k = blockReason == FourKBlockReason.NONE
    val allowHevc = capabilities.supportsHevcFor(options.resolution)

    Text(strings.resolution, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.originalFormat, options.resolution == OutputResolution.SOURCE, { onUpdateOptions { it.copy(resolution = OutputResolution.SOURCE) } }, Modifier.weight(1f))
        ChoiceChip("1080p", options.resolution == OutputResolution.FHD_1080P, { onUpdateOptions { it.copy(resolution = OutputResolution.FHD_1080P) } }, Modifier.weight(1f))
        ChoiceChip("4K", options.resolution == OutputResolution.UHD_4K, { onUpdateOptions { it.copy(resolution = OutputResolution.UHD_4K) } }, Modifier.weight(1f), enabled = allow4k)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip("H.264", options.codec == VideoCodecChoice.H264, { onUpdateOptions { it.copy(codec = VideoCodecChoice.H264) } }, Modifier.weight(1f))
        ChoiceChip("HEVC", options.codec == VideoCodecChoice.HEVC, { onUpdateOptions { it.copy(codec = VideoCodecChoice.HEVC) } }, Modifier.weight(1f), enabled = allowHevc)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.fpsSource, options.targetFps == TargetFps.SOURCE, { onUpdateOptions { it.copy(targetFps = TargetFps.SOURCE) } }, Modifier.weight(1f))
        ChoiceChip(strings.fps30, options.targetFps == TargetFps.FPS_30, { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_30) } }, Modifier.weight(1f))
        ChoiceChip(strings.fps60, options.targetFps == TargetFps.FPS_60, { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_60) } }, Modifier.weight(1f))
    }

    if (source?.isHdr == true) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ChoiceChip(strings.hdrToneMapSdr, !options.keepHdr, { onUpdateOptions { it.copy(keepHdr = false) } }, Modifier.weight(1f))
            ChoiceChip(strings.hdrKeepOriginal, options.keepHdr, { onUpdateOptions { it.copy(keepHdr = true) } }, Modifier.weight(1f))
        }
    }

    if (plan != null) {
        val estMb = (plan.estimatedBytes / (1024.0 * 1024.0)).coerceAtLeast(0.1)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(strings.estimatedSize, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Text("\u2066~%.1f MB\u2069".format(estMb), style = MaterialTheme.typography.labelMedium, color = palette.textPrimary, fontWeight = FontWeight.Bold)
        }
    }

    if (source != null) {
        OutlinedButton(
            onClick = onExportBundle,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
        ) {
            Text(strings.bundleExport, style = MaterialTheme.typography.labelSmall, color = palette.accentInk, fontWeight = FontWeight.Bold)
        }
    }
}
