package com.xrtm8.atharmotion.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.xrtm8.atharmotion.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseUpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val expectedSha256: String?,
    val checksumUrl: String? = null,
    val releaseNotes: String = "",
)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class Available(val info: ReleaseUpdateInfo) : UpdateStatus
    data class Downloading(val info: ReleaseUpdateInfo, val progress: Float) : UpdateStatus
    data class ReadyToInstall(val info: ReleaseUpdateInfo, val apkFile: File) : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

object AppUpdater {
    const val REPO_PACKAGE_ID = "com.xrtm8.upscale"
    const val PERMANENT_CERT_SHA256 = "39b2da1a2249a87b340b0c94b1d9098829f6f263bb9636f9743cb2c73aa56925"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/XRTM8/Athar-Motion/releases/latest"
    private const val LATEST_MANIFEST_URL = "https://github.com/XRTM8/Athar-Motion/releases/latest/download/latest.json"
    private const val TRUSTED_DOWNLOAD_PREFIX = "https://github.com/XRTM8/Athar-Motion/releases/download/"

    fun parseVersionCode(versionName: String): Long? {
        val clean = versionName.trim().removePrefix("v").substringBefore('-')
        val parts = clean.split('.')
        if (parts.size != 3) return null
        val major = parts[0].toLongOrNull() ?: return null
        val minor = parts[1].toLongOrNull() ?: return null
        val patch = parts[2].toLongOrNull() ?: return null
        if (major < 0 || minor !in 0..999 || patch !in 0..999) return null
        return major * 1_000_000L + minor * 1_000L + patch
    }

    fun selectBestAsset(
        releaseJson: String,
        supportedAbis: List<String>,
        currentVersionCode: Long,
    ): ReleaseUpdateInfo? {
        val root = JSONObject(releaseJson)
        val tagName = root.optString("tag_name", "").trim()
        val versionName = tagName.removePrefix("v")
        val remoteVersionCode = parseVersionCode(versionName) ?: return null
        if (remoteVersionCode <= currentVersionCode) return null

        val releaseNotes = root.optString("body", "").trim()
        val assets = root.optJSONArray("assets") ?: return null
        val isArm64 = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }

        var arm64Asset: ReleaseUpdateInfo? = null
        var universalAsset: ReleaseUpdateInfo? = null
        var checksumsUrl: String? = null

        for (i in 0 until assets.length()) {
            val item = assets.optJSONObject(i) ?: continue
            val name = item.optString("name", "")
            val url = item.optString("browser_download_url", "")
            if (!url.startsWith(TRUSTED_DOWNLOAD_PREFIX)) continue

            if (name.equals("SHA256SUMS.txt", ignoreCase = true)) {
                checksumsUrl = url
                continue
            }
            if (!name.endsWith(".apk", ignoreCase = true)) continue

            val size = item.optLong("size", 0L)
            val digest = item.optString("digest", "").removePrefix("sha256:").lowercase().takeIf {
                it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' }
            }
            val parsed = ReleaseUpdateInfo(
                versionName = versionName,
                versionCode = remoteVersionCode,
                assetName = name,
                downloadUrl = url,
                sizeBytes = size,
                expectedSha256 = digest,
                releaseNotes = releaseNotes,
            )
            when {
                name.contains("arm64-v8a", ignoreCase = true) -> arm64Asset = parsed
                name.contains("universal", ignoreCase = true) -> universalAsset = parsed
            }
        }

