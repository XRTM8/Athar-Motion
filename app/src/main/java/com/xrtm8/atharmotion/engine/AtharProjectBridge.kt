package com.xrtm8.atharmotion.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.VideoTextLayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedAtharProject(
    val title: String,
    val postFormat: PostFormat?,
    val preset: EnhancementPreset?,
    val contrastDelta: Float,
    val shadowsDelta: Float,
    val warmthDelta: Float,
    val vibranceDelta: Float,
    val filmGrain: Float = 0f,
    val opticalGlow: Float = 0f,
    val vignette: Float = 0f,
    val flutedGlass: Float = 0f,
    val glitch: Float = 0f,
    val gradientScrim: Float = 0f,
    val splitTone: Float = 0f,
    val textLayers: List<VideoTextLayer> = emptyList(),
    val overlayPngPath: String?,
    val thumbnailPngPath: String?,
)

/**
 * Full-fidelity bridge for .athar ZIP archives created by XRTM8/Athar-Studio.
 * Supports importing & exporting project.json (layers, fonts, and cinematic FX) plus overlay.png.
 */
object AtharProjectBridge {

    private const val MAX_ZIP_ENTRIES = 96
    private const val MAX_MANIFEST_BYTES = 4L * 1024L * 1024L
    private const val MAX_IMAGE_BYTES = 24L * 1024L * 1024L
    private const val MAX_FONT_BYTES = 16L * 1024L * 1024L
    private const val MAX_TOTAL_FONT_BYTES = 48L * 1024L * 1024L
    private const val MAX_OVERLAY_DIM = 4096
    private val overlayCache = LruCache<String, Bitmap>(4)

