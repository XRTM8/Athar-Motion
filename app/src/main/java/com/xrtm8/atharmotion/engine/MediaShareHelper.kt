package com.xrtm8.atharmotion.engine

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Encapsulates external Android Intent dispatch for sharing and opening exported media.
 */
object MediaShareHelper {

    fun shareVideoUri(context: Context, uriString: String, name: String) {
        val uri = uriString.toUri()
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(share, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openVideoUri(context: Context, uriString: String): Boolean {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriString.toUri(), "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(viewIntent) }.isSuccess
    }

    fun shareAppWithFriends(context: Context) {
        val shareText = "Athar Motion — 100% Local Video & Arabic Design Studio\nhttps://github.com/XRTM8/UPSCALE/releases/latest"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
