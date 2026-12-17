package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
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
    onSendToAtharStudio: () -> Unit = {},
    onDetachAtharOverlay: () -> Unit = {},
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.elevated)
                    .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable { onExportAthar() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (strings.isArabic) "تصدير .athar" else "Export .athar",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
            }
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
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentFill, contentColor = palette.onAccent),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(strings.save, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    val filmPresets = remember {
        listOf(
            EnhancementPreset.NATURAL to listOf(Color(0xFF475569), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
            EnhancementPreset.SOCIAL_POP to listOf(Color(0xFF2563EB), Color(0xFFEC4899), Color(0xFFF59E0B)),
            EnhancementPreset.CRISP_TEXT to listOf(Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFFF8FAFC)),
            EnhancementPreset.LOW_LIGHT to listOf(Color(0xFF1E1B4B), Color(0xFF4338CA), Color(0xFF818CF8)),
            EnhancementPreset.CINEMA to listOf(Color(0xFF0F766E), Color(0xFF1E293B), Color(0xFFD97706)),
            EnhancementPreset.KODAK_GOLD to listOf(Color(0xFF78350F), Color(0xFFD97706), Color(0xFFFDE68A)),
            EnhancementPreset.CINESTILL_800T to listOf(Color(0xFF0E7490), Color(0xFF164E63), Color(0xFFFB7185)),
            EnhancementPreset.BW_NOIR to listOf(Color(0xFF09090B), Color(0xFF52525B), Color(0xFFFAFAFA)),
        )
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(filmPresets, key = { it.first.name }) { (preset, swatchColors) ->
            val selected = options.preset == preset
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(min = 84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.accentSoft else palette.elevated)
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, palette.accentFill, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onApplyPreset(preset) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.horizontalGradient(swatchColors)),
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = strings.presetLabel(preset),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (options.preset == EnhancementPreset.CUSTOM && options.activeCustomPresetId == null) {
            item(key = "CUSTOM") {
                ChoiceChip(label = strings.presetCustom, selected = true, onClick = {})
            }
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
                        color = palette.textPrimary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                    IconButton(onClick = { onDeleteCustomPreset(custom.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.deletePreset, tint = palette.textSecondary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.canvas)
            .border(0.5.dp, palette.border.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val casPct = (options.detailStrength * 100f).toInt()
        val deblockPct = (options.deblockStrength * 100f).toInt()
        val denoisePct = (options.denoiseStrength * 100f).toInt()
        val clarityPct = (options.clarityStrength * 100f).toInt()
        Text(
            text = if (strings.isArabic) {
                "CAS $casPct% · تكتل $deblockPct% · ضوضاء $denoisePct% · وضوح $clarityPct%"
            } else {
                "CAS $casPct% · Deblock $deblockPct% · Denoise $denoisePct% · Clarity $clarityPct%"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (options.atharOverlayPath != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.elevated)
                .border(0.75.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accentFill),
            )
            IconButton(onClick = onDetachAtharOverlay, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Detach .athar", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}
