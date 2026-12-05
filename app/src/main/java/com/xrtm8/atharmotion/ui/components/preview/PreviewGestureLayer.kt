package com.xrtm8.atharmotion.ui.components.preview

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.FramingMode
import kotlin.math.abs

/**
 * Handles pinch-to-zoom, pan, hold-to-compare-original, and COVER-mode drag-to-crop gestures.
 */
@Composable
internal fun PreviewGestureLayer(
    previewZoom: Float,
    hasCropRect: Boolean,
    options: ExportOptions,
    showResultPreview: Boolean,
    splitCompareEnabled: Boolean,
    isLocked: Boolean,
    stageWidthPx: Float,
    stageHeightPx: Float,
    onHoldCompareOriginal: (Boolean) -> Unit,
    onTapStage: () -> Unit = {},
    onZoomChange: (Float) -> Unit,
    onPanChange: (Float, Float) -> Unit,
    onDragCropUpdate: (Boolean, Float, Float) -> Unit,
    onCropOffsetCommit: (Float, Float) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(
                previewZoom,
                hasCropRect,
                options.framing,
                showResultPreview,
                splitCompareEnabled,
                isLocked,
                stageWidthPx,
                stageHeightPx,
                layoutDirection,
            ) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTime = System.currentTimeMillis()
                    var activeCropX = options.cropOffsetX
                    var activeCropY = options.cropOffsetY
                    var didDragCrop = false
                    var holdingOriginal = false
                    var movedFar = false

                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val canDragCrop = pressedCount == 1 &&
                            previewZoom <= 1.05f &&
                            !showResultPreview &&
                            options.framing == FramingMode.COVER &&
                            !isLocked &&
                            hasCropRect

                        if (pressedCount == 1 && !movedFar) {
                            val currentPos = event.changes.firstOrNull()?.position ?: downPos
                            if ((currentPos - downPos).getDistance() > viewConfiguration.touchSlop) {
                                movedFar = true
                                if (holdingOriginal) {
                                    holdingOriginal = false
                                    onHoldCompareOriginal(false)
                                }
                            } else if (!holdingOriginal &&
                                !showResultPreview &&
                                !splitCompareEnabled &&
                                !isLocked &&
                                System.currentTimeMillis() - downTime >= 160L
                            ) {
                                holdingOriginal = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onHoldCompareOriginal(true)
                            }
                        }

                        if (pressedCount >= 2 || previewZoom > 1.05f) {
                            if (holdingOriginal) {
                                holdingOriginal = false
                                onHoldCompareOriginal(false)
                            }
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (abs(zoomChange - 1f) > 0.002f || (previewZoom > 1.05f && pan != Offset.Zero)) {
                                val nextZoom = (previewZoom * zoomChange).coerceIn(1f, 3f)
                                if (nextZoom != previewZoom) {
                                    onZoomChange(nextZoom)
                                }
                                if (nextZoom > 1.02f) {
                                    onPanChange(pan.x, pan.y)
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } else if (canDragCrop && !holdingOriginal) {
                            val pan = event.calculatePan()
                            if (pan != Offset.Zero) {
                                didDragCrop = true
                                val dirSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                                val dx = -(pan.x * dirSign) / (stageWidthPx * 0.45f)
                                val dy = pan.y / (stageHeightPx * 0.45f)
                                activeCropX = (activeCropX + dx).coerceIn(-1f, 1f)
                                activeCropY = (activeCropY + dy).coerceIn(-1f, 1f)
                                onDragCropUpdate(true, activeCropX, activeCropY)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (holdingOriginal) {
                        onHoldCompareOriginal(false)
                    } else if (!didDragCrop && !movedFar) {
                        onTapStage()
                    }
                    if (didDragCrop) {
                        onDragCropUpdate(false, activeCropX, activeCropY)
                        onCropOffsetCommit(activeCropX, activeCropY)
                    }
                }
            },
    )
}
