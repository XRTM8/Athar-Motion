package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.ChoiceChip
import com.xrtm8.atharmotion.ui.components.StudioSlider
import com.xrtm8.atharmotion.ui.components.TrimWaveformTimeline
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

@Composable
internal fun AudioAndTrimDrawerContent(
    options: ExportOptions,
    source: VideoMetadata?,
    strings: StudioStrings,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onPickAudioTrack: () -> Unit,
    onClearAudioTrack: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSetImageDurationMs: (Long) -> Unit = {},
    onAddExtraClip: () -> Unit = {},
    onRemoveExtraClip: (Int) -> Unit = {},
) {
    val palette = LocalStudioPalette.current
    var subTab by remember { mutableIntStateOf(0) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(
            label = if (strings.isArabic) "القص والمقاطع" else "Trim & Clips",
            selected = subTab == 0,
            onClick = { subTab = 0 },
            modifier = Modifier.weight(1f),
        )
        ChoiceChip(
            label = if (strings.isArabic) "الصوت والموسيقى" else "Audio & Music",
            selected = subTab == 1,
            onClick = { subTab = 1 },
            modifier = Modifier.weight(1f),
        )
    }

    if (subTab == 0) {
    if (source != null && source.isImageSource) {
        val currentSec = ((options.trimEndMs ?: source.durationMs).coerceIn(1_000L, 60_000L) / 1000f)
        Text(
            text = if (strings.isArabic) "مدة مقطع الصورة (${currentSec.toInt()} ث)" else "Image Clip Duration (${currentSec.toInt()}s)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(3_000L, 5_000L, 10_000L, 15_000L, 30_000L).forEach { durMs ->
                val sec = (durMs / 1000L).toInt()
                ChoiceChip(
                    label = if (strings.isArabic) "${sec}ث" else "${sec}s",
                    selected = kotlin.math.abs(currentSec - sec) < 0.5f,
                    onClick = { onSetImageDurationMs(durMs) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        StudioSlider(
            title = if (strings.isArabic) "المدة بالثواني (${currentSec.roundToInt()}ث)" else "Duration (${currentSec.roundToInt()}s)",
            value = currentSec,
            onValueChange = { s -> onSetImageDurationMs((s.roundToLong().coerceIn(1L, 60L)) * 1_000L) },
            step = 1f,
            valueRange = 1f..60f,
            defaultValue = 5f,
            valueFormatter = { s -> if (strings.isArabic) "${s.roundToInt()}ث" else "${s.roundToInt()}s" },
        )
    } else if (source != null && source.durationMs > 1_000L) {
        TrimWaveformTimeline(
            source = source,
            trimStartMs = options.trimStartMs,
            trimEndMs = options.trimEndMs,
            strings = strings,
            onCommitTrim = { s, e -> onUpdateOptions { it.copy(trimStartMs = s, trimEndMs = e) } },
            onSeekPreview = onSeekPreview,
        )
    }

    OutlinedButton(
        onClick = onAddExtraClip,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            text = if (strings.isArabic) "دمج مقطع إضافي (فيديو / صورة)" else "Append Extra Clip (Video / Image)",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 6.dp),
        )
    }

    if (options.extraClips.isNotEmpty()) {
        options.extraClips.forEachIndexed { idx, clip ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.elevated)
                    .border(0.5.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${idx + 2}. \u2066${clip.name}\u2069 (${com.xrtm8.atharmotion.ui.components.formatMs(clip.durationMs)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onRemoveExtraClip(idx) }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove clip", tint = palette.textSecondary, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
    } else {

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
        StudioSlider(strings.addedAudioVolumeLabel, options.addedAudioVolume, { v -> onUpdateOptions { it.copy(addedAudioVolume = v) } }, defaultValue = 0.85f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.audioStartOffsetLabel, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceChip(
                    label = "-5s",
                    selected = false,
                    enabled = options.addedAudioStartMs > 0L,
                    onClick = {
                        onUpdateOptions { it.copy(addedAudioStartMs = (it.addedAudioStartMs - 5_000L).coerceAtLeast(0L)) }
                    },
                )
                Text(
                    text = com.xrtm8.atharmotion.ui.components.formatMs(options.addedAudioStartMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentInk,
                )
                ChoiceChip(
                    label = "+5s",
                    selected = false,
                    onClick = {
                        onUpdateOptions { it.copy(addedAudioStartMs = it.addedAudioStartMs + 5_000L) }
                    },
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.keepAudio, !options.muteAudio, { onUpdateOptions { it.copy(muteAudio = false) } }, Modifier.weight(1f))
        ChoiceChip(strings.muteAudio, options.muteAudio, { onUpdateOptions { it.copy(muteAudio = true) } }, Modifier.weight(1f))
    }

    if (!options.muteAudio) {
        if (source?.hasAudio == true && (options.addedAudioUriString == null || !options.replaceOriginalAudio)) {
            StudioSlider(strings.originalVolumeLabel, options.originalAudioVolume, { v -> onUpdateOptions { it.copy(originalAudioVolume = v) } }, defaultValue = 1.0f)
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
                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accentFill),
            )
        }
    }
    }
}
