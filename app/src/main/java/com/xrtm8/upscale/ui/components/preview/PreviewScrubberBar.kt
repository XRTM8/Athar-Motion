package com.xrtm8.upscale.ui.components.preview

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
import com.xrtm8.upscale.ui.StudioStrings
import com.xrtm8.upscale.ui.components.formatMs
import com.xrtm8.upscale.ui.theme.StudioColors

@Composable
internal fun PreviewScrubberBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isAmoledWhite: Boolean,
    secondaryText: Color,
    accentText: Color,
    accentFill: Color,
    strings: StudioStrings,
    onStepBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onStepForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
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
                    onStepBack()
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
                    onTogglePlay()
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
                    onStepForward()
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
                            onSeekTo((f * total).toLong())
                        }
                    }
                    .pointerInput(total) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            onSeekTo((f * total).toLong())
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