    fun importAtharUri(context: Context, uri: Uri): Result<ImportedAtharProject> = runCatching {
        val rootDir = File(context.cacheDir, "athar_bridge").apply { mkdirs() }
        val workDir = File(rootDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
        var manifestJson: JSONObject? = null
        var overlayPath: String? = null
        var thumbPath: String? = null
        val importedFontKeys = mutableMapOf<String, String>()
        var totalFontBytes = 0L

        try {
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
                        when {
                            name == "project.json" -> {
                                val bytes = readBounded(zip, MAX_MANIFEST_BYTES)
                                manifestJson = JSONObject(bytes.toString(Charsets.UTF_8))
                            }
                            name == "overlay.png" -> {
                                val bytes = readBounded(zip, MAX_IMAGE_BYTES)
                                val outFile = File(workDir, "overlay.png")
                                outFile.writeBytes(bytes)
                                overlayPath = outFile.absolutePath
                            }
                            name == "thumbnail.png" -> {
                                val bytes = readBounded(zip, MAX_IMAGE_BYTES)
                                val outFile = File(workDir, "thumbnail.png")
                                outFile.writeBytes(bytes)
                                thumbPath = outFile.absolutePath
                            }
                            name.startsWith("fonts/") && (name.endsWith(".ttf", true) || name.endsWith(".otf", true)) -> {
                                val fontFileName = File(name).name.replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                if (fontFileName.isNotBlank() && !fontFileName.startsWith(".")) {
                                    val bytes = readBounded(zip, MAX_FONT_BYTES)
                                    totalFontBytes += bytes.size
                                    require(totalFontBytes <= MAX_TOTAL_FONT_BYTES) { "Archive fonts exceed total limit." }
                                    if (VideoFontManager.isValidFontHeader(bytes)) {
                                        val outFont = File(fontsDir, fontFileName)
                                        outFont.writeBytes(bytes)
                                        importedFontKeys[fontFileName] = "custom:$fontFileName"
                                        val baseName = outFont.nameWithoutExtension
                                        if (baseName.isNotBlank()) {
                                            importedFontKeys[baseName] = "custom:$fontFileName"
                                        }
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }

            val json = requireNotNull(manifestJson) { "Invalid .athar file: missing project.json." }
            parseProjectJson(
                json = json,
                overlayPath = overlayPath,
                thumbPath = thumbPath,
                importedFontKeys = importedFontKeys,
            )
        } catch (t: Throwable) {
            workDir.deleteRecursively()
            throw t
        }
    }

    internal fun parseProjectJson(
        json: JSONObject,
        overlayPath: String? = null,
        thumbPath: String? = null,
        importedFontKeys: Map<String, String> = emptyMap(),
    ): ImportedAtharProject {
        val title = json.optString("title", "").ifBlank { "Athar Project" }
        val aspectName = json.optString("aspect_ratio", "")
        val postFormat = when (aspectName) {
            "STORY_9_16" -> PostFormat.REEL
            "PORTRAIT_4_5" -> PostFormat.FEED
            "LANDSCAPE_16_9" -> PostFormat.LANDSCAPE
            else -> null
        }

        val filmPreset = json.optString("film_preset", "")
        val isGrayscale = json.optBoolean("background_grayscale", false)
        val mappedPreset = when {
            isGrayscale || filmPreset.contains("NOIR", ignoreCase = true) || filmPreset.contains("BW", ignoreCase = true) ->
                EnhancementPreset.BW_NOIR
            filmPreset.contains("GOLD", ignoreCase = true) || filmPreset.contains("KODAK", ignoreCase = true) ->
                EnhancementPreset.KODAK_GOLD
            filmPreset.contains("CINESTILL", ignoreCase = true) || filmPreset.contains("800T", ignoreCase = true) ->
                EnhancementPreset.CINESTILL_800T
            filmPreset.contains("CINEMA", ignoreCase = true) -> EnhancementPreset.CINEMA
            filmPreset.contains("NIGHT", ignoreCase = true) -> EnhancementPreset.LOW_LIGHT
            filmPreset.contains("EDITORIAL", ignoreCase = true) -> EnhancementPreset.NATURAL
            else -> null
        }

        val atharContrast = json.optDouble("background_contrast", 1.0).toFloat()
        val atharSat = json.optDouble("background_saturation", 1.0).toFloat()
        val atharShadows = json.optDouble("background_shadows", 0.0).toFloat().coerceIn(-1f, 1f)
        val atharTemp = json.optDouble("background_temperature", 0.0).toFloat().coerceIn(-1f, 1f)

        val filmGrain = json.optDouble("film_grain", 0.0).toFloat().coerceIn(0f, 1f)
        val opticalGlow = json.optDouble("glow_intensity", 0.0).toFloat().coerceIn(0f, 1f)
        val vignette = json.optDouble("background_vignette", 0.0).toFloat().coerceIn(0f, 1f)
        val flutedGlass = json.optDouble("fluted_glass_intensity", 0.0).toFloat().coerceIn(0f, 1f)
        val glitch = json.optDouble("glitch_rgb_split", 0.0).toFloat().coerceIn(0f, 1f)
        val scrimEnabled = json.optBoolean("scrim_enabled", false)
        val scrimOpacity = if (scrimEnabled) json.optDouble("scrim_opacity", 0.65).toFloat().coerceIn(0f, 1f) else 0f
        val shSat = json.optDouble("tc_sh_sat", 0.0).toFloat()
        val hiSat = json.optDouble("tc_hi_sat", 0.0).toFloat()
        val splitTone = ((hiSat - shSat) * 1.4f).coerceIn(-1f, 1f)

        val parsedLayers = parseAtharLayers(json, importedFontKeys)

        return ImportedAtharProject(
            title = title,
            postFormat = postFormat,
            preset = mappedPreset,
            contrastDelta = ((atharContrast - 1f) * 1.4f).coerceIn(-0.6f, 0.6f),
            shadowsDelta = atharShadows.coerceIn(-0.6f, 0.6f),
            warmthDelta = atharTemp.coerceIn(-0.6f, 0.6f),
            vibranceDelta = ((atharSat - 1f) * 0.6f).coerceIn(0f, 0.6f),
            filmGrain = filmGrain,
            opticalGlow = opticalGlow,
            vignette = vignette,
            flutedGlass = flutedGlass,
            glitch = glitch,
            gradientScrim = scrimOpacity,
            splitTone = splitTone,
            textLayers = parsedLayers,
            overlayPngPath = overlayPath,
            thumbnailPngPath = thumbPath,
        )
    }

    private fun parseAtharLayers(
        json: JSONObject,
        importedFontKeys: Map<String, String>,
    ): List<VideoTextLayer> {
        val arr = json.optJSONArray("layers") ?: return emptyList()
        val result = mutableListOf<VideoTextLayer>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (!obj.optBoolean("is_visible", true)) continue
            val text = obj.optString("raw_text", "").ifBlank { obj.optString("display_text", "") }
            if (text.isBlank()) continue

            val customFontName = obj.optString("custom_font_name", "").trim()
            val customFontPath = obj.optString("custom_font_path", "").trim()
            val customFileKey = File(customFontPath).name
            val selectedFont = obj.optString("selected_font", "")
            val resolvedFontKey = importedFontKeys[customFileKey]
                ?: importedFontKeys[customFontName]
                ?: when {
                    selectedFont.contains("BOLD", ignoreCase = true) -> "tajawal_bold"
                    selectedFont.contains("SERIF", ignoreCase = true) || selectedFont.contains("AMIRI", ignoreCase = true) -> "serif_bold"
                    else -> "tajawal_bold"
                }

            val customColor = obj.optLong("custom_color", 0L)
            val colorArgb = if (customColor != 0L) customColor.toInt() else 0xFFFFFFFF.toInt()
            val strokeColor = obj.optLong("stroke_color", 0xCC000000L).toInt()
            val strokeWidth = obj.optDouble("stroke_width", 2.5).toFloat().coerceIn(0f, 16f)
            val shadowRadius = obj.optDouble("shadow_radius", 4.0).toFloat()

            result += VideoTextLayer(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                text = text,
                fontKey = resolvedFontKey,
                fontSizeSp = obj.optDouble("font_size", 28.0).toFloat().coerceIn(14f, 80f),
                colorArgb = colorArgb,
                strokeColorArgb = strokeColor,
                strokeWidthPx = strokeWidth,
                hasShadow = shadowRadius > 0.1f,
                kashidaLevel = obj.optInt("stretch_level", 0).coerceIn(0, 3),
                normX = (0.5f + obj.optDouble("norm_offset_x", 0.0).toFloat()).coerceIn(0.05f, 0.95f),
                normY = (0.5f + obj.optDouble("norm_offset_y", 0.0).toFloat()).coerceIn(0.05f, 0.95f),
                rotationDeg = obj.optDouble("rotation_angle", 0.0).toFloat(),
                scale = obj.optDouble("scale_factor", 1.0).toFloat().coerceIn(0.4f, 3.5f),
            )
        }
        return result
    }

    fun applyToOptions(project: ImportedAtharProject, current: ExportOptions): ExportOptions {
        val base = if (project.preset != null) current.withPreset(project.preset) else current
        val hasEditableLayers = project.textLayers.isNotEmpty()
        return base.copy(
            postFormat = project.postFormat ?: base.postFormat,
            preset = EnhancementPreset.CUSTOM,
            activeCustomPresetId = null,
            contrastStrength = (base.contrastStrength + project.contrastDelta).coerceIn(-1f, 1f),
            shadowsStrength = (base.shadowsStrength + project.shadowsDelta).coerceIn(-1f, 1f),
            warmthStrength = (base.warmthStrength + project.warmthDelta).coerceIn(-1f, 1f),
            vibranceStrength = (base.vibranceStrength + project.vibranceDelta).coerceIn(0f, 1f),
            filmGrainStrength = maxOf(base.filmGrainStrength, project.filmGrain),
            opticalGlowStrength = maxOf(base.opticalGlowStrength, project.opticalGlow),
            vignetteStrength = maxOf(base.vignetteStrength, project.vignette),
            flutedGlassStrength = maxOf(base.flutedGlassStrength, project.flutedGlass),
            glitchStrength = maxOf(base.glitchStrength, project.glitch),
            gradientScrimStrength = maxOf(base.gradientScrimStrength, project.gradientScrim),
            splitToneWarmth = if (kotlin.math.abs(project.splitTone) > 0.01f) project.splitTone else base.splitToneWarmth,
            textLayers = if (hasEditableLayers) project.textLayers else base.textLayers,
            // Avoid double-drawing text when editable layers were imported directly.
            atharOverlayEnabled = !hasEditableLayers && project.overlayPngPath != null,
        )
    }

    fun exportToAtharUri(
        context: Context,
        options: ExportOptions,
        title: String,
        destUri: Uri,
    ): Result<Unit> = runCatching {
        val json = buildExportJson(options, title)
        val outStream = requireNotNull(context.contentResolver.openOutputStream(destUri, "w")) {
            "Could not open destination .athar file."
        }
        outStream.use { rawOut ->
            ZipOutputStream(rawOut).use { zip ->
                zip.putNextEntry(ZipEntry("project.json"))
                zip.write(json.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                if (options.textLayers.isNotEmpty()) {
                    val (exportW, exportH) = com.xrtm8.atharmotion.model.ExportPlanCalculator.targetDimensions(
                        format = options.postFormat,
                        resolution = com.xrtm8.atharmotion.model.OutputResolution.FHD_1080P,
                    )
                    val overlayBmp = TextOverlayRenderer.renderFrameBitmap(
                        context = context,
                        layers = options.textLayers,
                        width = exportW,
                        height = exportH,
                        positionMs = 0L,
                    )
                    try {
                        zip.putNextEntry(ZipEntry("overlay.png"))
                        overlayBmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                        zip.closeEntry()
                    } finally {
                        overlayBmp.recycle()
                    }

                    val fontsDir = File(context.filesDir, "fonts")
                    options.textLayers
                        .map { it.fontKey }
                        .filter { it.startsWith("custom:") }
                        .distinct()
                        .forEach { key ->
                            val fontFile = File(fontsDir, key.removePrefix("custom:"))
                            val isContained = runCatching {
                                fontFile.canonicalPath.startsWith(fontsDir.canonicalPath + File.separator)
                            }.getOrDefault(false)
                            if (isContained && fontFile.exists() && fontFile.isFile) {
                                zip.putNextEntry(ZipEntry("fonts/${fontFile.name}"))
                                fontFile.inputStream().use { it.copyTo(zip) }
                                zip.closeEntry()
                            }
                        }
                }
            }
        }
    }

    internal fun buildExportJson(options: ExportOptions, title: String): JSONObject {
        val aspectRatio = when (options.postFormat) {
            PostFormat.FEED -> "PORTRAIT_4_5"
            PostFormat.LANDSCAPE -> "LANDSCAPE_16_9"
            else -> "STORY_9_16"
        }
        val filmPreset = when (options.preset) {
            EnhancementPreset.KODAK_GOLD -> "KODAK_GOLD"
            EnhancementPreset.CINESTILL_800T -> "CINESTILL_800T"
            EnhancementPreset.BW_NOIR -> "BW_NOIR"
            EnhancementPreset.CINEMA -> "CINEMA"
            EnhancementPreset.LOW_LIGHT -> "NIGHT"
            else -> "NONE"
        }
        val layersArr = JSONArray()
        options.textLayers.forEach { layer ->
            layersArr.put(
                JSONObject().apply {
                    put("id", layer.id)
                    put("raw_text", layer.text)
                    put("display_text", PureArabicKashida.apply(layer.text, layer.kashidaLevel))
                    put("stretch_level", layer.kashidaLevel)
                    put("font_size", layer.fontSizeSp.toDouble())
                    put("custom_color", layer.colorArgb.toLong() and 0xFFFFFFFFL)
                    put("stroke_width", layer.strokeWidthPx.toDouble())
                    put("stroke_color", layer.strokeColorArgb.toLong() and 0xFFFFFFFFL)
                    put("shadow_radius", if (layer.hasShadow) 6.0 else 0.0)
                    put("rotation_angle", layer.rotationDeg.toDouble())
                    put("scale_factor", layer.scale.toDouble())
                    put("norm_offset_x", (layer.normX - 0.5f).toDouble())
                    put("norm_offset_y", (layer.normY - 0.5f).toDouble())
                    put("is_visible", true)
                    if (layer.fontKey.startsWith("custom:")) {
                        val fn = layer.fontKey.removePrefix("custom:")
                        put("custom_font_name", fn)
                        put("custom_font_path", "fonts/$fn")
                    }
                },
            )
        }
        return JSONObject().apply {
            put("title", title.ifBlank { "Athar Motion Project" })
            put("aspect_ratio", aspectRatio)
            put("film_preset", filmPreset)
            put("background_contrast", (1.0f + options.contrastStrength / 1.4f).toDouble())
            put("background_saturation", (1.0f + options.vibranceStrength / 0.6f).toDouble())
            put("background_shadows", options.shadowsStrength.toDouble())
            put("background_temperature", options.warmthStrength.toDouble())
            put("background_vignette", options.vignetteStrength.toDouble())
            put("background_grayscale", options.preset == EnhancementPreset.BW_NOIR)
            put("film_grain", options.filmGrainStrength.toDouble())
            put("glow_intensity", options.opticalGlowStrength.toDouble())
            put("fluted_glass_intensity", options.flutedGlassStrength.toDouble())
            put("glitch_rgb_split", options.glitchStrength.toDouble())
            put("scrim_enabled", options.gradientScrimStrength > 0.01f)
            put("scrim_opacity", options.gradientScrimStrength.toDouble())
            put("layers", layersArr)
            options.textLayers.firstOrNull()?.let { first ->
                put("active_layer_id", first.id)
            }
        }
    }

    fun loadOverlayBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        overlayCache.get(path)?.takeIf { !it.isRecycled }?.let { return it }
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > MAX_OVERLAY_DIM || bounds.outHeight / sample > MAX_OVERLAY_DIM) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, decodeOpts)
        }.getOrNull()?.also { bmp ->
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
