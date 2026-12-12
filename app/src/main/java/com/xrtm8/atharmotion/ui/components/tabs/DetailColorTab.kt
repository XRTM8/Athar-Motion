package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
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

private data class ColorParamSpec(
    val title: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
    val isBipolar: Boolean = false,
    val step: Float = 0.05f,
    val defaultVal: Float = 0f,
    val apply: (ExportOptions, Float) -> ExportOptions,
)

@Composable
internal fun DetailAndColorDrawerContent(
    options: ExportOptions,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
) {
    val palette = LocalStudioPalette.current
    var subTab by remember { mutableIntStateOf(0) }
    var selectedParamIdx by remember(subTab) { mutableIntStateOf(0) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.tabEnhance, subTab == 0, { subTab = 0 }, Modifier.weight(1f))
        ChoiceChip(strings.tabColor, subTab == 1, { subTab = 1 }, Modifier.weight(1f))
        ChoiceChip(if (strings.isArabic) "تأثيرات" else "FX", subTab == 2, { subTab = 2 }, Modifier.weight(1f))
    }

    val params = when (subTab) {
        0 -> listOf(
            ColorParamSpec(strings.detailCas, options.detailStrength, defaultVal = 0.68f) { o, v -> o.copy(detailStrength = v) },
            ColorParamSpec(strings.clarity, options.clarityStrength, defaultVal = 0.34f) { o, v -> o.copy(clarityStrength = v) },
            ColorParamSpec(strings.vibrance, options.vibranceStrength, defaultVal = 0.16f) { o, v -> o.copy(vibranceStrength = v) },
            ColorParamSpec(strings.denoise, options.denoiseStrength, defaultVal = 0.18f) { o, v -> o.copy(denoiseStrength = v) },
            ColorParamSpec(strings.deblock, options.deblockStrength, defaultVal = 0.12f) { o, v -> o.copy(deblockStrength = v) },
            ColorParamSpec(strings.filmGrain, options.filmGrainStrength) { o, v -> o.copy(filmGrainStrength = v) },
            ColorParamSpec(strings.opticalGlow, options.opticalGlowStrength) { o, v -> o.copy(opticalGlowStrength = v) },
        )
        1 -> listOf(
            ColorParamSpec(strings.exposure, options.exposureStrength, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(exposureStrength = v) },
            ColorParamSpec(strings.contrast, options.contrastStrength, -1f..1f, true, 0.08f, 0.10f) { o, v -> o.copy(contrastStrength = v) },
            ColorParamSpec(strings.warmth, options.warmthStrength, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(warmthStrength = v) },
            ColorParamSpec(strings.shadows, options.shadowsStrength, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(shadowsStrength = v) },
            ColorParamSpec(if (strings.isArabic) "دفء الظلال" else "Shadow Tone", options.shadowWarmth, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(shadowWarmth = v) },
            ColorParamSpec(if (strings.isArabic) "صبغة الوسط" else "Midtone Tint", options.midtoneTint, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(midtoneTint = v) },
            ColorParamSpec(if (strings.isArabic) "دفء الإضاءات" else "Highlight Tone", options.highlightWarmth, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(highlightWarmth = v) },
        )
        else -> listOf(
            ColorParamSpec(if (strings.isArabic) "تظليل الحواف" else "Vignette", options.vignetteStrength) { o, v -> o.copy(vignetteStrength = v) },
            ColorParamSpec(if (strings.isArabic) "زجاج مموّج" else "Fluted Glass", options.flutedGlassStrength) { o, v -> o.copy(flutedGlassStrength = v) },
            ColorParamSpec(if (strings.isArabic) "تشويش رقمي" else "Glitch", options.glitchStrength) { o, v -> o.copy(glitchStrength = v) },
            ColorParamSpec(if (strings.isArabic) "تلوين الظلال" else "Split Tone", options.splitToneWarmth, -1f..1f, true, 0.08f, 0f) { o, v -> o.copy(splitToneWarmth = v) },
        )
    }

    val active = params.getOrElse(selectedParamIdx) { params.first() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        params.forEachIndexed { idx, spec ->
            ChoiceChip(
                label = spec.title,
                selected = idx == selectedParamIdx,
                onClick = { selectedParamIdx = idx },
            )
        }
    }

    StudioSlider(
        title = active.title,
        value = active.value,
        onValueChange = { v ->
            onUpdateOptions { opts ->
                active.apply(opts.copy(preset = EnhancementPreset.CUSTOM, activeCustomPresetId = null), v)
            }
        },
        valueRange = active.range,
        isBipolar = active.isBipolar,
        step = active.step,
        defaultValue = active.defaultVal,
    )

    if (subTab == 1) {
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
