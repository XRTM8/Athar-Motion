package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.QualityMode
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.ChoiceChip
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetsDrawerContent(
    options: ExportOptions,
    customPresets: List<CustomPreset>,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onApplyPreset: (EnhancementPreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onExportAthar: () -> Unit = {},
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
            EnhancementPreset.KODAK_GOLD,
            EnhancementPreset.CINESTILL_800T,
            EnhancementPreset.BW_NOIR,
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
                text = "${strings.atharOverlayLabel}${options.atharProjectTitle?.let { " · \u2066$it\u2069" } ?: ""}",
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

    OutlinedButton(
        onClick = onExportAthar,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (strings.isArabic) "تصدير كمشروع .athar" else "Export as .athar Template",
            style = MaterialTheme.typography.labelSmall,
            color = palette.accentInk,
            fontWeight = FontWeight.Bold,
        )
    }
}
