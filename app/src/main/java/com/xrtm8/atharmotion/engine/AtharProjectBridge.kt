package com.xrtm8.atharmotion.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.xrtm8.atharmotion.model.AtmosphereMask
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.KenBurnsMode
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.ProceduralPattern
import com.xrtm8.atharmotion.model.TextAnimationMode
import com.xrtm8.atharmotion.model.VideoTextLayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.CRC32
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
    val shadowWarmth: Float = 0f,
    val midtoneTint: Float = 0f,
    val highlightWarmth: Float = 0f,
    val proceduralPattern: ProceduralPattern = ProceduralPattern.NONE,
    val proceduralPatternAlpha: Float = 0.25f,
    val textLayers: List<VideoTextLayer> = emptyList(),
    val overlayPngPath: String?,
    val thumbnailPngPath: String?,
    val kenBurnsMode: KenBurnsMode? = null,
    val atmosphereMask: AtmosphereMask? = null,
    val atmosphereMaskOpacity: Float? = null,
    val playbackSpeed: Float? = null,
    val overlayMode: String = "full_baked",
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
                            name == "thumbnail.png" || name == "thumbnail.webp" -> {
                                val bytes = readBounded(zip, MAX_IMAGE_BYTES)
                                val outFile = File(workDir, name)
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
        val canvas = json.optJSONObject("canvas") ?: json
        val aspectName = canvas.optString("aspect_ratio", "")
        val postFormat = when (aspectName) {
            "STORY_9_16" -> PostFormat.REEL
            "PORTRAIT_4_5" -> PostFormat.FEED
            "LANDSCAPE_16_9" -> PostFormat.LANDSCAPE
            else -> null
        }

        val filmPreset = canvas.optString("film_preset", "")
        val isGrayscale = canvas.optBoolean("background_grayscale", false)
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

        val atharContrast = canvas.optDouble("background_contrast", 1.0).toFloat()
        val atharSat = canvas.optDouble("background_saturation", 1.0).toFloat()
        val atharShadows = canvas.optDouble("background_shadows", 0.0).toFloat().coerceIn(-1f, 1f)
        val atharTemp = canvas.optDouble("background_temperature", 0.0).toFloat().coerceIn(-1f, 1f)

        val filmGrain = canvas.optDouble("film_grain", 0.0).toFloat().coerceIn(0f, 1f)
        val opticalGlow = canvas.optDouble("glow_intensity", 0.0).toFloat().coerceIn(0f, 1f)
        val vignette = canvas.optDouble("background_vignette", 0.0).toFloat().coerceIn(0f, 1f)
        val flutedGlass = canvas.optDouble("fluted_glass_intensity", 0.0).toFloat().coerceIn(0f, 1f)
        val glitch = canvas.optDouble("glitch_rgb_split", 0.0).toFloat().coerceIn(0f, 1f)
        val scrimEnabled = canvas.optBoolean("scrim_enabled", false)
        val scrimOpacity = if (scrimEnabled) canvas.optDouble("scrim_opacity", 0.65).toFloat().coerceIn(0f, 1f) else 0f
        val shSat = canvas.optDouble("tc_sh_sat", 0.0).toFloat()
        val hiSat = canvas.optDouble("tc_hi_sat", 0.0).toFloat()
        val splitTone = ((hiSat - shSat) * 1.4f).coerceIn(-1f, 1f)

        val gradingEnabled = canvas.optBoolean("color_grading_enabled", false)
        val shadowWarmth = if (gradingEnabled) {
            ((canvas.optDouble("lift_red", 0.0) - canvas.optDouble("lift_blue", 0.0)) * 2.0).toFloat().coerceIn(-1f, 1f)
        } else 0f
        val midtoneTint = if (gradingEnabled) {
            (-canvas.optDouble("gamma_green", 0.0) * 3.0).toFloat().coerceIn(-1f, 1f)
        } else 0f
        val highlightWarmth = if (gradingEnabled) {
            ((canvas.optDouble("gain_red", 0.0) - canvas.optDouble("gain_blue", 0.0)) * 2.0).toFloat().coerceIn(-1f, 1f)
        } else 0f

        val patternType = canvas.optString("pattern_type", "NONE")
        val proceduralPattern = when {
            patternType.equals("GRID", ignoreCase = true) -> ProceduralPattern.GRID
            patternType.contains("DOT", ignoreCase = true) || patternType.contains("HALFTONE", ignoreCase = true) -> ProceduralPattern.DOTS
            patternType.contains("FRAME", ignoreCase = true) || patternType.contains("BORDER", ignoreCase = true) -> ProceduralPattern.FRAME_BORDER
            patternType.contains("ISLAMIC", ignoreCase = true) || patternType.contains("STAR", ignoreCase = true) || patternType.contains("GEOMETRIC", ignoreCase = true) -> ProceduralPattern.ISLAMIC_STAR
            else -> ProceduralPattern.NONE
        }
        val proceduralPatternAlpha = canvas.optDouble("pattern_opacity", 0.25).toFloat().coerceIn(0.05f, 1f)

        val motionObj = json.optJSONObject("motion")
        val layerTimings = motionObj?.optJSONObject("layer_timings")
        val parsedLayers = parseAtharLayers(canvas, importedFontKeys, layerTimings)

        val kenBurns = motionObj?.optString("ken_burns_mode", "")?.let { name ->
            KenBurnsMode.entries.firstOrNull { it.name == name }
        }
        val atmMask = motionObj?.optString("atmosphere_mask", "")?.let { name ->
            AtmosphereMask.entries.firstOrNull { it.name == name }
        }
        val atmOpacity = motionObj?.takeIf { it.has("atmosphere_mask_opacity") }
            ?.optDouble("atmosphere_mask_opacity", 0.7)?.toFloat()?.coerceIn(0.1f, 1f)
        val speed = motionObj?.takeIf { it.has("playback_speed") }
            ?.optDouble("playback_speed", 1.0)?.toFloat()?.coerceIn(0.5f, 2.0f)
        val overlayMode = json.optString("overlay_mode", "full_baked").ifBlank { "full_baked" }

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
            shadowWarmth = shadowWarmth,
            midtoneTint = midtoneTint,
            highlightWarmth = highlightWarmth,
            proceduralPattern = proceduralPattern,
            proceduralPatternAlpha = proceduralPatternAlpha,
            textLayers = parsedLayers,
            overlayPngPath = overlayPath,
            thumbnailPngPath = thumbPath,
            kenBurnsMode = kenBurns,
            atmosphereMask = atmMask,
            atmosphereMaskOpacity = atmOpacity,
            playbackSpeed = speed,
            overlayMode = overlayMode,
        )
    }

    private fun parseAtharLayers(
        json: JSONObject,
        importedFontKeys: Map<String, String>,
        layerTimings: JSONObject? = null,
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
            val atharFontKey = obj.optString("athar_font_key", "").trim()
            val resolvedFontKey = atharFontKey.takeIf { it.isNotBlank() }
                ?: importedFontKeys[customFileKey]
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
            val kashidaModeName = obj.optString("kashida_mode", "")
            val kashidaMode = com.xrtm8.atharmotion.model.KashidaMode.entries.firstOrNull { it.name == kashidaModeName }
                ?: com.xrtm8.atharmotion.model.KashidaMode.SMART
            val spansArr = obj.optJSONArray("text_spans") ?: obj.optJSONArray("word_spans")
            val wordRanges = computeWordCharRanges(text)
            val parsedSpans = buildList {
                if (spansArr != null) {
                    for (j in 0 until spansArr.length()) {
                        val sObj = spansArr.optJSONObject(j) ?: continue
                        val wi = when {
                            sObj.has("wordIndex") -> sObj.optInt("wordIndex", -1)
                            sObj.has("word_index") -> sObj.optInt("word_index", -1)
                            sObj.has("s") && sObj.has("e") -> {
                                val sChar = sObj.optInt("s", -1)
                                wordRanges.indexOfFirst { range -> sChar in range }
                            }
                            else -> -1
                        }
                        if (wi < 0) continue
                        val cVal = when {
                            sObj.has("colorArgb") -> sObj.optInt("colorArgb", 0xFFD4AF37.toInt())
                            sObj.has("tc") -> sObj.optLong("tc", 0xFFD4AF37L).toInt()
                            sObj.has("color") -> sObj.optLong("color", 0xFFD4AF37L).toInt()
                            else -> 0xFFD4AF37.toInt()
                        }
                        val scVal = when {
                            sObj.has("scale") -> sObj.optDouble("scale", 1.0)
                            sObj.has("sc") -> sObj.optDouble("sc", 1.0)
                            else -> 1.0
                        }.toFloat().coerceIn(0.6f, 2.0f)
                        add(
                            com.xrtm8.atharmotion.model.TextWordSpan(
                                wordIndex = wi,
                                colorArgb = cVal,
                                scaleFactor = scVal,
                            ),
                        )
                    }
                }
            }
            val glassBackdrop = if (obj.optBoolean("enable_glass_backdrop", false)) {
                obj.optDouble("glass_backdrop_opacity", 0.65).toFloat().coerceIn(0f, 0.85f)
            } else {
                obj.optDouble("backdrop_alpha", 0.0).toFloat().coerceIn(0f, 0.85f)
            }
            val curveRaw = if (obj.has("curve_amount")) {
                obj.optDouble("curve_amount", 0.0).toFloat()
            } else if (obj.optBoolean("is_curved", false)) {
                (obj.optDouble("curve_angle", 0.0).toFloat() / 180f).coerceIn(-1f, 1f)
            } else 0f

            val layerId = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val timingObj = layerTimings?.optJSONObject(layerId)
            val animMode = timingObj?.optString("animation_mode", "")?.let { name ->
                TextAnimationMode.entries.firstOrNull { it.name == name }
            } ?: TextAnimationMode.NONE
            val startMs = timingObj?.optLong("start_ms", 0L)?.coerceAtLeast(0L) ?: 0L
            val endMs = if (timingObj != null && timingObj.has("end_ms") && !timingObj.isNull("end_ms")) {
                timingObj.optLong("end_ms").coerceAtLeast(startMs + 200L)
            } else null

            result += VideoTextLayer(
                id = layerId,
                text = text,
                fontKey = resolvedFontKey,
                fontSizeSp = obj.optDouble("font_size", 28.0).toFloat().coerceIn(14f, 80f),
                colorArgb = colorArgb,
                strokeColorArgb = strokeColor,
                strokeWidthPx = strokeWidth,
                hasShadow = shadowRadius > 0.1f,
                backdropAlpha = glassBackdrop,
                backdropColorArgb = obj.optLong("glass_backdrop_color", 0xFF141418L).toInt(),
                balanceLines = obj.optBoolean("balance_lines", false),
                kashidaLevel = obj.optInt("stretch_level", 0).coerceIn(0, 3),
                kashidaMode = kashidaMode,
                lineHeightMult = obj.optDouble("line_height_mult", 1.15).toFloat().coerceIn(0.8f, 2.0f),
                curveAmount = curveRaw.coerceIn(-1f, 1f),
                spans = parsedSpans,
                normX = (0.5f + obj.optDouble("norm_offset_x", 0.0).toFloat()).coerceIn(0.05f, 0.95f),
                normY = (0.5f + obj.optDouble("norm_offset_y", 0.0).toFloat()).coerceIn(0.05f, 0.95f),
                rotationDeg = obj.optDouble("rotation_angle", 0.0).toFloat(),
                scale = obj.optDouble("scale_factor", 1.0).toFloat().coerceIn(0.4f, 3.5f),
                startMs = startMs,
                endMs = endMs,
                animationMode = animMode,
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
            contrastStrength = (if (project.preset != null) base.contrastStrength + project.contrastDelta else project.contrastDelta).coerceIn(-1f, 1f),
            shadowsStrength = (if (project.preset != null) base.shadowsStrength + project.shadowsDelta else project.shadowsDelta).coerceIn(-1f, 1f),
            warmthStrength = (if (project.preset != null) base.warmthStrength + project.warmthDelta else project.warmthDelta).coerceIn(-1f, 1f),
            vibranceStrength = (if (project.preset != null) base.vibranceStrength + project.vibranceDelta else project.vibranceDelta).coerceIn(0f, 1f),
            filmGrainStrength = if (project.preset != null) maxOf(base.filmGrainStrength, project.filmGrain) else project.filmGrain,
            opticalGlowStrength = if (project.preset != null) maxOf(base.opticalGlowStrength, project.opticalGlow) else project.opticalGlow,
            vignetteStrength = if (project.preset != null) maxOf(base.vignetteStrength, project.vignette) else project.vignette,
            flutedGlassStrength = project.flutedGlass,
            glitchStrength = project.glitch,
            gradientScrimStrength = project.gradientScrim,
            splitToneWarmth = if (kotlin.math.abs(project.splitTone) > 0.01f) project.splitTone else base.splitToneWarmth,
            shadowWarmth = if (kotlin.math.abs(project.shadowWarmth) > 0.01f) project.shadowWarmth else base.shadowWarmth,
            midtoneTint = if (kotlin.math.abs(project.midtoneTint) > 0.01f) project.midtoneTint else base.midtoneTint,
            highlightWarmth = if (kotlin.math.abs(project.highlightWarmth) > 0.01f) project.highlightWarmth else base.highlightWarmth,
            proceduralPattern = if (project.proceduralPattern != ProceduralPattern.NONE) project.proceduralPattern else base.proceduralPattern,
            proceduralPatternAlpha = if (project.proceduralPattern != ProceduralPattern.NONE) project.proceduralPatternAlpha else base.proceduralPatternAlpha,
            kenBurnsMode = project.kenBurnsMode ?: base.kenBurnsMode,
            atmosphereMask = project.atmosphereMask ?: base.atmosphereMask,
            atmosphereMaskOpacity = project.atmosphereMaskOpacity ?: base.atmosphereMaskOpacity,
            playbackSpeed = project.playbackSpeed ?: base.playbackSpeed,
            textLayers = if (hasEditableLayers) project.textLayers else base.textLayers,
            // Avoid double-drawing text when editable layers were imported directly.
            atharOverlayEnabled = (project.overlayMode == "graphics_only" || !hasEditableLayers) && project.overlayPngPath != null,
        )
    }

    fun exportToAtharUri(
        context: Context,
        options: ExportOptions,
        title: String,
        destUri: Uri,
    ): Result<Unit> = runCatching {
        val outStream = requireNotNull(context.contentResolver.openOutputStream(destUri, "w")) {
            "Could not open destination .athar file."
        }
        writeAtharArchive(context, options, title, outStream)
    }

    fun exportToTempAtharFile(
        context: Context,
        options: ExportOptions,
        title: String,
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "athar_bridge").apply { mkdirs() }
        val safeName = title.ifBlank { "AtharMotion" }
            .replace(Regex("[^A-Za-z0-9\\u0600-\\u06FF_-]+"), "_")
            .take(28)
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis() % 100_000}.athar")
        outFile.outputStream().use { writeAtharArchive(context, options, title, it) }
        outFile
    }

    fun launchAtharStudioWithFile(
        context: Context,
        file: File,
        mimeType: String,
    ) {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val directIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            setPackage("app.xrtm8.athar")
            type = mimeType
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooserTitle = "Athar Studio"
        val target = if (directIntent.resolveActivity(context.packageManager) != null) {
            directIntent
        } else {
            android.content.Intent.createChooser(
                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                chooserTitle,
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(target)
    }

    private fun writeStoredZipEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        val crc = CRC32().apply { update(bytes) }.value
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            this.crc = crc
        }
        zip.putNextEntry(entry)
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun computeWordCharRanges(text: String): List<IntRange> {
        val ranges = mutableListOf<IntRange>()
        var idx = 0
        val len = text.length
        while (idx < len) {
            while (idx < len && text[idx].isWhitespace()) idx++
            if (idx >= len) break
            val start = idx
            while (idx < len && !text[idx].isWhitespace()) idx++
            ranges += start until idx
        }
        return ranges
    }

    private fun writeAtharArchive(
        context: Context,
        options: ExportOptions,
        title: String,
        outStream: java.io.OutputStream,
    ) {
        val json = buildExportJson(options, title)
        outStream.use { rawOut ->
            ZipOutputStream(rawOut).use { zip ->
                // 1) Manifest first (DEFLATED) for instant metadata inspection.
                zip.putNextEntry(ZipEntry("project.json"))
                zip.write(json.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                if (options.textLayers.isNotEmpty()) {
                    // 2) Fast 512px WebP thumbnail (STORED, no redundant recompression).
                    val (exportW, exportH) = com.xrtm8.atharmotion.model.ExportPlanCalculator.targetDimensions(
                        format = options.postFormat,
                        resolution = com.xrtm8.atharmotion.model.OutputResolution.FHD_1080P,
                    )
                    val scale = 512f / maxOf(exportW, exportH).coerceAtLeast(1)
                    val thumbW = (exportW * scale).toInt().coerceAtLeast(64)
                    val thumbH = (exportH * scale).toInt().coerceAtLeast(64)
                    val thumbBmp = TextOverlayRenderer.renderFrameBitmap(
                        context = context,
                        layers = options.textLayers,
                        width = thumbW,
                        height = thumbH,
                        positionMs = 0L,
                    )
                    try {
                        val baos = ByteArrayOutputStream()
                        val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        thumbBmp.compress(fmt, 85, baos)
                        writeStoredZipEntry(zip, "thumbnail.webp", baos.toByteArray())
                    } finally {
                        thumbBmp.recycle()
                    }

                    // 3) Custom fonts (STORED).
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
                                writeStoredZipEntry(zip, "fonts/${fontFile.name}", fontFile.readBytes())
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
        val timingsObj = JSONObject()
        options.textLayers.forEach { layer ->
            val wordRanges = computeWordCharRanges(layer.text)
            layersArr.put(
                JSONObject().apply {
                    put("id", layer.id)
                    put("raw_text", layer.text)
                    put("display_text", PureArabicKashida.apply(layer.text, layer.kashidaLevel, balanceLines = layer.balanceLines, mode = layer.kashidaMode))
                    put("stretch_level", layer.kashidaLevel)
                    put("kashida_mode", layer.kashidaMode.name)
                    put("line_height_mult", layer.lineHeightMult.toDouble())
                    put("curve_amount", layer.curveAmount.toDouble())
                    put("is_curved", kotlin.math.abs(layer.curveAmount) > 0.05f)
                    put("curve_angle", (layer.curveAmount * 180f).toDouble())
                    put("backdrop_alpha", layer.backdropAlpha.toDouble())
                    put("enable_glass_backdrop", layer.backdropAlpha > 0.01f)
                    put("glass_backdrop_opacity", layer.backdropAlpha.toDouble())
                    put("glass_backdrop_color", layer.backdropColorArgb.toLong() and 0xFFFFFFFFL)
                    put("balance_lines", layer.balanceLines)
                    put("athar_font_key", layer.fontKey)
                    if (layer.spans.isNotEmpty()) {
                        put(
                            "text_spans",
                            JSONArray().apply {
                                layer.spans.forEach { sp ->
                                    val range = wordRanges.getOrNull(sp.wordIndex)
                                    put(
                                        JSONObject().apply {
                                            put("wordIndex", sp.wordIndex)
                                            put("colorArgb", sp.colorArgb)
                                            put("scale", sp.scaleFactor.toDouble())
                                            if (range != null) {
                                                put("s", range.first)
                                                put("e", range.last + 1)
                                            }
                                            put("tc", sp.colorArgb.toLong() and 0xFFFFFFFFL)
                                            put("sc", sp.scaleFactor.toDouble())
                                        },
                                    )
                                }
                            },
                        )
                    }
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
            if (layer.startMs > 0L || layer.endMs != null || layer.animationMode != TextAnimationMode.NONE) {
                timingsObj.put(
                    layer.id,
                    JSONObject().apply {
                        put("start_ms", layer.startMs)
                        layer.endMs?.let { put("end_ms", it) }
                        put("animation_mode", layer.animationMode.name)
                    },
                )
            }
        }
        val hasGrading = kotlin.math.abs(options.shadowWarmth) > 0.01f ||
            kotlin.math.abs(options.midtoneTint) > 0.01f ||
            kotlin.math.abs(options.highlightWarmth) > 0.01f
        val canvasObj = JSONObject().apply {
            put("aspect_ratio", aspectRatio)
            put("film_preset", filmPreset)
            put("is_transparent_bg", true)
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
            put("color_grading_enabled", hasGrading)
            put("lift_red", (options.shadowWarmth * 0.25f).toDouble())
            put("lift_blue", (-options.shadowWarmth * 0.25f).toDouble())
            put("gamma_green", (-options.midtoneTint * 0.33f).toDouble())
            put("gain_red", (options.highlightWarmth * 0.25f).toDouble())
            put("gain_blue", (-options.highlightWarmth * 0.25f).toDouble())
            put("pattern_type", options.proceduralPattern.name)
            put("pattern_opacity", options.proceduralPatternAlpha.toDouble())
            put("layers", layersArr)
            options.textLayers.firstOrNull()?.let { first ->
                put("active_layer_id", first.id)
            }
        }
        val motionObj = JSONObject().apply {
            put("ken_burns_mode", options.kenBurnsMode.name)
            put("atmosphere_mask", options.atmosphereMask.name)
            put("atmosphere_mask_opacity", options.atmosphereMaskOpacity.toDouble())
            put("playback_speed", options.playbackSpeed.toDouble())
            if (timingsObj.length() > 0) {
                put("layer_timings", timingsObj)
            }
        }
        val nowMs = System.currentTimeMillis()
        return JSONObject().apply {
            put("athar_schema_version", 3)
            put("overlay_mode", "graphics_only")
            put("project_id", UUID.randomUUID().toString())
            put("title", title.ifBlank { "Athar Motion Project" })
            put("created_at", nowMs)
            put("updated_at", nowMs)
            put("canvas", canvasObj)
            put("motion", motionObj)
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
