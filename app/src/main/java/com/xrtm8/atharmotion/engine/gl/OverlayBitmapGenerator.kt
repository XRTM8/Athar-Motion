package com.xrtm8.atharmotion.engine.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import com.xrtm8.atharmotion.model.AtmosphereMask
import com.xrtm8.atharmotion.model.KenBurnsMode
import com.xrtm8.atharmotion.model.ProceduralPattern
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@UnstableApi
internal object OverlayBitmapGenerator {
    private val maskCache = LruCache<String, Bitmap>(4)

    fun buildKenBurnsTransformation(
        mode: KenBurnsMode,
        durationMs: Long,
    ): MatrixTransformation {
        val durUs = durationMs.coerceAtLeast(1_000L) * 1_000.0f
        return object : MatrixTransformation {
            private val matrix = Matrix()
            override fun getMatrix(presentationTimeUs: Long): Matrix {
                val t = (presentationTimeUs.toFloat() / durUs).coerceIn(0f, 1f)
                matrix.reset()
                when (mode) {
                    KenBurnsMode.ZOOM_IN -> {
                        val s = 1.0f + 0.14f * t
                        matrix.setScale(s, s)
                    }
                    KenBurnsMode.ZOOM_OUT -> {
                        val s = 1.14f - 0.14f * t
                        matrix.setScale(s, s)
                    }
                    KenBurnsMode.PAN_LEFT -> {
                        matrix.setScale(1.10f, 1.10f)
                        matrix.postTranslate(0.045f - 0.09f * t, 0f)
                    }
                    KenBurnsMode.NONE -> Unit
                }
                return matrix
            }
        }
    }

    fun loadAtmosphereMaskBitmap(context: Context, mask: AtmosphereMask): Bitmap? {
        val name = mask.assetName ?: return null
        maskCache.get(name)?.takeIf { !it.isRecycled }?.let { return it }
        return runCatching {
            context.assets.open("masks/$name").use { stream ->
                BitmapFactory.decodeStream(stream)?.also { bmp ->
                    maskCache.put(name, bmp)
                }
            }
        }.getOrNull()
    }

    fun renderPatternBitmap(
        targetWidth: Int,
        targetHeight: Int,
        pattern: ProceduralPattern,
    ): Bitmap? {
        if (pattern == ProceduralPattern.NONE) return null
        val w = targetWidth.coerceAtLeast(360).coerceAtMost(1080)
        val h = ((w.toFloat() / targetWidth.coerceAtLeast(1)) * targetHeight.coerceAtLeast(1))
            .roundToInt()
            .coerceIn(360, 1920)
        val key = "${pattern.name}_${w}x$h"
        maskCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = (minOf(w, h) * 0.0025f).coerceAtLeast(1.5f)
        }
        when (pattern) {
            ProceduralPattern.GRID -> {
                val step = (minOf(w, h) / 8f).coerceAtLeast(36f)
                var x = step
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), paint)
                    x += step
                }
                var y = step
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, paint)
                    y += step
                }
            }
            ProceduralPattern.DOTS -> {
                paint.style = Paint.Style.FILL
                val step = (minOf(w, h) / 14f).coerceAtLeast(24f)
                val radius = (minOf(w, h) * 0.0032f).coerceAtLeast(2f)
                var y = step * 0.5f
                while (y < h) {
                    var x = step * 0.5f
                    while (x < w) {
                        canvas.drawCircle(x, y, radius, paint)
                        x += step
                    }
                    y += step
                }
            }
            ProceduralPattern.FRAME_BORDER -> {
                val inset1 = minOf(w, h) * 0.042f
                val inset2 = minOf(w, h) * 0.058f
                canvas.drawRect(inset1, inset1, w - inset1, h - inset1, paint)
                paint.strokeWidth *= 0.65f
                canvas.drawRect(inset2, inset2, w - inset2, h - inset2, paint)
            }
            ProceduralPattern.ISLAMIC_STAR -> {
                val cell = (minOf(w, h) / 4f).coerceAtLeast(96f)
                val rOuter = cell * 0.36f
                val rInner = cell * 0.16f
                var cy = cell * 0.5f
                while (cy < h + cell * 0.5f) {
                    var cx = cell * 0.5f
                    while (cx < w + cell * 0.5f) {
                        val path = Path()
                        for (i in 0 until 16) {
                            val angle = i * (Math.PI / 8.0)
                            val r = if (i % 2 == 0) rOuter else rInner
                            val px = cx + (r * cos(angle)).toFloat()
                            val py = cy + (r * sin(angle)).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        canvas.drawPath(path, paint)
                        cx += cell
                    }
                    cy += cell
                }
            }
            ProceduralPattern.NONE -> Unit
        }
        maskCache.put(key, bmp)
        return bmp
    }
}
