package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.model.AudioQuality
import com.xrtm8.atharmotion.model.CinemaMaskMode
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.FourKBlockReason
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PlatformPreset
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.QualityMode
import com.xrtm8.atharmotion.model.TargetFps
import com.xrtm8.atharmotion.model.VideoCodecChoice
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.ChoiceChip
import com.xrtm8.atharmotion.ui.components.StudioSlider
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutputDrawerContent(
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
    var outputSubTab by remember { mutableIntStateOf(0) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(
            label = if (strings.isArabic) "المقاس والجودة" else "Format & Quality",
            selected = outputSubTab == 0,
            onClick = { outputSubTab = 0 },
            modifier = Modifier.weight(1f),
        )
        ChoiceChip(
            label = if (strings.isArabic) "القناع والحركة" else "Mask & Motion",
            selected = outputSubTab == 1,
            onClick = { outputSubTab = 1 },
            modifier = Modifier.weight(1f),
        )
    }

    if (outputSubTab == 0) {

    Text(strings.platform, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlatformPreset.entries.forEach { preset ->
            ChoiceChip(preset.label, options.platform == preset, { onUpdateOptions { it.copy(platform = preset) } })
        }
    }

    Text(strings.postType, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (options.flipHorizontal) palette.accentFill else palette.accentSoft)
                    .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable { onUpdateOptions { it.copy(flipHorizontal = !it.flipHorizontal) } }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(
                    Icons.Rounded.Flip,
                    contentDescription = strings.flipHorizontalLabel,
                    tint = if (options.flipHorizontal) palette.onAccent else palette.accentInk,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = strings.flipHorizontalLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (options.flipHorizontal) palette.onAccent else palette.accentInk,
                    fontWeight = FontWeight.Bold,
                )
            }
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
    if (!allow4k) {
        Text(
            text = if (blockReason == FourKBlockReason.PLATFORM_LIMIT) strings.fourKBlockedPlatform else strings.fourKBlockedDevice,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
        )
    }

    Text(strings.qualityMode, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.maximum, options.quality == QualityMode.MAXIMUM, { onUpdateOptions { it.copy(quality = QualityMode.MAXIMUM) } }, Modifier.weight(1f))
        ChoiceChip(strings.balanced, options.quality == QualityMode.BALANCED, { onUpdateOptions { it.copy(quality = QualityMode.BALANCED) } }, Modifier.weight(1f))
        ChoiceChip(strings.compact, options.quality == QualityMode.COMPACT, { onUpdateOptions { it.copy(quality = QualityMode.COMPACT) } }, Modifier.weight(1f))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip("H.264", options.codec == VideoCodecChoice.H264, { onUpdateOptions { it.copy(codec = VideoCodecChoice.H264) } }, Modifier.weight(1f))
        ChoiceChip("HEVC", options.codec == VideoCodecChoice.HEVC, { onUpdateOptions { it.copy(codec = VideoCodecChoice.HEVC) } }, Modifier.weight(1f), enabled = allowHevc)
    }

    if (!options.muteAudio) {
        Text(strings.audioQualityLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AudioQuality.entries.forEach { aq ->
                ChoiceChip(aq.label, options.audioQuality == aq, { onUpdateOptions { it.copy(audioQuality = aq) } }, Modifier.weight(1f))
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(strings.fpsSource, options.targetFps == TargetFps.SOURCE, { onUpdateOptions { it.copy(targetFps = TargetFps.SOURCE) } }, Modifier.weight(1f))
        ChoiceChip(strings.fps30, options.targetFps == TargetFps.FPS_30, { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_30) } }, Modifier.weight(1f))
        ChoiceChip(strings.fps60, options.targetFps == TargetFps.FPS_60, { onUpdateOptions { it.copy(targetFps = TargetFps.FPS_60) } }, Modifier.weight(1f))
    }

    Text(strings.speedLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(0.5f to "0.5x", 1.0f to "1.0x", 1.5f to "1.5x", 2.0f to "2.0x").forEach { (spd, label) ->
            ChoiceChip(
                label = label,
                selected = kotlin.math.abs(options.playbackSpeed - spd) < 0.05f,
                onClick = { onUpdateOptions { it.copy(playbackSpeed = spd) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
    } else {

    Text(if (strings.isArabic) "أقنعة الظل والإضاءة" else "Light & Shadow Masks", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        com.xrtm8.atharmotion.model.AtmosphereMask.entries.forEach { mask ->
            val selected = options.atmosphereMask == mask
            val thumbBmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
                initialValue = null,
                mask.assetName,
            ) {
                value = mask.assetName?.let { name ->
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            context.assets.open("masks/thumbs/$name").use { stream ->
                                android.graphics.BitmapFactory.decodeStream(stream)
                            }
                        }.getOrNull()
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .width(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.accentSoft else palette.elevated)
                    .border(if (selected) 1.dp else 0.5.dp, if (selected) palette.accentFill else palette.border, RoundedCornerShape(10.dp))
                    .clickable { onUpdateOptions { it.copy(atmosphereMask = mask) } }
                    .padding(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.canvas),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = thumbBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = mask.labelEn,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp),
                        )
                    } else {
                        Text(
                            text = "∅",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
                Text(
                    text = if (strings.isArabic) mask.labelAr else mask.labelEn,
                    color = if (selected) palette.accentInk else palette.textPrimary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (options.atmosphereMask != com.xrtm8.atharmotion.model.AtmosphereMask.NONE) {
        StudioSlider(
            title = if (strings.isArabic) "شدة القناع" else "Mask Opacity",
            value = options.atmosphereMaskOpacity,
            onValueChange = { v -> onUpdateOptions { it.copy(atmosphereMaskOpacity = v.coerceIn(0.1f, 1.0f)) } },
            valueRange = 0.1f..1.0f,
            defaultValue = 0.70f,
        )
    }

    Text(if (strings.isArabic) "زخارف ونقوش هندسية" else "Geometric Patterns", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.xrtm8.atharmotion.model.ProceduralPattern.entries.forEach { pat ->
            ChoiceChip(
                label = if (strings.isArabic) pat.labelAr else pat.labelEn,
                selected = options.proceduralPattern == pat,
                onClick = { onUpdateOptions { it.copy(proceduralPattern = pat) } },
            )
        }
    }
    if (options.proceduralPattern != com.xrtm8.atharmotion.model.ProceduralPattern.NONE) {
        StudioSlider(
            title = if (strings.isArabic) "شفافية الزخرفة" else "Pattern Opacity",
            value = options.proceduralPatternAlpha,
            onValueChange = { v -> onUpdateOptions { it.copy(proceduralPatternAlpha = v.coerceIn(0.05f, 1.0f)) } },
            valueRange = 0.05f..1.0f,
            defaultValue = 0.25f,
        )
    }

    Text(if (strings.isArabic) "حركة الكاميرا" else "Camera Motion", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.xrtm8.atharmotion.model.KenBurnsMode.entries.forEach { mode ->
            ChoiceChip(
                label = if (strings.isArabic) mode.labelAr else mode.labelEn,
                selected = options.kenBurnsMode == mode,
                onClick = { onUpdateOptions { it.copy(kenBurnsMode = mode) } },
            )
        }
    }

    Text(if (strings.isArabic) "القناع السينمائي" else "Cinema Mask", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CinemaMaskMode.entries.forEach { mask ->
            ChoiceChip(
                label = if (strings.isArabic) mask.labelAr else mask.labelEn,
                selected = options.cinemaMaskMode == mask,
                onClick = { onUpdateOptions { it.copy(cinemaMaskMode = mask) } },
            )
        }
    }

    StudioSlider(
        title = if (strings.isArabic) "تدرج تغميق الخلفية (Scrim)" else "Gradient Scrim",
        value = options.gradientScrimStrength,
        onValueChange = { v -> onUpdateOptions { it.copy(gradientScrimStrength = v) } },
        defaultValue = 0f,
    )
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
