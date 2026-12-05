package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.ChoiceChip
import com.xrtm8.atharmotion.ui.components.StudioSlider
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

@Composable
internal fun DetailAndColorDrawerContent(
    options: ExportOptions,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
) {
    val palette = LocalStudioPalette.current
    var subTab by remember { mutableIntStateOf(0) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.tabEnhance, subTab == 0, { subTab = 0 }, Modifier.weight(1f))
        ChoiceChip(strings.tabColor, subTab == 1, { subTab = 1 }, Modifier.weight(1f))
        ChoiceChip(if (strings.isArabic) "تأثيرات" else "FX", subTab == 2, { subTab = 2 }, Modifier.weight(1f))
    }

    AnimatedContent(
        targetState = subTab,
        transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
        label = "detail_color_subtab",
    ) { activeSub ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (activeSub == 0) {
                StudioSlider(strings.deblock, options.deblockStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, deblockStrength = v) } }, defaultValue = 0.12f)
                StudioSlider(strings.denoise, options.denoiseStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, denoiseStrength = v) } }, defaultValue = 0.18f)
                StudioSlider(strings.detailCas, options.detailStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, detailStrength = v) } }, defaultValue = 0.68f)
                StudioSlider(strings.clarity, options.clarityStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, clarityStrength = v) } }, defaultValue = 0.34f)
                StudioSlider(strings.vibrance, options.vibranceStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, vibranceStrength = v) } }, defaultValue = 0.16f)
                StudioSlider(strings.filmGrain, options.filmGrainStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, filmGrainStrength = v) } }, defaultValue = 0f)
                StudioSlider(strings.opticalGlow, options.opticalGlowStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, opticalGlowStrength = v) } }, defaultValue = 0f)
            } else if (activeSub == 1) {
                StudioSlider(strings.exposure, options.exposureStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, exposureStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
                StudioSlider(strings.warmth, options.warmthStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, warmthStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
                StudioSlider(strings.contrast, options.contrastStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, contrastStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0.10f)
                StudioSlider(strings.shadows, options.shadowsStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, shadowsStrength = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "دفء الظلال" else "Shadow Tone", options.shadowWarmth, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, shadowWarmth = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "صبغة الوسط (Tint)" else "Midtone Tint", options.midtoneTint, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, midtoneTint = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "دفء الإضاءات" else "Highlight Tone", options.highlightWarmth, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, highlightWarmth = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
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
            } else {
                StudioSlider(if (strings.isArabic) "تظليل الحواف (Vignette)" else "Vignette", options.vignetteStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, vignetteStrength = v) } }, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "زجاج مموّج (Fluted Glass)" else "Fluted Glass", options.flutedGlassStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, flutedGlassStrength = v) } }, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "تشويش رقمي (Glitch)" else "Glitch / RGB Shift", options.glitchStrength, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, glitchStrength = v) } }, defaultValue = 0f)
                StudioSlider(if (strings.isArabic) "تلوين الظلال والإضاءات" else "Split Tone", options.splitToneWarmth, { v -> onUpdateOptions { it.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null, splitToneWarmth = v) } }, valueRange = -1f..1f, isBipolar = true, step = 0.08f, defaultValue = 0f)
            }
        }
    }
}
