package com.xrtm8.atharmotion.ui.components.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.theme.LocalStudioPalette
import com.xrtm8.atharmotion.ui.theme.StudioColors
import kotlin.math.roundToInt

@Composable
internal fun SplitCompareOverlay(
    videoLeftPx: Float,
    videoTopPx: Float,
    videoWidthPx: Float,
    videoHeightPx: Float,
    splitPosition: Float,
    strings: StudioStrings,
    onSplitPositionChange: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val palette = LocalStudioPalette.current
    val handleHalfPx = with(density) { 21.dp.roundToPx() }
    val latestSplit by rememberUpdatedState(splitPosition)
    val latestOnSplitChange by rememberUpdatedState(onSplitPositionChange)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val videoWdp = with(density) { videoWidthPx.toDp() }
        val videoHdp = with(density) { videoHeightPx.toDp() }
        val localSplitPx = (videoWidthPx * latestSplit).roundToInt()

        // Bounded strictly to the actual video frame so lines and pills never spill into black bars.
        Box(
            modifier = Modifier
                .offset { IntOffset(videoLeftPx.roundToInt(), videoTopPx.roundToInt()) }
                .width(videoWdp)
                .height(videoHdp)
                .clipToBounds(),
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(localSplitPx - 1, 0) }
                    .width(2.dp)
                    .height(videoHdp)
                    .background(palette.accentFill),
            )

            Row(
                modifier = Modifier
                    .width(videoWdp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PreviewOverlayPill(strings.before)
                PreviewOverlayPill(strings.after)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(localSplitPx - handleHalfPx, 0) }
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(StudioColors.GlassBackground)
                    .border(1.dp, palette.accentFill, CircleShape)
                    .pointerInput(videoWidthPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = dragAmount.x / videoWidthPx.coerceAtLeast(1f)
                            latestOnSplitChange((latestSplit + delta).coerceIn(0.05f, 0.95f))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                    contentDescription = strings.compare,
                    tint = StudioColors.PureWhite,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
internal fun PreviewOverlayPill(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = StudioColors.PureWhite,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.GlassBackground)
            .border(0.5.dp, StudioColors.StudioBorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
