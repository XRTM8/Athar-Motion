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
        val visible = layers.filter { it.isVisibleAt(positionMs) }
        if (visible.isEmpty()) return createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val bitmap = createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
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
                .setIncludePad(false)
                .build()
            val strokeLayout = strokePaint?.let { sp ->
                StaticLayout.Builder.obtain(shaped, 0, shaped.length, sp, maxTextW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .build()
            }

            val cx = layer.normX.coerceIn(0.05f, 0.95f) * safeW
            val cy = layer.normY.coerceIn(0.05f, 0.95f) * safeH
            canvas.withSave {
                translate(cx, cy)
                rotate(layer.rotationDeg)
                scale(layer.scale, layer.scale)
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
        val hasTimedLayers = layers.any { it.startMs > 0L || it.endMs != null }
        if (!hasTimedLayers) {
            val staticBmp = renderFrameBitmap(context, layers, width, height, 0L)
            return BitmapOverlay.createStaticBitmapOverlay(staticBmp)
        }
        return object : BitmapOverlay() {
            private var lastVisibleKey: List<Boolean>? = null
            private var cachedBmp: Bitmap? = null

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val posMs = (presentationTimeUs / 1_000L).coerceAtLeast(0L)
                val visibleKey = layers.map { it.isVisibleAt(posMs) }
                val existing = cachedBmp
                if (existing != null && !existing.isRecycled && visibleKey == lastVisibleKey) {
                    return existing
                }
                lastVisibleKey = visibleKey
                val next = renderFrameBitmap(context, layers, width, height, posMs)
                if (existing != null && existing !== next && !existing.isRecycled) {
                    existing.recycle()
                }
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
