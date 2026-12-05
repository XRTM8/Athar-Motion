package com.xrtm8.atharmotion.engine

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Bounded in-memory LRU cache for Home Screen video thumbnails so scrolling
 * recent exports never re-opens MediaMetadataRetriever for already-decoded items.
 */
object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }

        override fun entryRemoved(evicted: Boolean, key: String, oldValue: Bitmap, newValue: Bitmap?) {
            // Let GC reclaim evicted bitmaps safely without crashing in-flight Compose Image draws.
        }
    }

    fun get(key: String): Bitmap? = cache.get(key)?.takeIf { !it.isRecycled }

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun remove(key: String) {
        cache.remove(key)
    }

    private val trimStripCache = LruCache<String, List<Bitmap>>(4)

    fun getTrimStrip(uriString: String): List<Bitmap>? =
        trimStripCache.get(uriString)?.takeIf { list -> list.isNotEmpty() && list.none { it.isRecycled } }

    fun putTrimStrip(uriString: String, frames: List<Bitmap>) {
        if (frames.isNotEmpty()) {
            trimStripCache.put(uriString, frames)
        }
    }

    private val waveformCache = LruCache<String, List<Float>>(8)

    fun getWaveform(uriString: String): List<Float>? =
        waveformCache.get(uriString)?.takeIf { it.isNotEmpty() }

    fun putWaveform(uriString: String, bars: List<Float>) {
        if (bars.isNotEmpty()) {
            waveformCache.put(uriString, bars)
        }
    }
}
