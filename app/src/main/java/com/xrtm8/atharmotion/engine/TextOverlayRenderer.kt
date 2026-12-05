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
            val shaped = PureArabicKashida.apply(layer.text, layer.kashidaLevel)
            if (shaped.isBlank()) return@forEach
            val tf: Typeface = VideoFontManager.resolveTypeface(context, layer.fontKey)
            val textSizePx = (layer.fontSizeSp * densityScale).coerceAtLeast(16f)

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
            val fillLayout = StaticLayout.Builder.obtain(shaped, 0, shaped.length, fillPaint, maxTextW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setIncludePad(false)
                .build()
            val strokeLayout = strokePaint?.let { sp ->
                StaticLayout.Builder.obtain(shaped, 0, shaped.length, sp, maxTextW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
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
                translate(-maxTextW * 0.5f, -fillLayout.height * 0.5f)
                strokeLayout?.draw(this)
                fillLayout.draw(this)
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
                val next = renderFrameBitmap(context, layers, width, height, posMs)
                cachedBmp = next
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
