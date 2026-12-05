package com.xrtm8.atharmotion.engine

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.xrtm8.atharmotion.BuildConfig
import java.io.File

/**
 * Encapsulates external Android Intent dispatch for sharing and opening exported media.
 */
object MediaShareHelper {

    private fun resolveShareableUri(context: Context, uriString: String): Uri? {
        val parsed = uriString.toUri()
        return if (parsed.scheme.equals("file", ignoreCase = true)) {
            val file = parsed.path?.let(::File) ?: return null
            if (!file.exists()) return null
            runCatching {
                FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
            }.getOrNull()
        } else {
            parsed
        }
    }

    fun shareVideoUri(context: Context, uriString: String, name: String): Boolean {
        val uri = resolveShareableUri(context, uriString) ?: return false
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(share, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser) }.isSuccess
    }

    fun openVideoUri(context: Context, uriString: String): Boolean {
        val uri = resolveShareableUri(context, uriString) ?: return false
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(viewIntent) }.isSuccess
    }

    fun shareAppWithFriends(context: Context): Boolean {
        val shareText = "Athar Motion — 100% Local Video & Arabic Design Studio\nhttps://github.com/XRTM8/Athar-Motion/releases/latest"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser) }.isSuccess
    }
}
