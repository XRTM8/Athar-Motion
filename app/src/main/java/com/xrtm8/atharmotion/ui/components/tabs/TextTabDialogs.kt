package com.xrtm8.atharmotion.ui.components.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.xrtm8.atharmotion.engine.StudioFontItem
import com.xrtm8.atharmotion.engine.VideoFontManager
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.StudioSlider
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

@Composable
internal fun TextColorPickerDialog(
    layerId: String,
    initialColorArgb: Int,
    strings: StudioStrings,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalStudioPalette.current
    val initialHsv = remember(initialColorArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColorArgb, it) }
    }
    var hue by remember(layerId) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(layerId) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(layerId) { mutableFloatStateOf(initialHsv[2]) }
    val previewArgb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (strings.isArabic) "لون النص المخصص" else "Custom Text Color",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(previewArgb))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
                )
                StudioSlider(
                    title = if (strings.isArabic) "درجة اللون" else "Hue",
                    value = hue / 360f,
                    onValueChange = { hue = (it * 360f).coerceIn(0f, 360f) },
                    defaultValue = 0f,
                )
                StudioSlider(
                    title = if (strings.isArabic) "التشبع" else "Saturation",
                    value = sat,
                    onValueChange = { sat = it.coerceIn(0f, 1f) },
                    defaultValue = 0.8f,
                )
                StudioSlider(
                    title = if (strings.isArabic) "الإضاءة" else "Brightness",
                    value = value,
                    onValueChange = { value = it.coerceIn(0.05f, 1f) },
                    defaultValue = 1f,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(previewArgb) }) {
                Text(if (strings.isArabic) "تطبيق" else "Apply", color = palette.accentInk, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        },
    )
}

@Composable
internal fun FontBrowserDialog(
    sortedFonts: List<StudioFontItem>,
    selectedFontKey: String,
    favoriteFonts: Set<String>,
    strings: StudioStrings,
    onSelectFont: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalStudioPalette.current
    var fontSearchQuery by remember { mutableStateOf("") }
    val filteredFonts = remember(sortedFonts, fontSearchQuery) {
        val q = fontSearchQuery.trim().lowercase()
        if (q.isBlank()) sortedFonts else sortedFonts.filter {
            it.displayName.lowercase().contains(q) || it.displayNameAr.contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (strings.isArabic) "كافة الخطوط العربية (${sortedFonts.size})" else "All Fonts (${sortedFonts.size})",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = fontSearchQuery,
                    onValueChange = { fontSearchQuery = it },
                    placeholder = { Text(if (strings.isArabic) "ابحث عن خط..." else "Search fonts...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filteredFonts.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pair.forEach { font ->
                                val selected = selectedFontKey == font.key
                                val isFav = font.key in favoriteFonts
                                val fontFamily = remember(font.key) {
                                    FontFamily(VideoFontManager.resolveTypeface(context, font.key))
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) palette.accentFill else palette.elevated)
                                        .border(0.75.dp, if (selected) palette.accentFill else palette.border, RoundedCornerShape(12.dp))
                                        .clickable { onSelectFont(font.key) }
                                        .padding(10.dp),
                                ) {
                                    IconButton(
                                        onClick = { onToggleFavorite(font.key) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            tint = if (isFav) Color(0xFFF5C542) else if (selected) StudioColors.PureWhite else palette.textMuted,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (strings.isArabic) "أثر يبقى" else "Athar",
                                            fontFamily = fontFamily,
                                            color = if (selected) StudioColors.PureWhite else palette.textPrimary,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = if (strings.isArabic) font.displayNameAr else font.displayName,
                                            color = if (selected) StudioColors.PureWhite.copy(alpha = 0.85f) else palette.textMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = palette.accentInk, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
internal fun TextEditorDialog(
    initialText: String,
    strings: StudioStrings,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalStudioPalette.current
    var draftText by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (strings.isArabic) "تعديل النص والتشكيل" else "Edit Text",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it.take(160) },
                    placeholder = { Text(if (strings.isArabic) "اكتب نصك هنا..." else "Type your text...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("َ", "ُ", "ِ", "ْ", "ّ", "ً", "ٌ", "ٍ", "ٰ", "ـ").forEach { mark ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.elevated)
                                .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                                .clickable { draftText = (draftText + mark).take(160) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "ب$mark",
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (draftText.isNotBlank()) onApply(draftText)
                    onDismiss()
                },
            ) {
                Text(
                    text = if (strings.isArabic) "تطبيق" else "Apply",
                    color = palette.accentInk,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        },
    )
}
