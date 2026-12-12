package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.engine.VideoFontManager
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.model.VideoTextLayer
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.ChoiceChip
import com.xrtm8.atharmotion.ui.components.StudioSlider
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors
import java.util.UUID

@Composable
internal fun TextLayersDrawerContent(
    options: ExportOptions,
    source: VideoMetadata?,
    selectedTextLayerId: String?,
    strings: StudioStrings,
    onSelectTextLayer: (String?) -> Unit,
    onImportFont: () -> Unit,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onDetachAtharOverlay: () -> Unit = {},
) {
    val context = LocalContext.current
    val palette = LocalStudioPalette.current
    val layers = options.textLayers
    val activeLayer = layers.firstOrNull { it.id == selectedTextLayerId } ?: layers.firstOrNull()
    val fonts = VideoFontManager.listAvailableFonts(context)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (strings.isArabic) "Ø·Ø¨Ù‚Ø§Øª Ø§Ù„Ù†Øµ" else "Text Layers",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.elevated)
                    .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable(onClick = onImportFont)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Rounded.FontDownload, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                Text(
                    text = if (strings.isArabic) "Ø§Ø³ØªÙŠØ±Ø§Ø¯ Ø®Ø·" else "Font",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.accentFill)
                    .clickable {
                        val created = VideoTextLayer(
                            text = if (strings.isArabic) "Ø§ÙƒØªØ¨ Ù†ØµÙƒ Ù‡Ù†Ø§" else "Your text here",
                        )
                        onUpdateOptions { it.copy(textLayers = it.textLayers + created) }
                        onSelectTextLayer(created.id)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = StudioColors.PureWhite, modifier = Modifier.size(14.dp))
                Text(
                    text = if (strings.isArabic) "Ø¥Ø¶Ø§ÙØ© Ù†Øµ" else "Add Text",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.PureWhite,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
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
                text = "${strings.atharOverlayLabel}${options.atharProjectTitle?.let { " Â· \u2066$it\u2069" } ?: ""}",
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
            IconButton(onClick = onDetachAtharOverlay, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = palette.danger, modifier = Modifier.size(16.dp))
            }
        }
    }

    if (layers.isEmpty()) {
        Text(
            text = if (strings.isArabic) {
                "Ø£Ø¶Ù Ù†ØµØ§Ù‹ Ø¹Ø±Ø¨ÙŠØ§Ù‹ Ø£Ùˆ Ø¥Ù†Ø¬Ù„ÙŠØ²ÙŠØ§Ù‹ ÙÙˆÙ‚ Ø§Ù„ÙÙŠØ¯ÙŠÙˆØŒ ÙˆØ§Ø³Ø­Ø¨Ù‡ Ù„Ù„Ù…ÙƒØ§Ù† Ø§Ù„Ù…Ø·Ù„ÙˆØ¨ Ù…Ø¹ Ø®Ø·ÙˆØ· Ø§Ù„Ù…Ø­Ø§Ø°Ø§Ø©."
            } else {
                "Add text overlays above your video and drag them into position with snap guides."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        layers.forEach { layer ->
            val selected = layer.id == activeLayer?.id
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.accentSoft else palette.elevated)
                    .border(if (selected) 1.dp else 0.5.dp, if (selected) palette.accentFill else palette.border, RoundedCornerShape(10.dp))
                    .clickable { onSelectTextLayer(layer.id) }
                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = layer.text.lineSequence().firstOrNull().orEmpty().take(14).ifBlank { "Text" },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.accentInk else palette.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                IconButton(
                    onClick = {
                        onUpdateOptions { opts ->
                            opts.copy(textLayers = opts.textLayers.filterNot { it.id == layer.id })
                        }
                        if (selected) onSelectTextLayer(null)
                    },
                    modifier = Modifier.size(22.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = palette.textSecondary, modifier = Modifier.size(13.dp))
                }
            }
        }
    }

    val current = activeLayer ?: return
    fun updateActive(transform: (VideoTextLayer) -> VideoTextLayer) {
        onUpdateOptions { opts ->
            opts.copy(textLayers = opts.textLayers.map { if (it.id == current.id) transform(it) else it })
        }
    }

    val prefs = remember(context) { com.xrtm8.atharmotion.data.PreferencesStore(context) }
    var favoriteFonts by remember { mutableStateOf(prefs.loadFavoriteFonts()) }
    val sortedFonts = remember(fonts, favoriteFonts) {
        fonts.sortedByDescending { it.key in favoriteFonts }
    }

    var showTextEditorDialog by remember(current.id) { mutableStateOf(false) }
    var showFontBrowserDialog by remember { mutableStateOf(false) }
    var showColorPickerDialog by remember(current.id) { mutableStateOf(false) }
    var fontSearchQuery by remember { mutableStateOf("") }
    var draftText by remember(current.id, current.text) { mutableStateOf(current.text) }

    if (showColorPickerDialog) {
        TextColorPickerDialog(current.id, current.colorArgb, strings, onApply = { argb -> updateActive { it.copy(colorArgb = argb) }; showColorPickerDialog = false }, onDismiss = { showColorPickerDialog = false })
    }
    if (showFontBrowserDialog) {
        FontBrowserDialog(sortedFonts, current.fontKey, favoriteFonts, strings, onSelectFont = { key -> updateActive { it.copy(fontKey = key) }; showFontBrowserDialog = false }, onToggleFavorite = { key -> val next = if (key in favoriteFonts) favoriteFonts - key else favoriteFonts + key; favoriteFonts = next; prefs.saveFavoriteFonts(next) }, onDismiss = { showFontBrowserDialog = false })
    }
    if (showTextEditorDialog) {
        TextEditorDialog(current.text, strings, onApply = { text -> updateActive { it.copy(text = text) } }, onDismiss = { showTextEditorDialog = false })
    }

    // Athar-matched "ØªØ¹Ø¯ÙŠÙ„ Ø§Ù„Ù†Øµ ÙˆØ§Ù„ØªØ´ÙƒÙŠÙ„" pill button
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.elevated)
            .border(0.75.dp, palette.borderActive, RoundedCornerShape(12.dp))
            .clickable {
                draftText = current.text
                showTextEditorDialog = true
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = palette.accentInk,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (strings.isArabic) "ØªØ¹Ø¯ÙŠÙ„ Ø§Ù„Ù†Øµ ÙˆØ§Ù„ØªØ´ÙƒÙŠÙ„" else "Edit Text",
                color = palette.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = current.text.lineSequence().firstOrNull().orEmpty().take(16).ifBlank { "..." },
            color = palette.accentInk,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    // Athar-matched Font Preview Cards + "All Fonts" button
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (strings.isArabic) "Ø§Ù„Ø®Ø· Ø§Ù„Ø¹Ø±Ø¨ÙŠ" else "Font",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
        )
        Text(
            text = if (strings.isArabic) "ÙƒØ§ÙØ© Ø§Ù„Ø®Ø·ÙˆØ· (${fonts.size})" else "All Fonts (${fonts.size})",
            color = palette.accentInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showFontBrowserDialog = true }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sortedFonts.forEach { font ->
            val selected = current.fontKey == font.key
            val fontFamily = remember(font.key) {
                FontFamily(VideoFontManager.resolveTypeface(context, font.key))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(106.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) palette.accentFill else palette.elevated)
                    .border(
                        width = if (selected) 1.dp else 0.75.dp,
                        color = if (selected) palette.accentFill else palette.border,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { updateActive { it.copy(fontKey = font.key) } }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(
                    text = if (strings.isArabic) "Ø£Ø«Ø± ÙŠØ¨Ù‚Ù‰" else "Athar",
                    fontFamily = fontFamily,
                    color = if (selected) StudioColors.PureWhite else palette.textPrimary,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (strings.isArabic) font.displayNameAr else font.displayName,
                    color = if (selected) StudioColors.PureWhite.copy(alpha = 0.88f) else palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        com.xrtm8.atharmotion.model.TextAnimationMode.entries.forEach { anim ->
            ChoiceChip(
                label = if (strings.isArabic) anim.labelAr else anim.labelEn,
                selected = current.animationMode == anim,
                onClick = { updateActive { it.copy(animationMode = anim) } },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val swatches = listOf(
            0xFFFFFFFF.toInt(),
            0xFF111114.toInt(),
            0xFFF5C542.toInt(),
            0xFFE02447.toInt(),
            0xFF4CC9F0.toInt(),
            0xFF52D18C.toInt(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            swatches.forEach { argb ->
                val activeColor = current.colorArgb == argb
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(if (activeColor) 2.dp else 0.75.dp, if (activeColor) palette.accentFill else palette.border, CircleShape)
                        .clickable { updateActive { it.copy(colorArgb = argb) } },
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(palette.elevated)
                    .border(0.75.dp, palette.borderActive, CircleShape)
                    .clickable { showColorPickerDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accentInk, modifier = Modifier.size(14.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = { updateActive { it.copy(normX = 0.5f, normY = 0.5f, rotationDeg = 0f) } },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = palette.accentInk, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    val copyLayer = current.copy(id = UUID.randomUUID().toString(), normY = (current.normY + 0.08f).coerceAtMost(0.90f))
                    onUpdateOptions { it.copy(textLayers = it.textLayers + copyLayer) }
                    onSelectTextLayer(copyLayer.id)
                },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(
            label = if (strings.isArabic) "Ø¸Ù„" else "Shadow",
            selected = current.hasShadow,
            onClick = { updateActive { it.copy(hasShadow = !it.hasShadow) } },
            modifier = Modifier.weight(1f),
        )
        ChoiceChip(
            label = if (strings.isArabic) "Ø­Ø¯ÙˆØ¯" else "Stroke",
            selected = current.strokeWidthPx > 0.5f,
            onClick = { updateActive { it.copy(strokeWidthPx = if (it.strokeWidthPx > 0.5f) 0f else 3.5f) } },
            modifier = Modifier.weight(1f),
        )
        ChoiceChip(
            label = if (strings.isArabic) "ÙƒØ´ÙŠØ¯Ø© ${current.kashidaLevel}" else "Kashida ${current.kashidaLevel}",
            selected = current.kashidaLevel > 0,
            onClick = { updateActive { it.copy(kashidaLevel = (it.kashidaLevel + 1) % 4) } },
            modifier = Modifier.weight(1f),
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        ChoiceChip(
            label = if (strings.isArabic) "ØªÙˆØ§Ø²Ù† Ø§Ù„Ø£Ø³Ø·Ø±" else "Balance Lines",
            selected = current.balanceLines,
            onClick = { updateActive { it.copy(balanceLines = !it.balanceLines) } },
            modifier = Modifier.weight(1f),
        )
        ChoiceChip(
            label = if (strings.isArabic) {
                if (current.backdropAlpha > 0.01f) "Ø®Ù„ÙÙŠØ© ${(current.backdropAlpha * 100).toInt()}%" else "Ø®Ù„ÙÙŠØ© Ø²Ø¬Ø§Ø¬ÙŠØ©"
            } else {
                if (current.backdropAlpha > 0.01f) "Glass ${(current.backdropAlpha * 100).toInt()}%" else "Glass Pill"
            },
            selected = current.backdropAlpha > 0.01f,
            onClick = {
                updateActive {
                    val nextAlpha = when {
                        it.backdropAlpha < 0.05f -> 0.55f
                        it.backdropAlpha < 0.75f -> 0.85f
                        else -> 0f
                    }
                    it.copy(backdropAlpha = nextAlpha)
                }
            },
            modifier = Modifier.weight(1f),
        )
    }

    if (current.kashidaLevel > 0) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            com.xrtm8.atharmotion.model.KashidaMode.entries.forEach { mode ->
                ChoiceChip(
                    label = if (strings.isArabic) mode.labelAr else mode.labelEn,
                    selected = current.kashidaMode == mode,
                    onClick = { updateActive { it.copy(kashidaMode = mode) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Word-level Rich Text Highlighting
    val wordsList = remember(current.text) {
        current.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(10)
    }
    if (wordsList.size >= 2) {
        Text(
            text = if (strings.isArabic) "ØªÙ…ÙŠÙŠØ² ÙƒÙ„Ù…Ø© Ø¨Ù„ÙˆÙ†" else "Highlight Word",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val cycleColors = listOf(0xFFF5C542.toInt(), 0xFFE02447.toInt(), 0xFF4CC9F0.toInt(), 0xFF52D18C.toInt())
            wordsList.forEachIndexed { idx, w ->
                val existingSpan = current.spans.firstOrNull { it.wordIndex == idx }
                ChoiceChip(
                    label = w.take(10),
                    selected = existingSpan != null,
                    onClick = {
                        updateActive { layer ->
                            val curSpan = layer.spans.firstOrNull { it.wordIndex == idx }
                            val nextSpans = if (curSpan == null) {
                                layer.spans + com.xrtm8.atharmotion.model.TextWordSpan(idx, cycleColors.first(), 1.08f)
                            } else {
                                val nextIdx = cycleColors.indexOf(curSpan.colorArgb) + 1
                                val others = layer.spans.filterNot { it.wordIndex == idx }
                                if (nextIdx in cycleColors.indices) {
                                    others + curSpan.copy(colorArgb = cycleColors[nextIdx])
                                } else {
                                    others
                                }
                            }
                            layer.copy(spans = nextSpans)
                        }
                    },
                )
            }
        }
    }

    StudioSlider(
        title = if (strings.isArabic) "ØªØ¨Ø§Ø¹Ø¯ Ø§Ù„Ø£Ø³Ø·Ø±" else "Line Height",
        value = current.lineHeightMult,
        onValueChange = { v -> updateActive { it.copy(lineHeightMult = v.coerceIn(0.8f, 2.2f)) } },
        valueRange = 0.8f..2.2f,
        defaultValue = 1.15f,
    )
    StudioSlider(
        title = if (strings.isArabic) "ØªÙ‚ÙˆÙŠØ³ Ø§Ù„Ù†Øµ" else "Curve Text",
        value = current.curveAmount,
        onValueChange = { v -> updateActive { it.copy(curveAmount = v.coerceIn(-1f, 1f)) } },
        valueRange = -1f..1f,
        isBipolar = true,
        defaultValue = 0f,
    )

    StudioSlider(
        title = if (strings.isArabic) "Ø­Ø¬Ù… Ø§Ù„Ø®Ø·" else "Font Size",
        value = (current.fontSizeSp - 14f) / 50f,
        onValueChange = { v -> updateActive { it.copy(fontSizeSp = 14f + v * 50f) } },
        defaultValue = (28f - 14f) / 50f,
    )

    // Athar-matched 3x3 Text Placement Matrix
    Text(
        text = if (strings.isArabic) "Ø§Ù„Ù…ÙˆØ¶Ø¹ Ø§Ù„Ø³Ø±ÙŠØ¹" else "Quick Position",
        style = MaterialTheme.typography.labelMedium,
        color = palette.textSecondary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val yStops = listOf(0.18f, 0.50f, 0.82f)
        val xStops = listOf(0.22f, 0.50f, 0.78f)
        yStops.forEach { targetY ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                xStops.forEach { targetX ->
                    val isHere = kotlin.math.abs(current.normX - targetX) < 0.08f &&
                        kotlin.math.abs(current.normY - targetY) < 0.08f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isHere) palette.accentSoft else palette.elevated)
                            .border(
                                width = if (isHere) 1.dp else 0.5.dp,
                                color = if (isHere) palette.accentFill else palette.border,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { updateActive { it.copy(normX = targetX, normY = targetY) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isHere) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (isHere) palette.accentFill else palette.textMuted),
                        )
                    }
                }
            }
        }
    }

    StudioSlider(
        title = if (strings.isArabic) "Ø§Ù„Ø­Ø¬Ù… Ø§Ù„Ù†Ø³Ø¨ÙŠ" else "Scale",
        value = (current.scale - 0.5f) / 2.0f,
        onValueChange = { v -> updateActive { it.copy(scale = 0.5f + v * 2.0f) } },
        defaultValue = 0.25f,
    )

    if (source != null && source.durationMs > 2_000L) {
        val trimStart = options.trimStartMs.coerceAtLeast(0L)
        val trimEnd = (options.trimEndMs ?: source.durationMs).coerceAtLeast(trimStart)
        val clipDur = (trimEnd - trimStart).coerceAtLeast(0L)
        val firstEnd = 3_000L.coerceAtMost(clipDur)
        val lastStart = (clipDur - 3_000L).coerceAtLeast(0L)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ChoiceChip(
                label = if (strings.isArabic) "Ø·ÙˆØ§Ù„ Ø§Ù„Ù…Ù‚Ø·Ø¹" else "Full Clip",
                selected = current.startMs == 0L && current.endMs == null,
                onClick = { updateActive { it.copy(startMs = 0L, endMs = null) } },
                modifier = Modifier.weight(1f),
            )
            ChoiceChip(
                label = if (strings.isArabic) "Ø£ÙˆÙ„ 3 Ø«" else "First 3s",
                selected = current.startMs == 0L && current.endMs == firstEnd,
                onClick = { updateActive { it.copy(startMs = 0L, endMs = firstEnd) } },
                modifier = Modifier.weight(1f),
            )
            ChoiceChip(
                label = if (strings.isArabic) "Ø¢Ø®Ø± 3 Ø«" else "Last 3s",
                selected = current.endMs == null && current.startMs == lastStart && lastStart > 0L,
                onClick = { updateActive { it.copy(startMs = lastStart, endMs = null) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
