package com.xrtm8.atharmotion.ui.components.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.formatMs
import com.xrtm8.atharmotion.ui.theme.StudioColors
import kotlinx.coroutines.delay

/**
 * Isolated playback scrubber that owns its 100ms polling loop so parent
 * VideoPreviewStage does not recompose 10 times/second during playback.
 */
@Composable
internal fun PreviewScrubberBar(
    exoPlayer: ExoPlayer,
    addedAudioPlayer: ExoPlayer,
    previewUri: String?,
    hasAddedAudio: Boolean,
    durationMs: Long,
    isPlaying: Boolean,
    seekRequest: Pair<Long, Long>?,
    isAmoledWhite: Boolean,
    secondaryText: Color,
    accentText: Color,
    accentFill: Color,
    strings: StudioStrings,
    onDurationUpdate: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var positionMs by remember(previewUri) { mutableLongStateOf(0L) }

    LaunchedEffect(seekRequest) {
        val req = seekRequest ?: return@LaunchedEffect
        positionMs = req.first.coerceAtLeast(0L)
    }

    LaunchedEffect(exoPlayer, addedAudioPlayer, isPlaying, previewUri, hasAddedAudio) {
        while (previewUri != null) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            if (hasAddedAudio) {
                val audioDur = addedAudioPlayer.duration
                val targetAudioPos = if (audioDur > 0L) pos % audioDur else pos
                if (isPlaying && kotlin.math.abs(addedAudioPlayer.currentPosition - targetAudioPos) > 180L) {
                    addedAudioPlayer.seekTo(targetAudioPos)
                } else if (!isPlaying && addedAudioPlayer.isPlaying) {
                    addedAudioPlayer.playWhenReady = false
                    addedAudioPlayer.pause()
                }
            }
            val d = exoPlayer.duration
            if (d > 0 && d != durationMs) {
                onDurationUpdate(d)
            }
            delay(if (isPlaying) 100L else 350L)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val total = durationMs.coerceAtLeast(1L)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .height(36.dp),
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val target = (exoPlayer.currentPosition - 1_000L).coerceAtLeast(0L)
                    exoPlayer.seekTo(target)
                    addedAudioPlayer.seekTo(target)
                    positionMs = target
                },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = strings.stepBack,
                    tint = secondaryText,
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                        addedAudioPlayer.pause()
                    } else {
                        exoPlayer.play()
                        if (hasAddedAudio) {
                            addedAudioPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
                            addedAudioPlayer.play()
                        }
                    }
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) strings.pause else strings.play,
                    tint = accentText,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val target = (exoPlayer.currentPosition + 1_000L).coerceAtMost(total)
                    exoPlayer.seekTo(target)
                    addedAudioPlayer.seekTo(target)
                    positionMs = target
                },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = strings.stepForward,
                    tint = secondaryText,
                    modifier = Modifier.size(17.dp),
                )
            }
            val progressFrac = (positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val trackInactive = if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else StudioColors.StudioSurfaceElevated
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .pointerInput(total) {
                        detectTapGestures { pos ->
                            val f = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val seekMs = (f * total).toLong()
                            positionMs = seekMs
                            exoPlayer.seekTo(seekMs)
                            addedAudioPlayer.seekTo(seekMs)
                        }
                    }
                    .pointerInput(total) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val seekMs = (f * total).toLong()
                            positionMs = seekMs
                            exoPlayer.seekTo(seekMs)
                            addedAudioPlayer.seekTo(seekMs)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
                    val y = size.height * 0.5f
                    val pad = 6.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                    val thumbX = pad + progressFrac * usableW
                    val trackH = 3.dp.toPx()
                    drawLine(trackInactive, Offset(pad, y), Offset(pad + usableW, y), trackH, StrokeCap.Round)
                    drawLine(accentFill, Offset(pad, y), Offset(thumbX, y), trackH, StrokeCap.Round)
                    drawCircle(accentFill, 5.5.dp.toPx(), Offset(thumbX, y))
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${formatMs(positionMs)} / ${formatMs(total)}",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryText,
            )
        }
    }
}
