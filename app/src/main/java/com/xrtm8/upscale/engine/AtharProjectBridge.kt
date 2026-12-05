package com.xrtm8.upscale.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.PostFormat
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream

data class ImportedAtharProject(
    val title: String,
    val postFormat: PostFormat?,
    val preset: EnhancementPreset?,
    val contrastDelta: Float,
    val shadowsDelta: Float,
    val warmthDelta: Float,
    val vibranceDelta: Float,
    val overlayPngPath: String?,
    val thumbnailPngPath: String?,
)

/**
 * Reads .athar ZIP archives created by XRTM8/Athar-Studio.
 * Extracts project.json color/aspect settings and optional transparent overlay.png.
 */
object AtharProjectBridge {

    private const val MAX_ZIP_ENTRIES = 64
    private const val MAX_MANIFEST_BYTES = 4L * 1024L * 1024L
    private const val MAX_IMAGE_BYTES = 24L * 1024L * 1024L
    private val overlayCache = LruCache<String, Bitmap>(4)

    fun importAtharUri(context: Context, uri: Uri): Result<ImportedAtharProject> = runCatching {
        val rootDir = File(context.cacheDir, "athar_bridge").apply { mkdirs() }
        val workDir = File(rootDir, UUID.randomUUID().toString()).apply { mkdirs() }
        var manifestJson: JSONObject? = null
        var overlayPath: String? = null
        var thumbPath: String? = null

        val input = requireNotNull(context.contentResolver.openInputStream(uri)) {
            "Could not open .athar archive."
        }
        input.use { stream ->
            ZipInputStream(stream).use { zip ->
                var entryCount = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    require(entryCount <= MAX_ZIP_ENTRIES) { "Archive has too many entries." }
                    val name = entry.name
                    if (entry.isDirectory || name.contains("..") || name.startsWith("/")) {
                        zip.closeEntry()
                        continue
                    }
                    when (name) {
                        "project.json" -> {
                            val bytes = readBounded(zip, MAX_MANIFEST_BYTES)
                            manifestJson = JSONObject(bytes.toString(Charsets.UTF_8))
                        }
                        "overlay.png" -> {
                            val bytes = readBounded(zip, MAX_IMAGE_BYTES)
                            val outFile = File(workDir, "overlay.png")
                            outFile.writeBytes(bytes)
                            overlayPath = outFile.absolutePath
                        }
                        "thumbnail.png" -> {
                            val bytes = readBounded(zip, MAX_IMAGE_BYTES)
                            val outFile = File(workDir, "thumbnail.png")
                            outFile.writeBytes(bytes)
                            thumbPath = outFile.absolutePath
                        }
                    }
                    zip.closeEntry()
                }
            }
        }

        val json = requireNotNull(manifestJson) { "Invalid .athar file: missing project.json." }
        val title = json.optString("title", "").ifBlank { "Athar Project" }
        val aspectName = json.optString("aspect_ratio", "")
        val postFormat = when (aspectName) {
            "STORY_9_16" -> PostFormat.REEL
            "PORTRAIT_4_5" -> PostFormat.FEED
            "LANDSCAPE_16_9" -> PostFormat.LANDSCAPE
            else -> null
        }

        val filmPreset = json.optString("film_preset", "")
        val mappedPreset = when {
            filmPreset.contains("CINEMA", ignoreCase = true) || filmPreset.contains("KODAK", ignoreCase = true) ->
                EnhancementPreset.CINEMA
            filmPreset.contains("NIGHT", ignoreCase = true) -> EnhancementPreset.LOW_LIGHT
            filmPreset.contains("EDITORIAL", ignoreCase = true) -> EnhancementPreset.NATURAL
            else -> null
        }

        // Athar contrast defaults to 1.0f (range 0.5..1.5); map to UPSCALE (-1..1).
        val atharContrast = json.optDouble("background_contrast", 1.0).toFloat()
        val atharSat = json.optDouble("background_saturation", 1.0).toFloat()
        val atharShadows = json.optDouble("background_shadows", 0.0).toFloat().coerceIn(-1f, 1f)
        val atharTemp = json.optDouble("background_temperature", 0.0).toFloat().coerceIn(-1f, 1f)

        ImportedAtharProject(
            title = title,
            postFormat = postFormat,
            preset = mappedPreset,
            contrastDelta = ((atharContrast - 1f) * 1.4f).coerceIn(-0.6f, 0.6f),
            shadowsDelta = atharShadows.coerceIn(-0.6f, 0.6f),
            warmthDelta = atharTemp.coerceIn(-0.6f, 0.6f),
            vibranceDelta = ((atharSat - 1f) * 0.6f).coerceIn(0f, 0.6f),
            overlayPngPath = overlayPath,
            thumbnailPngPath = thumbPath,
        )
    }

    fun applyToOptions(project: ImportedAtharProject, current: ExportOptions): ExportOptions {
        val base = if (project.preset != null) current.withPreset(project.preset) else current
        return base.copy(
            postFormat = project.postFormat ?: base.postFormat,
            preset = EnhancementPreset.CUSTOM,
            activeCustomPresetId = null,
            contrastStrength = (base.contrastStrength + project.contrastDelta).coerceIn(-1f, 1f),
            shadowsStrength = (base.shadowsStrength + project.shadowsDelta).coerceIn(-1f, 1f),
            warmthStrength = (base.warmthStrength + project.warmthDelta).coerceIn(-1f, 1f),
            vibranceStrength = (base.vibranceStrength + project.vibranceDelta).coerceIn(0f, 1f),
        )
    }

    fun loadOverlayBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        overlayCache.get(path)?.takeIf { !it.isRecycled }?.let { return it }
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.also { bmp ->
            overlayCache.put(path, bmp)
        }
    }

    /** Removes stale athar_bridge subdirectories except those containing any path in [keepPaths]. */
    fun cleanupStaleCache(context: Context, keepPaths: Set<String>) {
        val rootDir = File(context.cacheDir, "athar_bridge")
        if (!rootDir.exists() || !rootDir.isDirectory) return
        val keepDirs = keepPaths
            .filter { it.isNotBlank() }
            .mapNotNull { File(it).parentFile?.canonicalPath }
            .toSet()
        rootDir.listFiles()?.forEach { child ->
            val canonical = runCatching { child.canonicalPath }.getOrNull()
            if (child.isDirectory && canonical !in keepDirs) {
                child.deleteRecursively()
            } else if (child.isFile && canonical !in keepPaths) {
                child.delete()
            }
        }
    }

    private fun readBounded(zip: ZipInputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            total += n
            require(total <= maxBytes) { "Entry exceeds allowed size." }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
