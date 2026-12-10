package com.xrtm8.atharmotion.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.engine.MediaInspector
import com.xrtm8.atharmotion.engine.ThumbnailCache
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalAmoledWhite
import com.xrtm8.atharmotion.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Unified thumbnail + audio waveform trim timeline with direct-drag start/end handles.
 */
@Composable
fun TrimWaveformTimeline(
    source: VideoMetadata,
    trimStartMs: Long,
    trimEndMs: Long?,
    strings: StudioStrings,
    onCommitTrim: (Long, Long) -> Unit,
    onSeekPreview: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isAmoledWhite = LocalAmoledWhite.current
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val borderColor = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark

    val totalMs = source.durationMs.coerceAtLeast(1L)
    val committedStart = trimStartMs.coerceIn(0L, (totalMs - 500L).coerceAtLeast(0L))
    val committedEnd = (trimEndMs ?: totalMs).coerceIn((committedStart + 500L).coerceAtMost(totalMs), totalMs)

    var draftStartMs by remember(source.uriString, committedStart) { mutableLongStateOf(committedStart) }
    var draftEndMs by remember(source.uriString, committedEnd) { mutableLongStateOf(committedEnd) }
    var thumbnails by remember(source.uriString) {
        mutableStateOf(ThumbnailCache.getTrimStrip(source.uriString).orEmpty())
    }
    var waveform by remember(source.uriString) { mutableStateOf<List<Float>>(emptyList()) }

    LaunchedEffect(committedStart, committedEnd) {
        draftStartMs = committedStart
        draftEndMs = committedEnd
    }

    LaunchedEffect(source.uriString, source.durationMs) {
        val cachedFrames = ThumbnailCache.getTrimStrip(source.uriString)
        if (cachedFrames != null) {
            thumbnails = cachedFrames
        } else {
            launch(Dispatchers.IO) {
                val frames = MediaInspector.extractTrimThumbnails(
                    context = context,
                    uriString = source.uriString,
                    durationMs = source.durationMs,
                    count = 9,
                ) { partial ->
                    thumbnails = partial
                }
                if (frames.isNotEmpty()) {
                    ThumbnailCache.putTrimStrip(source.uriString, frames)
                    thumbnails = frames
                }
            }
        }
        if (source.hasAudio) {
            val cachedWave = ThumbnailCache.getWaveform(source.uriString)
            if (cachedWave != null) {
                waveform = cachedWave
            } else {
                launch(Dispatchers.IO) {
                    val wave = MediaInspector.extractAudioWaveform(context, source.uriString, source.durationMs, barCount = 42)
                    if (wave.isNotEmpty()) {
                        ThumbnailCache.putWaveform(source.uriString, wave)
                        waveform = wave
                    }
                }
            }
        } else {
            waveform = emptyList()
        }
    }

    val isShortTest = draftStartMs == 0L && draftEndMs <= 5_200L && totalMs > 6_000L

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.trimClip, style = MaterialTheme.typography.labelMedium, color = secondaryText)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (totalMs > 6_000L) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(StudioColors.BurgundyMuted)
                            .border(0.5.dp, borderColor, RoundedCornerShape(7.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextStart = 0L
                                val nextEnd = if (isShortTest) totalMs else 5_000L
                                draftStartMs = nextStart
                                draftEndMs = nextEnd
                                onCommitTrim(nextStart, nextEnd)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (isShortTest) strings.fullLength else strings.fiveSecTest,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentText,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = "\u2066${formatMs(draftStartMs)} – ${formatMs(draftEndMs)} (${formatMs(draftEndMs - draftStartMs)})\u2069",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentText,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val density = LocalDensity.current
            val handleWidthDp = 16.dp
            val handleWidthPx = with(density) { handleWidthDp.toPx() }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.AmoledBlack)
                    .border(0.5.dp, borderColor, RoundedCornerShape(12.dp)),
            ) {
                val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val startFrac = (draftStartMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                val endFrac = (draftEndMs.toFloat() / totalMs.toFloat()).coerceIn(startFrac, 1f)
                val startPx = (startFrac * trackWidthPx).roundToInt()
                val endPx = (endFrac * trackWidthPx).roundToInt()

                if (thumbnails.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        thumbnails.forEach { bmp ->
                            if (!bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF17171B)),
                    )
                }

                // Real audio waveform overlay across the bottom 45% of the timeline.
                if (waveform.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barSlot = size.width / waveform.size.toFloat()
                        val maxBarH = size.height * 0.42f
                        val baseBottom = size.height - 4f
                        waveform.forEachIndexed { idx, amp ->
                            val x = (idx + 0.5f) * barSlot
                            val frac = x / size.width
                            val inRange = frac in startFrac..endFrac
                            val barH = (amp * maxBarH).coerceAtLeast(3f)
                            drawLine(
                                color = if (inRange) Color(0xE6F5F6F8) else Color(0x4D9E9EA8),
                                start = Offset(x, baseBottom),
                                end = Offset(x, baseBottom - barH),
                                strokeWidth = (barSlot * 0.52f).coerceIn(2f, 6f),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }

                // Dimmed excluded regions.
                if (startFrac > 0.005f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(with(density) { startPx.toDp() })
                            .fillMaxHeight()
                            .background(Color(0xAA000000)),
                    )
                }
                if (endFrac < 0.995f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(with(density) { (trackWidthPx - endPx).coerceAtLeast(0f).toDp() })
                            .fillMaxHeight()
                            .background(Color(0xAA000000)),
                    )
                }

                // Active trim selection border.
                Box(
                    modifier = Modifier
                        .offset { IntOffset(startPx, 0) }
                        .width(with(density) { (endPx - startPx).coerceAtLeast(2).toDp() })
                        .fillMaxHeight()
                        .border(1.5.dp, accentFill, RoundedCornerShape(4.dp)),
                )

                // Left (Start) drag handle.
                Box(
                    modifier = Modifier
                        .offset { IntOffset((startPx - handleWidthPx * 0.3f).roundToInt().coerceAtLeast(0), 0) }
                        .width(handleWidthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                        .background(accentFill)
                        .pointerInput(totalMs, trackWidthPx) {
                            var accMs = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { accMs = draftStartMs.toFloat() },
                                onDragEnd = { onCommitTrim(draftStartMs, draftEndMs) },
                                onDragCancel = { onCommitTrim(draftStartMs, draftEndMs) },
                            ) { change, dragAmount ->
                                change.consume()
                                accMs = (accMs + (dragAmount / trackWidthPx) * totalMs)
                                    .coerceIn(0f, (draftEndMs - 500L).coerceAtLeast(0L).toFloat())
                                val nextStart = accMs.roundToInt().toLong()
                                draftStartMs = nextStart
                                onSeekPreview(nextStart)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .background(StudioColors.PureWhite, RoundedCornerShape(1.dp)),
                    )
                }

                // Right (End) drag handle.
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (endPx - handleWidthPx * 0.7f).roundToInt()
                                    .coerceIn(0, (trackWidthPx - handleWidthPx).roundToInt().coerceAtLeast(0)),
                                0,
                            )
                        }
                        .width(handleWidthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                        .background(accentFill)
                        .pointerInput(totalMs, trackWidthPx) {
                            var accMs = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { accMs = draftEndMs.toFloat() },
                                onDragEnd = { onCommitTrim(draftStartMs, draftEndMs) },
                                onDragCancel = { onCommitTrim(draftStartMs, draftEndMs) },
                            ) { change, dragAmount ->
                                change.consume()
                                accMs = (accMs + (dragAmount / trackWidthPx) * totalMs)
                                    .coerceIn((draftStartMs + 500L).coerceAtMost(totalMs).toFloat(), totalMs.toFloat())
                                val nextEnd = accMs.roundToInt().toLong()
                                draftEndMs = nextEnd
                                onSeekPreview(nextEnd)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .background(StudioColors.PureWhite, RoundedCornerShape(1.dp)),
                    )
                }
            }
        }
    }
}
