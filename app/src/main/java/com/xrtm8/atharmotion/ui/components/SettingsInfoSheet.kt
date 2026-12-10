package com.xrtm8.atharmotion.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.BuildConfig
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.QualityMode
import com.xrtm8.atharmotion.model.VideoCodecChoice
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors

/**
 * Athar-matched Settings & Info modal sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsInfoSheet(
    language: AppLanguage,
    options: ExportOptions,
    onCalculateCacheBytes: () -> Long,
    strings: StudioStrings,
    onToggleLanguage: () -> Unit,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onClearCache: () -> Long,
    onCheckUpdate: () -> Unit,
    onShareApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var cacheBytes by remember { mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        cacheBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            onCalculateCacheBytes()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.settingsTitle,
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.elevated)
                        .border(0.5.dp, palette.border, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Card 1: Studio & Export Preferences
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.canvas)
                    .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = palette.accentInk,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = strings.studioPrefsTitle,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(strings.appLanguageLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ChoiceChip("العربية", language == AppLanguage.AR, { if (language != AppLanguage.AR) onToggleLanguage() }, Modifier.weight(1f))
                    ChoiceChip("English", language == AppLanguage.EN, { if (language != AppLanguage.EN) onToggleLanguage() }, Modifier.weight(1f))
                }

                Text(strings.defaultQualityLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ChoiceChip(strings.maximum, options.quality == QualityMode.MAXIMUM, { onUpdateOptions { it.copy(quality = QualityMode.MAXIMUM) } }, Modifier.weight(1f))
                    ChoiceChip(strings.balanced, options.quality == QualityMode.BALANCED, { onUpdateOptions { it.copy(quality = QualityMode.BALANCED) } }, Modifier.weight(1f))
                    ChoiceChip(strings.compact, options.quality == QualityMode.COMPACT, { onUpdateOptions { it.copy(quality = QualityMode.COMPACT) } }, Modifier.weight(1f))
                }

                Text(strings.defaultCodecLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ChoiceChip("H.264", options.codec == VideoCodecChoice.H264, { onUpdateOptions { it.copy(codec = VideoCodecChoice.H264) } }, Modifier.weight(1f))
                    ChoiceChip("HEVC", options.codec == VideoCodecChoice.HEVC, { onUpdateOptions { it.copy(codec = VideoCodecChoice.HEVC) } }, Modifier.weight(1f))
                }
            }

            // Card 2: Temporary Cache
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.canvas)
                    .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = palette.accentInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.tempCacheTitle,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val cacheMb = cacheBytes / (1024.0 * 1024.0)
                    Text(
                        text = "\u2066${"%.1f MB".format(java.util.Locale.US, cacheMb)}\u2069",
                        color = palette.accentInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = strings.tempCacheDesc,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val remaining = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                onClearCache()
                            }
                            cacheBytes = remaining
                            Toast.makeText(context, strings.cacheClearedMsg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) {
                    Text(
                        text = strings.clearCacheNow,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Card 3: About, Update & Share
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.canvas)
                    .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = palette.accentInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "UPSCALE Studio",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "\u2066v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\u2069",
                        color = palette.accentInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = strings.aboutAppDesc,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = if (strings.isArabic) {
                        "محرك المعالجة: 16-tap Bicubic + CAS + DSP محلي 100% على GPU الهاتف."
                    } else {
                        "Pipeline: 100% on-device GPU (16-tap Bicubic + CAS + DSP audio)."
                    },
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )

                if (BuildConfig.ENABLE_SELF_UPDATE) {
                    OutlinedButton(
                        onClick = {
                            onCheckUpdate()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = palette.accentInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.checkForUpdatesBtn,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Button(
                    onClick = onShareApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentFill,
                        contentColor = StudioColors.PureWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.shareAppWithFriends,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
