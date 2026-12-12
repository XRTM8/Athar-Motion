package com.xrtm8.atharmotion.engine

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

/**
 * Safe, centralized wrapper for [MediaMetadataRetriever] ensuring guaranteed release().
 */
object MediaRetrieverHelper {
    inline fun <T> withRetriever(context: Context, uri: Uri, block: (MediaMetadataRetriever) -> T): T? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            block(retriever)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractDurationMs(context: Context, uri: Uri): Long {
        return withRetriever(context, uri) { retriever ->
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } ?: 0L
    }
}
