package com.xrtm8.upscale.engine

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Bounded in-memory LRU cache for Home Screen video thumbnails so scrolling
 * recent exports never re-opens MediaMetadataRetriever for already-decoded items.
 */
object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(32) {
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
}
