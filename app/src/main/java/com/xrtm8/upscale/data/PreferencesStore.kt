package com.xrtm8.upscale.data

import android.content.Context
import androidx.core.content.edit
import com.xrtm8.upscale.model.AppLanguage
import com.xrtm8.upscale.model.AudioQuality
import com.xrtm8.upscale.model.BatchItemStatus
import com.xrtm8.upscale.model.BatchQueueItem
import com.xrtm8.upscale.model.CustomPreset
import com.xrtm8.upscale.model.EnhancementPreset
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.FramingMode
import com.xrtm8.upscale.model.OutputResolution
import com.xrtm8.upscale.model.PlatformPreset
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.model.QualityMode
import com.xrtm8.upscale.model.TargetFps
import com.xrtm8.upscale.model.VideoCodecChoice
import com.xrtm8.upscale.model.VideoMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedProjectSession(
    val uriString: String,
    val trimStartMs: Long,
    val trimEndMs: Long?,
    val cropOffsetX: Float,
    val cropOffsetY: Float,
    val rotationDegrees: Int,
)

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("upscale_studio_prefs", Context.MODE_PRIVATE)

    fun loadLanguage(): AppLanguage {
        val code = prefs.getString("language", AppLanguage.AR.code)
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.AR
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit { putString("language", language.code) }
    }

    fun loadAmoledWhite(): Boolean = prefs.getBoolean("amoledWhite", false)

    fun saveAmoledWhite(isWhite: Boolean) {
        prefs.edit { putBoolean("amoledWhite", isWhite) }
    }

    fun lastUpdateCheckMs(): Long = prefs.getLong("lastUpdateCheckMs", 0L)

    fun saveLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit { putLong("lastUpdateCheckMs", timestampMs) }
    }

    fun dismissedUpdateVersionCode(): Long = prefs.getLong("dismissedUpdateVersionCode", 0L)

    fun saveDismissedUpdateVersionCode(versionCode: Long) {
        prefs.edit { putLong("dismissedUpdateVersionCode", versionCode) }
    }

    fun loadOptions(): ExportOptions {
        val loadedPreset = enumValueOrDefault(prefs.getString("preset", null), EnhancementPreset.NATURAL)
        val base = ExportOptions(
            platform = enumValueOrDefault(prefs.getString("platform", null), PlatformPreset.INSTAGRAM),
            postFormat = enumValueOrDefault(prefs.getString("postFormat", null), PostFormat.REEL),
            quality = enumValueOrDefault(prefs.getString("quality", null), QualityMode.MAXIMUM),
            framing = enumValueOrDefault(prefs.getString("framing", null), FramingMode.CONTAIN),
            resolution = enumValueOrDefault(prefs.getString("resolution", null), OutputResolution.FHD_1080P),
            codec = enumValueOrDefault(prefs.getString("codec", null), VideoCodecChoice.H264),
            targetFps = enumValueOrDefault(prefs.getString("targetFps", null), TargetFps.SOURCE),
            preset = loadedPreset,
            activeCustomPresetId = prefs.getString("activeCustomPresetId", null),
            deblockStrength = prefs.getFloat("deblockStrength", 0.12f).coerceIn(0f, 1f),
            denoiseStrength = prefs.getFloat("denoiseStrength", 0.18f).coerceIn(0f, 1f),
            detailStrength = prefs.getFloat("detailStrength", 0.68f).coerceIn(0f, 1f),
            clarityStrength = prefs.getFloat("clarityStrength", 0.34f).coerceIn(0f, 1f),
            vibranceStrength = prefs.getFloat("vibranceStrength", 0.16f).coerceIn(0f, 1f),
            exposureStrength = prefs.getFloat("exposureStrength", 0f).coerceIn(-1f, 1f),
            warmthStrength = prefs.getFloat("warmthStrength", 0f).coerceIn(-1f, 1f),
            contrastStrength = prefs.getFloat("contrastStrength", 0.10f).coerceIn(-1f, 1f),
            shadowsStrength = prefs.getFloat("shadowsStrength", 0f).coerceIn(-1f, 1f),
            filmGrainStrength = prefs.getFloat("filmGrainStrength", 0f).coerceIn(0f, 1f),
            opticalGlowStrength = prefs.getFloat("opticalGlowStrength", 0f).coerceIn(0f, 1f),
            antiBanding = prefs.getBoolean("antiBanding", true),
            audioNormalize = prefs.getBoolean("audioNormalize", true),
            muteAudio = prefs.getBoolean("muteAudio", false),
            audioQuality = enumValueOrDefault(prefs.getString("audioQuality", null), AudioQuality.AAC_192),
            keepHdr = prefs.getBoolean("keepHdr", false),
            addedAudioUriString = prefs.getString("addedAudioUriString", null)?.takeIf { it.isNotBlank() },
            addedAudioName = prefs.getString("addedAudioName", null)?.takeIf { it.isNotBlank() },
            replaceOriginalAudio = prefs.getBoolean("replaceOriginalAudio", false),
            originalAudioVolume = prefs.getFloat("originalAudioVolume", 1f).coerceIn(0f, 1.5f),
            addedAudioVolume = prefs.getFloat("addedAudioVolume", 1f).coerceIn(0f, 1.5f),
            atharProjectTitle = prefs.getString("atharProjectTitle", null)?.takeIf { it.isNotBlank() },
            atharOverlayPath = prefs.getString("atharOverlayPath", null)
                ?.takeIf { it.isNotBlank() && File(it).exists() },
            atharOverlayEnabled = prefs.getBoolean("atharOverlayEnabled", true),
        )
        return if (loadedPreset != EnhancementPreset.CUSTOM) base.withPreset(loadedPreset) else base
    }

    fun saveOptions(options: ExportOptions) {
        prefs.edit {
            putString("platform", options.platform.name)
            putString("postFormat", options.postFormat.name)
            putString("quality", options.quality.name)
            putString("framing", options.framing.name)
            putString("resolution", options.resolution.name)
            putString("codec", options.codec.name)
            putString("targetFps", options.targetFps.name)
            putString("preset", options.preset.name)
            putString("activeCustomPresetId", options.activeCustomPresetId)
            putFloat("deblockStrength", options.deblockStrength)
            putFloat("denoiseStrength", options.denoiseStrength)
            putFloat("detailStrength", options.detailStrength)
            putFloat("clarityStrength", options.clarityStrength)
            putFloat("vibranceStrength", options.vibranceStrength)
            putFloat("exposureStrength", options.exposureStrength)
            putFloat("warmthStrength", options.warmthStrength)
            putFloat("contrastStrength", options.contrastStrength)
            putFloat("shadowsStrength", options.shadowsStrength)
            putFloat("filmGrainStrength", options.filmGrainStrength)
            putFloat("opticalGlowStrength", options.opticalGlowStrength)
            putBoolean("antiBanding", options.antiBanding)
            putBoolean("audioNormalize", options.audioNormalize)
            putBoolean("muteAudio", options.muteAudio)
            putString("audioQuality", options.audioQuality.name)
            putBoolean("keepHdr", options.keepHdr)
            putString("addedAudioUriString", options.addedAudioUriString)
            putString("addedAudioName", options.addedAudioName)
            putBoolean("replaceOriginalAudio", options.replaceOriginalAudio)
            putFloat("originalAudioVolume", options.originalAudioVolume)
            putFloat("addedAudioVolume", options.addedAudioVolume)
            putString("atharProjectTitle", options.atharProjectTitle)
            putString("atharOverlayPath", options.atharOverlayPath)
            putBoolean("atharOverlayEnabled", options.atharOverlayEnabled)
        }
    }

    fun saveProjectSession(session: SavedProjectSession?) {
        prefs.edit {
            if (session == null) {
                remove("sessionUri")
                remove("sessionTrimStart")
                remove("sessionTrimEnd")
                remove("sessionCropX")
                remove("sessionCropY")
                remove("sessionRotation")
            } else {
                putString("sessionUri", session.uriString)
                putLong("sessionTrimStart", session.trimStartMs)
                putLong("sessionTrimEnd", session.trimEndMs ?: -1L)
                putFloat("sessionCropX", session.cropOffsetX)
                putFloat("sessionCropY", session.cropOffsetY)
                putInt("sessionRotation", session.rotationDegrees)
            }
        }
    }

    fun loadProjectSession(): SavedProjectSession? {
        val uri = prefs.getString("sessionUri", null)?.takeIf { it.isNotBlank() } ?: return null
        val endRaw = prefs.getLong("sessionTrimEnd", -1L)
        return SavedProjectSession(
            uriString = uri,
            trimStartMs = prefs.getLong("sessionTrimStart", 0L).coerceAtLeast(0L),
            trimEndMs = if (endRaw > 0L) endRaw else null,
            cropOffsetX = prefs.getFloat("sessionCropX", 0f).coerceIn(-1f, 1f),
            cropOffsetY = prefs.getFloat("sessionCropY", 0f).coerceIn(-1f, 1f),
            rotationDegrees = prefs.getInt("sessionRotation", 0),
        )
    }

    fun loadCustomPresets(): List<CustomPreset> {
        val raw = prefs.getString("customPresetsJson", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                CustomPreset(
                    id = id,
                    name = name,
                    deblockStrength = obj.optDouble("deblock", 0.25).toFloat().coerceIn(0f, 1f),
                    denoiseStrength = obj.optDouble("denoise", 0.40).toFloat().coerceIn(0f, 1f),
                    detailStrength = obj.optDouble("detail", 0.70).toFloat().coerceIn(0f, 1f),
                    clarityStrength = obj.optDouble("clarity", 0.28).toFloat().coerceIn(0f, 1f),
                    vibranceStrength = obj.optDouble("vibrance", 0.14).toFloat().coerceIn(0f, 1f),
                    exposureStrength = obj.optDouble("exposure", 0.0).toFloat().coerceIn(-1f, 1f),
                    warmthStrength = obj.optDouble("warmth", 0.0).toFloat().coerceIn(-1f, 1f),
                    contrastStrength = obj.optDouble("contrast", 0.04).toFloat().coerceIn(-1f, 1f),
                    shadowsStrength = obj.optDouble("shadows", 0.04).toFloat().coerceIn(-1f, 1f),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPresets(presets: List<CustomPreset>) {
        val arr = JSONArray()
        presets.forEach { preset ->
            arr.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("deblock", preset.deblockStrength.toDouble())
                    put("denoise", preset.denoiseStrength.toDouble())
                    put("detail", preset.detailStrength.toDouble())
                    put("clarity", preset.clarityStrength.toDouble())
                    put("vibrance", preset.vibranceStrength.toDouble())
                    put("exposure", preset.exposureStrength.toDouble())
                    put("warmth", preset.warmthStrength.toDouble())
                    put("contrast", preset.contrastStrength.toDouble())
                    put("shadows", preset.shadowsStrength.toDouble())
                },
            )
        }
        prefs.edit { putString("customPresetsJson", arr.toString()) }
    }

    fun loadBatchQueue(): List<BatchQueueItem> {
        val raw = prefs.getString("batchQueueJson", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val metaObj = obj.optJSONObject("metadata") ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val rawStatus = enumValueOrDefault(obj.optString("status", "").takeIf { it.isNotEmpty() }, BatchItemStatus.QUEUED)
                val status = if (rawStatus == BatchItemStatus.RUNNING) BatchItemStatus.QUEUED else rawStatus
                BatchQueueItem(
                    id = id,
                    metadata = VideoMetadata(
                        uriString = metaObj.getString("uriString"),
                        name = metaObj.getString("name"),
                        width = metaObj.getInt("width"),
                        height = metaObj.getInt("height"),
                        displayWidth = metaObj.getInt("displayWidth"),
                        displayHeight = metaObj.getInt("displayHeight"),
                        durationMs = metaObj.getLong("durationMs"),
                        frameRate = metaObj.optDouble("frameRate", 30.0),
                        mimeType = metaObj.optString("mimeType", "video/avc"),
                        hasAudio = metaObj.optBoolean("hasAudio", true),
                        isHdr = metaObj.optBoolean("isHdr", false),
                        sizeBytes = metaObj.optLong("sizeBytes", 0L),
                    ),
                    status = status,
                    outputUriString = obj.optString("outputUriString").takeIf { it.isNotBlank() },
                    outputSizeBytes = obj.optLong("outputSizeBytes", 0L),
                    errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveBatchQueue(items: List<BatchQueueItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val m = item.metadata
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("status", item.status.name)
                    put("outputUriString", item.outputUriString ?: "")
                    put("outputSizeBytes", item.outputSizeBytes)
                    put("errorMessage", item.errorMessage ?: "")
                    put(
                        "metadata",
                        JSONObject().apply {
                            put("uriString", m.uriString)
                            put("name", m.name)
                            put("width", m.width)
                            put("height", m.height)
                            put("displayWidth", m.displayWidth)
                            put("displayHeight", m.displayHeight)
                            put("durationMs", m.durationMs)
                            put("frameRate", m.frameRate)
                            put("mimeType", m.mimeType)
                            put("hasAudio", m.hasAudio)
                            put("isHdr", m.isHdr)
                            put("sizeBytes", m.sizeBytes)
                        },
                    )
                },
            )
        }
        prefs.edit { putString("batchQueueJson", arr.toString()) }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, fallback: T): T {
        if (name == null) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }
}