        val chosen = if (isArm64) (arm64Asset ?: universalAsset) else universalAsset
        return chosen?.copy(checksumUrl = checksumsUrl)
    }

    fun parseSha256FromSums(sumsText: String, assetName: String): String? {
        return sumsText.lineSequence()
            .map { it.trim() }
            .firstNotNullOfOrNull { line ->
                if (line.isEmpty()) return@firstNotNullOfOrNull null
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 2) {
                    val hash = parts[0].lowercase()
                    val file = parts.last().removePrefix("*")
                    if (file == assetName && hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) {
                        hash
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
    }

    fun checkLatestRelease(
        currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): Result<ReleaseUpdateInfo?> = runCatching {
        // Prefer static latest.json CDN asset to avoid GitHub API 60 req/hr IP rate-limits.
        val cdnManifest = runCatching { fetchStaticLatestManifest(supportedAbis, currentVersionCode) }
        if (cdnManifest.isSuccess) return@runCatching cdnManifest.getOrNull()

        val conn = openHttpsWithRedirects(
            startUrl = LATEST_RELEASE_API,
            connectTimeoutMs = 8_000,
            readTimeoutMs = 8_000,
            acceptHeader = "application/vnd.github+json",
        )
        try {
            val status = conn.responseCode
            require(status in 200..299) { "Update check returned HTTP $status" }
            val body = readBoundedText(conn)
            selectBestAsset(body, supportedAbis, currentVersionCode)
        } finally {
            conn.disconnect()
        }
    }

    private fun readBoundedText(conn: java.net.HttpURLConnection, maxBytes: Int = 512 * 1024): String {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        conn.inputStream.use { input ->
            var total = 0
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                total += n
                require(total <= maxBytes) { "Response exceeds maximum allowed size ($maxBytes bytes)." }
                buf.write(chunk, 0, n)
            }
        }
        return buf.toString(Charsets.UTF_8.name())
    }

    private fun fetchStaticLatestManifest(
        supportedAbis: List<String>,
        currentVersionCode: Long,
    ): ReleaseUpdateInfo? {
        val conn = openHttpsWithRedirects(LATEST_MANIFEST_URL, connectTimeoutMs = 5_000, readTimeoutMs = 5_000)
        return try {
            val status = conn.responseCode
            require(status in 200..299) { "Static manifest returned HTTP $status" }
            val body = readBoundedText(conn)
            selectBestAsset(body, supportedAbis, currentVersionCode)
        } finally {
            conn.disconnect()
        }
    }

    fun cleanupUpdateCache(context: Context) {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) return
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun fetchExpectedSha256Fallback(info: ReleaseUpdateInfo): String? {
        if (info.expectedSha256 != null) return info.expectedSha256
        val url = info.checksumUrl ?: return null
        if (!url.startsWith(TRUSTED_DOWNLOAD_PREFIX)) return null
        return runCatching {
            val conn = openHttpsWithRedirects(url, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            try {
                if (conn.responseCode in 200..299) {
                    val text = readBoundedText(conn)
                    parseSha256FromSums(text, info.assetName)
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun downloadAndVerify(
        context: Context,
        info: ReleaseUpdateInfo,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit,
    ): Result<File> = runCatching {
        check(context.packageName == REPO_PACKAGE_ID) {
            "Self-update is disabled for non-production package ${context.packageName}."
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }
        val safeAssetName = File(info.assetName).name.replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .ifBlank { "update.apk" }
        val targetFile = File(updatesDir, safeAssetName)
        val partFile = File(updatesDir, "$safeAssetName.part")
        val dirPrefix = updatesDir.canonicalPath + File.separator
        check(targetFile.canonicalPath.startsWith(dirPrefix) && partFile.canonicalPath.startsWith(dirPrefix)) {
            "Invalid update asset filename."
        }
        val expectedHash = fetchExpectedSha256Fallback(info)
            ?: error("Missing release SHA-256 verification metadata.")

        val conn = openHttpsWithRedirects(info.downloadUrl, connectTimeoutMs = 15_000, readTimeoutMs = 30_000)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val code = conn.responseCode
            require(code in 200..299) { "Download failed (HTTP $code)." }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes.takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            var lastReportedPct = -1
            conn.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        check(!isCancelled()) { "Update download cancelled." }
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        check(downloaded <= 250L * 1024L * 1024L) { "Update APK exceeds maximum allowed size." }
                        if (total > 0L) {
                            val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
                            val pct = (fraction * 100f).toInt()
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(fraction)
                            }
                        }
                    }
                }
            }

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            check(actualSha256.equals(expectedHash, ignoreCase = true)) {
                "Downloaded APK checksum mismatch."
            }

            verifyArchiveCompatibility(context, partFile, info.versionCode).getOrThrow()
            check(partFile.renameTo(targetFile)) { "Unable to finalize verified APK." }
        } catch (error: Throwable) {
            partFile.delete()
            targetFile.delete()
            throw error
        } finally {
            conn.disconnect()
        }
        onProgress(1f)
        targetFile
    }

    private fun openHttpsWithRedirects(
        startUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxRedirects: Int = 5,
        acceptHeader: String? = null,
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects + 1) {
            val parsed = URL(currentUrl)
            require(parsed.protocol.equals("https", ignoreCase = true)) {
                "Blocked non-HTTPS update redirect."
            }
            require(isTrustedUpdateHost(parsed.host)) {
                "Blocked untrusted update host: ${parsed.host}"
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", "UPSCALE-Studio-Android/${BuildConfig.VERSION_NAME}")
                if (acceptHeader != null) {
                    setRequestProperty("Accept", acceptHeader)
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                require(!location.isNullOrBlank()) { "Redirect missing Location header." }
                currentUrl = URL(parsed, location).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading update.")
    }

    internal fun isTrustedUpdateHost(host: String?): Boolean {
        val normalized = host?.lowercase()?.trim().orEmpty()
        return normalized == "github.com" ||
            normalized == "api.github.com" ||
            normalized.endsWith(".github.com") ||
            normalized.endsWith(".githubusercontent.com")
    }

    fun verifyArchiveCompatibility(
        context: Context,
        apkFile: File,
        expectedMinVersionCode: Long,
    ): Result<Unit> = runCatching {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archiveInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: error("Downloaded file is not a valid Android package.")

        check(archiveInfo.packageName == REPO_PACKAGE_ID) {
            "Package ID mismatch (${archiveInfo.packageName})."
        }
        check(context.packageName == REPO_PACKAGE_ID) {
            "Cannot install release update over a debug build (${context.packageName})."
        }
        check(archiveInfo.longVersionCode >= expectedMinVersionCode && archiveInfo.longVersionCode > BuildConfig.VERSION_CODE.toLong()) {
            "Update version (${archiveInfo.longVersionCode}) is not newer than installed (${BuildConfig.VERSION_CODE})."
        }

        val archiveCerts = extractCertSha256Set(archiveInfo)
        check(archiveCerts.isNotEmpty() && PERMANENT_CERT_SHA256 in archiveCerts) {
            "APK signing certificate does not match the permanent release identity."
        }

        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, flags)
        }
        val installedCerts = extractCertSha256Set(installedInfo)
        check(installedCerts.intersect(archiveCerts).isNotEmpty()) {
            "Installed app signature differs from update package; cannot update in-place without conflict."
        }
    }

    private fun extractCertSha256Set(packageInfo: PackageInfo): Set<String> {
        val signingInfo = packageInfo.signingInfo ?: return emptySet()
        val signers = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signers.map { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        )
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
