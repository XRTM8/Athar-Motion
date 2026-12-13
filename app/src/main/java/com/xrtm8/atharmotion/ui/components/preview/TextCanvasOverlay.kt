package com.xrtm8.atharmotion.ui.components.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xrtm8.atharmotion.engine.PureArabicKashida
import com.xrtm8.atharmotion.engine.VideoFontManager
import com.xrtm8.atharmotion.model.VideoTextLayer
import com.xrtm8.atharmotion.ui.theme.StudioColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive text layer overlay with Athar-style magnetic center snap guides,
 * local drag state (commits only on release), and 1:1 export typography parity.
 */
@Composable
internal fun TextCanvasOverlay(
    layers: List<VideoTextLayer>,
    selectedLayerId: String?,
    currentPositionMs: Long,
    videoLeftPx: Float,
    videoTopPx: Float,
    videoWidthPx: Float,
    videoHeightPx: Float,
    isInteractive: Boolean,
    onSelectLayer: (String) -> Unit,
    onMoveLayer: (String, Float, Float) -> Unit,
    onDoubleTapLayer: (String) -> Unit = {},
) {
    if (layers.isEmpty() || videoWidthPx <= 1f || videoHeightPx <= 1f) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val shortEdgePx = minOf(videoWidthPx, videoHeightPx)
    val exportScale = shortEdgePx / 360f

    var showSnapX by remember { mutableStateOf(false) }
    var showSnapY by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val videoWdp = with(density) { videoWidthPx.toDp() }
        val videoHdp = with(density) { videoHeightPx.toDp() }

        Box(
            modifier = Modifier
                .offset { IntOffset(videoLeftPx.roundToInt(), videoTopPx.roundToInt()) }
                .width(videoWdp)
                .height(videoHdp)
                .clipToBounds(),
        ) {
            if (showSnapX || showSnapY) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (showSnapX) {
                        drawLine(
                            color = StudioColors.BurgundyAccent.copy(alpha = 0.85f),
                            start = Offset(size.width * 0.5f, 0f),
                            end = Offset(size.width * 0.5f, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    if (showSnapY) {
                        drawLine(
                            color = StudioColors.BurgundyAccent.copy(alpha = 0.85f),
                            start = Offset(0f, size.height * 0.5f),
                            end = Offset(size.width, size.height * 0.5f),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }
            }

            layers.forEach { layer ->
                androidx.compose.runtime.key(layer.id) {
                if (layer.isVisibleAt(currentPositionMs)) {
                val isSelected = isInteractive && layer.id == selectedLayerId
                val shapedText = remember(layer.text, layer.kashidaLevel, layer.balanceLines, layer.kashidaMode) {
                    PureArabicKashida.apply(layer.text, layer.kashidaLevel, layer.balanceLines, layer.kashidaMode)
                }
                val typeface = remember(layer.fontKey) {
                    VideoFontManager.resolveTypeface(context, layer.fontKey)
                }

                var isDragging by remember(layer.id) { mutableStateOf(false) }
                var draftNormX by remember(layer.id, layer.normX) { mutableFloatStateOf(layer.normX) }
                var draftNormY by remember(layer.id, layer.normY) { mutableFloatStateOf(layer.normY) }
                val displayNormX = if (isDragging) draftNormX else layer.normX
                val displayNormY = if (isDragging) draftNormY else layer.normY

                val latestNormX by rememberUpdatedState(layer.normX)
                val latestNormY by rememberUpdatedState(layer.normY)
                val latestOnMove by rememberUpdatedState(onMoveLayer)

                // Match TextOverlayRenderer: neutralize system fontScale and wrap at 88% width.
                val fontSizeSp = with(density) { (layer.fontSizeSp * exportScale).toSp() }
                val strokeWidthPx = layer.strokeWidthPx * exportScale
                val fontFamily = remember(typeface) { FontFamily(typeface) }

                val elapsedMs = (currentPositionMs - layer.startMs).coerceAtLeast(0L)
                val animProgress = if (layer.animationMode == com.xrtm8.atharmotion.model.TextAnimationMode.NONE) {
                    1f
                } else {
                    val raw = (elapsedMs / 450f).coerceIn(0f, 1f)
                    val inv = 1f - raw
                    1f - inv * inv * inv
                }
                val animAlpha = if (layer.animationMode != com.xrtm8.atharmotion.model.TextAnimationMode.NONE) {
                    animProgress.coerceIn(0f, 1f)
                } else {
                    1f
                }
                val animOffsetY = if (layer.animationMode == com.xrtm8.atharmotion.model.TextAnimationMode.SLIDE_UP) {
                    (1f - animProgress) * (videoHeightPx * 0.06f)
                } else {
                    0f
                }
                val animScale = if (layer.animationMode == com.xrtm8.atharmotion.model.TextAnimationMode.POP) {
                    0.72f + 0.28f * animProgress
                } else {
                    1f
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .widthIn(max = videoWdp * 0.88f)
                        .graphicsLayer {
                            translationX = displayNormX * videoWidthPx - size.width * 0.5f
                            translationY = displayNormY * videoHeightPx - size.height * 0.5f + animOffsetY
                            rotationZ = layer.rotationDeg
                            scaleX = layer.scale * animScale
                            scaleY = layer.scale * animScale
                            alpha = animAlpha
                        }
                        .then(
                            if (layer.backdropAlpha > 0.01f) {
                                Modifier
                                    .background(
                                        Color(layer.backdropColorArgb).copy(alpha = layer.backdropAlpha.coerceIn(0f, 1f)),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (isSelected) {
                                Modifier
                                    .border(1.dp, StudioColors.BurgundyAccent, RoundedCornerShape(8.dp))
                                    .background(Color(0x22000000), RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (isInteractive) {
                                Modifier
                                    .pointerInput(layer.id) {
                                        detectTapGestures(
                                            onTap = { onSelectLayer(layer.id) },
                                            onDoubleTap = {
                                                onSelectLayer(layer.id)
                                                onDoubleTapLayer(layer.id)
                                            },
                                        )
                                    }
                                    .pointerInput(layer.id, videoWidthPx, videoHeightPx) {
                                        var activeX = latestNormX
                                        var activeY = latestNormY
                                        detectDragGestures(
                                            onDragStart = {
                                                activeX = latestNormX
                                                activeY = latestNormY
                                                draftNormX = activeX
                                                draftNormY = activeY
                                                isDragging = true
                                                onSelectLayer(layer.id)
                                            },
                                            onDragEnd = {
                                                isDragging = false
                                                showSnapX = false
                                                showSnapY = false
                                                latestOnMove(layer.id, draftNormX, draftNormY)
                                            },
                                            onDragCancel = {
                                                isDragging = false
                                                showSnapX = false
                                                showSnapY = false
                                                latestOnMove(layer.id, draftNormX, draftNormY)
                                            },
                                        ) { change, dragAmount ->
                                            change.consume()
                                            activeX = (activeX + dragAmount.x / videoWidthPx).coerceIn(0.05f, 0.95f)
                                            activeY = (activeY + dragAmount.y / videoHeightPx).coerceIn(0.05f, 0.95f)
                                            val snapX = abs(activeX - 0.5f) < 0.025f
                                            val snapY = abs(activeY - 0.5f) < 0.025f
                                            if ((snapX && !showSnapX) || (snapY && !showSnapY)) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            showSnapX = snapX
                                            showSnapY = snapY
                                            draftNormX = if (snapX) 0.5f else activeX
                                            draftNormY = if (snapY) 0.5f else activeY
                                        }
                                    }
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val annotatedFill = remember(shapedText, layer.spans, layer.colorArgb, fontSizeSp) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(shapedText)
                            if (layer.spans.isNotEmpty()) {
                                val words = shapedText.split(Regex("\\s+"))
                                var cursor = 0
                                words.forEachIndexed { wIdx, w ->
                                    val start = shapedText.indexOf(w, cursor)
                                    if (start >= 0) {
                                        val end = start + w.length
                                        cursor = end
                                        layer.spans.firstOrNull { it.wordIndex == wIdx }?.let { sp ->
                                            addStyle(
                                                androidx.compose.ui.text.SpanStyle(
                                                    color = Color(sp.colorArgb),
                                                    fontSize = fontSizeSp * sp.scaleFactor,
                                                ),
                                                start,
                                                end,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val annotatedStroke = remember(shapedText, layer.spans, layer.strokeColorArgb, fontSizeSp) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(shapedText)
                            if (layer.spans.isNotEmpty()) {
                                val words = shapedText.split(Regex("\\s+"))
                                var cursor = 0
                                words.forEachIndexed { wIdx, w ->
                                    val start = shapedText.indexOf(w, cursor)
                                    if (start >= 0) {
                                        val end = start + w.length
                                        cursor = end
                                        layer.spans.firstOrNull { it.wordIndex == wIdx }?.let { sp ->
                                            if (kotlin.math.abs(sp.scaleFactor - 1f) > 0.05f) {
                                                addStyle(
                                                    androidx.compose.ui.text.SpanStyle(
                                                        fontSize = fontSizeSp * sp.scaleFactor,
                                                    ),
                                                    start,
                                                    end,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (abs(layer.curveAmount) > 0.05f && !shapedText.contains('\n')) {
                        val textSizePx = with(density) { fontSizeSp.toPx() }
                        val curvePaint = remember(typeface, textSizePx, layer.colorArgb, layer.hasShadow) {
                            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                this.typeface = typeface
                                this.textSize = textSizePx
                                this.color = layer.colorArgb
                                this.textAlign = android.graphics.Paint.Align.CENTER
                                if (layer.hasShadow) {
                                    setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.06f, 0xBB000000.toInt())
                                }
                            }
                        }
                        val arcW = (curvePaint.measureText(shapedText).coerceAtLeast(textSizePx * 3f)) * 1.15f
                        val canvasWdp = with(density) { (arcW * 1.1f).toDp() }
                        val canvasHdp = with(density) { (textSizePx * 3.2f).toDp() }
                        Canvas(
                            modifier = Modifier
                                .width(canvasWdp)
                                .height(canvasHdp),
                        ) {
                            val radius = (arcW / (abs(layer.curveAmount) * 1.6f)).coerceAtLeast(arcW * 0.55f)
                            val path = android.graphics.Path()
                            val sweep = (arcW / radius) * (180f / Math.PI.toFloat())
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            if (layer.curveAmount > 0f) {
                                val oval = android.graphics.RectF(cx - radius, cy, cx + radius, cy + radius * 2f)
                                path.addArc(oval, 270f - sweep * 0.5f, sweep)
                            } else {
                                val oval = android.graphics.RectF(cx - radius, cy - radius * 2f, cx + radius, cy)
                                path.addArc(oval, 90f + sweep * 0.5f, -sweep)
                            }
                            if (strokeWidthPx > 0.2f) {
                                val sp = android.graphics.Paint(curvePaint).apply {
                                    color = layer.strokeColorArgb
                                    style = android.graphics.Paint.Style.STROKE
                                    strokeWidth = strokeWidthPx
                                    strokeJoin = android.graphics.Paint.Join.ROUND
                                    clearShadowLayer()
                                }
                                drawContext.canvas.nativeCanvas.drawTextOnPath(shapedText, path, 0f, 0f, sp)
                            }
                            drawContext.canvas.nativeCanvas.drawTextOnPath(shapedText, path, 0f, 0f, curvePaint)
                        }
                    } else {
                        if (strokeWidthPx > 0.2f) {
                            Text(
                                text = annotatedStroke,
                                color = Color(layer.strokeColorArgb),
                                fontSize = fontSizeSp,
                                lineHeight = fontSizeSp * layer.lineHeightMult.coerceIn(0.8f, 2.2f),
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    textDirection = TextDirection.ContentOrRtl,
                                    drawStyle = Stroke(
                                        width = strokeWidthPx,
                                        join = StrokeJoin.Round,
                                    ),
                                ),
                            )
                        }
                        Text(
                            text = annotatedFill,
                            color = Color(layer.colorArgb),
                            fontSize = fontSizeSp,
                            lineHeight = fontSizeSp * layer.lineHeightMult.coerceIn(0.8f, 2.2f),
                            fontFamily = fontFamily,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                textDirection = TextDirection.ContentOrRtl,
                                shadow = if (layer.hasShadow) {
                                    Shadow(
                                        color = Color(0xBB000000),
                                        offset = Offset(0f, 3f),
                                        blurRadius = 6f,
                                    )
                                } else {
                                    null
                                },
                            ),
                        )
                    }
                }
                }
                }
            }
        }
    }
}
