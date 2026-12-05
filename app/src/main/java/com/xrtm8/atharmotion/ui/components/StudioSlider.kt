package com.xrtm8.atharmotion.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import kotlin.math.abs
import kotlin.math.roundToInt

val LocalSliderDragStateCallback = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Sleek Athar-matched precision studio slider:
 * thin 3dp track, 14dp crisp thumb, default anchor dot, double-tap reset, and +/- micro-adjust.
 */
@Composable
fun StudioSlider(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    step: Float = 0.05f,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    isBipolar: Boolean = false,
    defaultValue: Float? = null,
    onDoubleClickReset: (() -> Unit)? = null,
    decreaseDescription: String? = null,
    increaseDescription: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalStudioPalette.current

    val resolvedDefault = (defaultValue ?: if (0f in valueRange) 0f else valueRange.start)
        .coerceIn(valueRange.start, valueRange.endInclusive)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val isModified = abs(value - resolvedDefault) > (span * 0.008f)

    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentReset by rememberUpdatedState(onDoubleClickReset)
    val currentDragState by rememberUpdatedState(LocalSliderDragStateCallback.current)

    val displayText = if (isBipolar) {
        val pct = (value * 100f).roundToInt()
        when {
            pct > 0 -> "\u2066+$pct\u2069"
            pct < 0 -> "\u2066$pct\u2069"
            else -> "0"
        }
    } else {
        "${(value * 100f).roundToInt()}%"
    }

    fun triggerReset() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (currentReset != null) {
            currentReset?.invoke()
        } else {
            currentOnChange(resolvedDefault)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { triggerReset() })
                    }
                    .padding(vertical = 2.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accentInk,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (isModified) FontWeight.Bold else FontWeight.Medium,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.surface)
                    .border(0.5.dp, palette.border, RoundedCornerShape(9.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            val next = (value - step).coerceIn(valueRange.start, valueRange.endInclusive)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(next)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = decreaseDescription?.let { "$it $title" },
                        tint = if (value > valueRange.start + 0.001f) palette.textSecondary else palette.textMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }

                Text(
                    text = displayText,
                    color = if (isModified) palette.accentInk else palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { triggerReset() })
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            val next = (value + step).coerceIn(valueRange.start, valueRange.endInclusive)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(next)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = increaseDescription?.let { "$it $title" },
                        tint = if (value < valueRange.endInclusive - 0.001f) palette.textSecondary else palette.textMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // Sleek 3dp custom studio track (LTR math)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
            val anchorFrac = ((resolvedDefault - valueRange.start) / span).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(valueRange) {
                        detectTapGestures(
                            onDoubleTap = { triggerReset() },
                            onTap = { pos ->
                                val f = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                currentOnChange(valueRange.start + f * span)
                            },
                        )
                    }
                    .pointerInput(valueRange, resolvedDefault) {
                        var wasAtAnchor = abs(value - resolvedDefault) <= 0.015f * span
                        detectHorizontalDragGestures(
                            onDragStart = { currentDragState(true) },
                            onDragEnd = { currentDragState(false) },
                            onDragCancel = { currentDragState(false) },
                        ) { change, _ ->
                            change.consume()
                            val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val raw = valueRange.start + f * span
                            val nearAnchor = abs(raw - resolvedDefault) <= 0.015f * span
                            if (nearAnchor && !wasAtAnchor) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            wasAtAnchor = nearAnchor
                            currentOnChange(if (nearAnchor) resolvedDefault else raw)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                    val y = size.height * 0.5f
                    val pad = 7.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                    val thumbX = pad + fraction * usableW
                    val anchorX = pad + anchorFrac * usableW
                    val trackH = 3.dp.toPx()

                    // Inactive track
                    drawLine(
                        color = palette.elevated,
                        start = Offset(pad, y),
                        end = Offset(pad + usableW, y),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round,
                    )

                    // Active fill (from anchor for bipolar, or from start for unipolar)
                    val fillStart = if (isBipolar) anchorX else pad
                    drawLine(
                        color = palette.accentFill,
                        start = Offset(fillStart, y),
                        end = Offset(thumbX, y),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round,
                    )

                    // Default anchor notch
                    if (isBipolar) {
                        drawCircle(
                            color = palette.textMuted.copy(alpha = 0.7f),
                            radius = 2.5.dp.toPx(),
                            center = Offset(anchorX, y),
                        )
                    }

                    // Crisp 6.5dp thumb with subtle border
                    drawCircle(
                        color = palette.canvas,
                        radius = 7.5.dp.toPx(),
                        center = Offset(thumbX, y),
                    )
                    drawCircle(
                        color = palette.accentFill,
                        radius = 5.8.dp.toPx(),
                        center = Offset(thumbX, y),
                    )
                }
            }
        }
    }
}
