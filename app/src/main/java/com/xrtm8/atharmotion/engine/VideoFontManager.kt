package com.xrtm8.atharmotion.engine

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.res.ResourcesCompat
import com.xrtm8.atharmotion.R
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class StudioFontItem(
    val key: String,
    val displayName: String,
    val displayNameAr: String = displayName,
    val isCustom: Boolean = false,
)

/**
 * Manages bundled Arabic/Latin fonts and user-imported TTF/OTF fonts in filesDir/fonts.
 */
object VideoFontManager {
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()

    val bundledFonts: List<StudioFontItem> = listOf(
        StudioFontItem("tajawal_bold", "Tajawal Bold", "تجول عريض"),
        StudioFontItem("tajawal_medium", "Tajawal Medium", "تجول متوسط"),
        StudioFontItem("tajawal_regular", "Tajawal Regular", "تجول عادي"),
        StudioFontItem("sans_bold", "System Bold", "خط حديث"),
        StudioFontItem("serif_bold", "Editorial Serif", "نسخ كلاسيكي"),
        StudioFontItem("mono_bold", "Monospace", "أحادي العرض"),
    )

    fun listAvailableFonts(context: Context): List<StudioFontItem> {
        val dir = File(context.filesDir, "fonts")
        val custom = if (dir.exists() && dir.isDirectory) {
            dir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
                ?.sortedBy { it.name.lowercase() }
                ?.map { file ->
                    StudioFontItem(
                        key = "custom:${file.name}",
                        displayName = file.nameWithoutExtension.take(20),
                        isCustom = true,
                    )
                }
                .orEmpty()
        } else {
            emptyList()
        }
        return bundledFonts + custom
    }

    /** Validates SFNT/OTF/TTC 4-byte magic headers before persisting font bytes. */
    fun isValidFontHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val isTtf = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val isOtf = b0 == 0x4F && b1 == 0x54 && b2 == 0x54 && b3 == 0x4F // OTTO
        val isAppleTtf = b0 == 0x74 && b1 == 0x72 && b2 == 0x75 && b3 == 0x65 // true
        val isTtc = b0 == 0x74 && b1 == 0x74 && b2 == 0x63 && b3 == 0x66 // ttcf
        return isTtf || isOtf || isAppleTtf || isTtc
    }

    private const val MAX_FONT_BYTES = 16 * 1024 * 1024

    fun importFontUri(context: Context, uri: Uri): Result<StudioFontItem> = runCatching {
        val resolver = context.contentResolver
        var fileName = "custom_font.ttf"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && !c.isNull(idx)) {
                    fileName = c.getString(idx)
                }
            }
        }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]+"), "_")
        val ext = if (safeName.endsWith(".otf", true)) ".otf" else ".ttf"
        val finalName = if (safeName.endsWith(".ttf", true) || safeName.endsWith(".otf", true)) {
            safeName
        } else {
            "$safeName$ext"
        }
        val dir = File(context.filesDir, "fonts").apply { mkdirs() }
        val tempFile = File(dir, ".tmp_${System.nanoTime()}_$finalName")
        try {
            val header = ByteArray(4)
            var headerRead = 0
            requireNotNull(resolver.openInputStream(uri)) { "Unable to open font file." }.use { input ->
                tempFile.outputStream().use { out ->
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        if (headerRead < 4) {
                            val toCopy = minOf(read, 4 - headerRead)
                            System.arraycopy(chunk, 0, header, headerRead, toCopy)
                            headerRead += toCopy
                        }
                        total += read
                        require(total <= MAX_FONT_BYTES) { "Font file exceeds 16 MB limit." }
                        out.write(chunk, 0, read)
                    }
                }
            }
            require(headerRead == 4 && isValidFontHeader(header)) { "Invalid font file format." }
            val tf = Typeface.createFromFile(tempFile)
            val outFile = File(dir, finalName)
            if (outFile.exists()) outFile.delete()
            check(tempFile.renameTo(outFile)) { "Unable to save font file." }
            val key = "custom:$finalName"
            typefaceCache[key] = tf
            StudioFontItem(key = key, displayName = outFile.nameWithoutExtension.take(20), isCustom = true)
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    fun resolveTypeface(context: Context, fontKey: String): Typeface {
        typefaceCache[fontKey]?.let { return it }
        var shouldCache = true
        val resolved = when {
            fontKey == "tajawal_bold" ->
                runCatching { ResourcesCompat.getFont(context, R.font.tajawal_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
            fontKey == "tajawal_medium" ->
                runCatching { ResourcesCompat.getFont(context, R.font.tajawal_medium) }.getOrNull() ?: Typeface.DEFAULT
            fontKey == "tajawal_regular" ->
                runCatching { ResourcesCompat.getFont(context, R.font.tajawal_regular) }.getOrNull() ?: Typeface.DEFAULT
            fontKey == "sans_bold" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            fontKey == "serif_bold" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            fontKey == "mono_bold" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            fontKey.startsWith("custom:") -> {
                val fontsDir = File(context.filesDir, "fonts")
                val file = File(fontsDir, fontKey.removePrefix("custom:"))
                val isContained = runCatching {
                    file.canonicalPath.startsWith(fontsDir.canonicalPath + File.separator)
                }.getOrDefault(false)
                if (isContained && file.exists() && file.isFile) {
                    runCatching { Typeface.createFromFile(file) }.getOrNull() ?: run {
                        shouldCache = false
                        Typeface.DEFAULT_BOLD
                    }
                } else {
                    shouldCache = false
                    Typeface.DEFAULT_BOLD
                }
            }
            else -> Typeface.DEFAULT_BOLD
        }
        if (shouldCache) {
            typefaceCache[fontKey] = resolved
        }
        return resolved
    }
}
