package com.xrtm8.atharmotion.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.xrtm8.atharmotion.model.TextAnimationMode
import com.xrtm8.atharmotion.model.VideoTextLayer

/**
 * Renders [VideoTextLayer] items onto transparent Bitmaps at target export resolution
 * and provides a time-aware [BitmapOverlay] for Media3 Transformer exports.
 */
object TextOverlayRenderer {

    fun renderFrameBitmap(
        context: Context,
        layers: List<VideoTextLayer>,
        width: Int,
        height: Int,
        positionMs: Long,
    ): Bitmap {
        val safeW = width.coerceAtLeast(2)
        val safeH = height.coerceAtLeast(2)
        val bitmap = createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val visible = layers.filter { it.isVisibleAt(positionMs) }
        if (visible.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)

        val shortEdge = minOf(safeW, safeH).toFloat()
        val densityScale = shortEdge / 360f

        visible.forEach { layer ->
            val shaped = PureArabicKashida.apply(layer.text, layer.kashidaLevel, layer.balanceLines, layer.kashidaMode)
            if (shaped.isBlank()) return@forEach
            val tf: Typeface = VideoFontManager.resolveTypeface(context, layer.fontKey)
            val textSizePx = (layer.fontSizeSp * densityScale).coerceAtLeast(16f)

            val richText: CharSequence = if (layer.spans.isEmpty()) {
                shaped
            } else {
                val spannable = android.text.SpannableStringBuilder(shaped)
                val words = shaped.split(Regex("\\s+"))
                var cursor = 0
                words.forEachIndexed { wIdx, w ->
                    val start = shaped.indexOf(w, cursor)
                    if (start >= 0) {
                        val end = start + w.length
                        cursor = end
                        layer.spans.firstOrNull { it.wordIndex == wIdx }?.let { sp ->
                            spannable.setSpan(
                                android.text.style.ForegroundColorSpan(sp.colorArgb),
                                start,
                                end,
                                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                            )
                            if (kotlin.math.abs(sp.scaleFactor - 1f) > 0.05f) {
                                spannable.setSpan(
                                    android.text.style.RelativeSizeSpan(sp.scaleFactor),
                                    start,
                                    end,
                                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                                )
                            }
                        }
                    }
                }
                spannable
            }

            val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tf
                textSize = textSizePx
                color = layer.colorArgb
                style = Paint.Style.FILL
                if (layer.hasShadow) {
                    setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.06f, 0xBB000000.toInt())
                }
            }
            val strokePaint = if (layer.strokeWidthPx > 0.2f) {
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf
                    textSize = textSizePx
                    color = layer.strokeColorArgb
                    style = Paint.Style.STROKE
                    strokeWidth = layer.strokeWidthPx * densityScale
                    strokeJoin = Paint.Join.ROUND
                }
            } else {
                null
            }

            val maxTextW = (safeW * 0.88f).toInt().coerceAtLeast(64)
            val lineSpacing = layer.lineHeightMult.coerceIn(0.8f, 2.2f)
            val fillLayout = StaticLayout.Builder.obtain(richText, 0, richText.length, fillPaint, maxTextW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(0f, lineSpacing)
                .setIncludePad(false)
                .build()
            val strokeRichText: CharSequence = if (layer.spans.isEmpty()) {
                shaped
            } else {
                val spannable = android.text.SpannableStringBuilder(shaped)
                val words = shaped.split(Regex("\\s+"))
                var cursor = 0
                words.forEachIndexed { wIdx, w ->
                    val start = shaped.indexOf(w, cursor)
                    if (start >= 0) {
                        val end = start + w.length
                        cursor = end
                        layer.spans.firstOrNull { it.wordIndex == wIdx }?.let { sp ->
                            if (kotlin.math.abs(sp.scaleFactor - 1f) > 0.05f) {
                                spannable.setSpan(
                                    android.text.style.RelativeSizeSpan(sp.scaleFactor),
                                    start,
                                    end,
                                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                                )
                            }
                        }
                    }
                }
                spannable
            }
            val strokeLayout = strokePaint?.let { sp ->
                StaticLayout.Builder.obtain(strokeRichText, 0, strokeRichText.length, sp, maxTextW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .setLineSpacing(0f, lineSpacing)
                    .setIncludePad(false)
                    .build()
            }

            val cx = layer.normX.coerceIn(0.05f, 0.95f) * safeW
            val cy = layer.normY.coerceIn(0.05f, 0.95f) * safeH
            val elapsedMs = (positionMs - layer.startMs).coerceAtLeast(0L)
            val animProgress = if (layer.animationMode == TextAnimationMode.NONE) {
                1f
            } else {
                val raw = (elapsedMs / 450f).coerceIn(0f, 1f)
                val inv = 1f - raw
                1f - inv * inv * inv
            }
            val animAlpha = if (layer.animationMode != TextAnimationMode.NONE) {
                (animProgress * 255f).toInt().coerceIn(0, 255)
            } else {
                255
            }
            val animOffsetY = if (layer.animationMode == TextAnimationMode.SLIDE_UP) {
                (1f - animProgress) * (safeH * 0.06f)
            } else {
                0f
            }
            val animScale = if (layer.animationMode == TextAnimationMode.POP) {
                0.72f + 0.28f * animProgress
            } else {
                1f
            }
            fillPaint.alpha = animAlpha
            strokePaint?.alpha = animAlpha

            canvas.withSave {
                translate(cx, cy + animOffsetY)
                rotate(layer.rotationDeg)
                scale(layer.scale * animScale, layer.scale * animScale)
                if (layer.backdropAlpha > 0.01f) {
                    val lineMaxW = (0 until fillLayout.lineCount)
                        .maxOfOrNull { fillLayout.getLineWidth(it) }
                        ?.coerceAtLeast(32f) ?: maxTextW.toFloat()
                    val padX = textSizePx * 0.55f
                    val padY = textSizePx * 0.28f
                    val rect = android.graphics.RectF(
                        -lineMaxW * 0.5f - padX,
                        -fillLayout.height * 0.5f - padY,
                        lineMaxW * 0.5f + padX,
                        fillLayout.height * 0.5f + padY,
                    )
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = layer.backdropColorArgb
                        alpha = ((layer.backdropAlpha.coerceIn(0f, 1f) * (animAlpha / 255f)) * 255f).toInt().coerceIn(0, 255)
                        style = Paint.Style.FILL
                    }
                    val corner = textSizePx * 0.35f
                    canvas.drawRoundRect(rect, corner, corner, bgPaint)
                }
                if (kotlin.math.abs(layer.curveAmount) > 0.05f && !shaped.contains('\n')) {
                    val arcW = (fillPaint.measureText(shaped).coerceAtLeast(textSizePx * 3f)) * 1.15f
                    val radius = (arcW / (kotlin.math.abs(layer.curveAmount) * 1.6f)).coerceAtLeast(arcW * 0.55f)
                    val path = android.graphics.Path()
                    val sweep = (arcW / radius) * (180f / Math.PI.toFloat())
                    if (layer.curveAmount > 0f) {
                        val oval = android.graphics.RectF(-radius, 0f, radius, radius * 2f)
                        path.addArc(oval, 270f - sweep * 0.5f, sweep)
                    } else {
                        val oval = android.graphics.RectF(-radius, -radius * 2f, radius, 0f)
                        path.addArc(oval, 90f + sweep * 0.5f, -sweep)
                    }
                    fillPaint.textAlign = Paint.Align.CENTER
                    strokePaint?.textAlign = Paint.Align.CENTER
                    strokePaint?.let { drawTextOnPath(shaped, path, 0f, 0f, it) }
                    drawTextOnPath(shaped, path, 0f, 0f, fillPaint)
                } else {
                    translate(-maxTextW * 0.5f, -fillLayout.height * 0.5f)
                    strokeLayout?.draw(this)
                    fillLayout.draw(this)
                }
            }
        }
        return bitmap
    }

    @UnstableApi
    fun createTimedOverlay(
        context: Context,
        layers: List<VideoTextLayer>,
        width: Int,
        height: Int,
    ): BitmapOverlay {
        val hasTimedLayers = layers.any {
            it.startMs > 0L || it.endMs != null || it.animationMode != TextAnimationMode.NONE
        }
        if (!hasTimedLayers) {
            val staticBmp = renderFrameBitmap(context, layers, width, height, 0L)
            return BitmapOverlay.createStaticBitmapOverlay(staticBmp)
        }
        return object : BitmapOverlay() {
            private var lastRenderKey: List<Long>? = null
            private var cachedBmp: Bitmap? = null

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val posMs = (presentationTimeUs / 1_000L).coerceAtLeast(0L)
                val renderKey = layers.map { layer ->
                    if (!layer.isVisibleAt(posMs)) {
                        -1L
                    } else if (layer.animationMode != TextAnimationMode.NONE) {
                        val elapsed = (posMs - layer.startMs).coerceAtLeast(0L)
                        if (elapsed < 480L) elapsed / 40L else 100L
                    } else {
                        100L
                    }
                }
                val existing = cachedBmp
                if (existing != null && !existing.isRecycled && renderKey == lastRenderKey) {
                    return existing
                }
                lastRenderKey = renderKey
                val next = if (renderKey.all { it == -1L }) {
                    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                } else {
                    renderFrameBitmap(context, layers, width, height, posMs)
                }
                cachedBmp = next
                if (existing != null && !existing.isRecycled && existing !== next) {
                    existing.recycle()
                }
                return next
            }

            override fun release() {
                super.release()
                val existing = cachedBmp
                if (existing != null && !existing.isRecycled) {
                    existing.recycle()
                }
                cachedBmp = null
            }
        }
    }
}
