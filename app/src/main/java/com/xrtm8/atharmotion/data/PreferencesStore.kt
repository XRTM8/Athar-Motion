package com.xrtm8.atharmotion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.AudioQuality
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.BatchQueueItem
import com.xrtm8.atharmotion.model.CinemaMaskMode
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PlatformPreset
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.QualityMode
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.model.TargetFps
import com.xrtm8.atharmotion.model.TextLayerJsonCodec
import com.xrtm8.atharmotion.model.VideoCodecChoice
import com.xrtm8.atharmotion.model.VideoMetadata
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    private val appContext = context.applicationContext
    private val store: DataStore<Preferences> = getOrCreateStore(appContext)

    suspend fun preload() {
        val loaded = runCatching { store.data.first() }.getOrElse { emptyPreferences() }
        synchronized(writeLock) {
            if (!hasPendingMutation) {
                cachedPrefs = loaded
            } else {
                val merged = loaded.toMutablePreferences()
                val current = cachedPrefs
                if (current != null) {
                    @Suppress("UNCHECKED_CAST")
                    current.asMap().forEach { (k, v) ->
                        merged[k as Preferences.Key<Any>] = v
                    }
                }
                cachedPrefs = merged.toPreferences()
            }
        }
    }

    private fun currentPrefs(): Preferences {
        return cachedPrefs ?: emptyPreferences()
    }

    private fun mutate(block: (MutablePreferences) -> Unit) {
        synchronized(writeLock) {
            hasPendingMutation = true
            val base = (cachedPrefs ?: emptyPreferences()).toMutablePreferences()
            block(base)
            cachedPrefs = base.toPreferences()
        }
        ioScope.launch(writeDispatcher) {
            runCatching { store.edit(block) }
        }
    }

    fun loadFavoriteFonts(): Set<String> {
        val raw = currentPrefs()[KEY_FAVORITE_FONTS] ?: return emptySet()
        return raw.split("|").filter { it.isNotBlank() }.toSet()
    }

    fun saveFavoriteFonts(keys: Set<String>) {
        mutate { it[KEY_FAVORITE_FONTS] = keys.joinToString("|") }
    }

    fun loadLanguage(): AppLanguage {
        val code = currentPrefs()[KEY_LANGUAGE] ?: AppLanguage.AR.code
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.AR
    }

    fun saveLanguage(language: AppLanguage) {
        mutate { it[KEY_LANGUAGE] = language.code }
    }

    fun loadAmoledWhite(): Boolean = currentPrefs()[KEY_AMOLED_WHITE] ?: false

    fun saveAmoledWhite(isWhite: Boolean) {
        mutate { it[KEY_AMOLED_WHITE] = isWhite }
    }

    fun lastUpdateCheckMs(): Long = currentPrefs()[KEY_LAST_UPDATE_CHECK] ?: 0L

    fun saveLastUpdateCheckMs(timestampMs: Long) {
        mutate { it[KEY_LAST_UPDATE_CHECK] = timestampMs }
    }

    fun dismissedUpdateVersionCode(): Long = currentPrefs()[KEY_DISMISSED_UPDATE_VER] ?: 0L

    fun saveDismissedUpdateVersionCode(versionCode: Long) {
        mutate { it[KEY_DISMISSED_UPDATE_VER] = versionCode }
    }

    fun loadOptions(): ExportOptions {
        val p = currentPrefs()
        val loadedPreset = enumValueOrDefault(p[KEY_PRESET], EnhancementPreset.NATURAL)
        val base = ExportOptions(
            platform = enumValueOrDefault(p[KEY_PLATFORM], PlatformPreset.INSTAGRAM),
            postFormat = enumValueOrDefault(p[KEY_POST_FORMAT], PostFormat.REEL),
            quality = enumValueOrDefault(p[KEY_QUALITY], QualityMode.MAXIMUM),
            framing = enumValueOrDefault(p[KEY_FRAMING], FramingMode.CONTAIN),
            resolution = enumValueOrDefault(p[KEY_RESOLUTION], OutputResolution.FHD_1080P),
            codec = enumValueOrDefault(p[KEY_CODEC], VideoCodecChoice.H264),
            targetFps = enumValueOrDefault(p[KEY_TARGET_FPS], TargetFps.SOURCE),
            preset = loadedPreset,
            activeCustomPresetId = p[KEY_ACTIVE_CUSTOM_PRESET_ID],
            deblockStrength = (p[KEY_DEBLOCK] ?: 0.12f).coerceIn(0f, 1f),
            denoiseStrength = (p[KEY_DENOISE] ?: 0.18f).coerceIn(0f, 1f),
            detailStrength = (p[KEY_DETAIL] ?: 0.68f).coerceIn(0f, 1f),
            clarityStrength = (p[KEY_CLARITY] ?: 0.34f).coerceIn(0f, 1f),
            vibranceStrength = (p[KEY_VIBRANCE] ?: 0.16f).coerceIn(0f, 1f),
            exposureStrength = (p[KEY_EXPOSURE] ?: 0f).coerceIn(-1f, 1f),
            warmthStrength = (p[KEY_WARMTH] ?: 0f).coerceIn(-1f, 1f),
            contrastStrength = (p[KEY_CONTRAST] ?: 0.10f).coerceIn(-1f, 1f),
            shadowsStrength = (p[KEY_SHADOWS] ?: 0f).coerceIn(-1f, 1f),
            filmGrainStrength = (p[KEY_FILM_GRAIN] ?: 0f).coerceIn(0f, 1f),
            opticalGlowStrength = (p[KEY_OPTICAL_GLOW] ?: 0f).coerceIn(0f, 1f),
            vignetteStrength = (p[KEY_VIGNETTE] ?: 0f).coerceIn(0f, 1f),
            glitchStrength = (p[KEY_GLITCH] ?: 0f).coerceIn(0f, 1f),
            flutedGlassStrength = (p[KEY_FLUTED_GLASS] ?: 0f).coerceIn(0f, 1f),
            splitToneWarmth = (p[KEY_SPLIT_TONE] ?: 0f).coerceIn(-1f, 1f),
            gradientScrimStrength = (p[KEY_GRADIENT_SCRIM] ?: 0f).coerceIn(0f, 1f),
            cinemaMaskMode = enumValueOrDefault(p[KEY_CINEMA_MASK], CinemaMaskMode.NONE),
            textLayers = TextLayerJsonCodec.decode(p[KEY_TEXT_LAYERS_JSON]),
            antiBanding = p[KEY_ANTI_BANDING] ?: true,
            audioNormalize = p[KEY_AUDIO_NORMALIZE] ?: true,
            muteAudio = p[KEY_MUTE_AUDIO] ?: false,
            audioQuality = enumValueOrDefault(p[KEY_AUDIO_QUALITY], AudioQuality.AAC_192),
            keepHdr = p[KEY_KEEP_HDR] ?: false,
            addedAudioUriString = p[KEY_ADDED_AUDIO_URI]?.takeIf { it.isNotBlank() },
            addedAudioName = p[KEY_ADDED_AUDIO_NAME]?.takeIf { it.isNotBlank() },
            replaceOriginalAudio = p[KEY_REPLACE_ORIGINAL_AUDIO] ?: false,
            originalAudioVolume = (p[KEY_ORIGINAL_AUDIO_VOL] ?: 1f).coerceIn(0f, 1.5f),
            addedAudioVolume = (p[KEY_ADDED_AUDIO_VOL] ?: 0.85f).coerceIn(0f, 1.5f),
            addedAudioStartMs = (p[KEY_ADDED_AUDIO_START_MS] ?: 0L).coerceAtLeast(0L),
            atharProjectTitle = p[KEY_ATHAR_TITLE]?.takeIf { it.isNotBlank() },
            atharOverlayPath = p[KEY_ATHAR_OVERLAY_PATH]?.takeIf { it.isNotBlank() && File(it).exists() },
            atharOverlayEnabled = p[KEY_ATHAR_OVERLAY_ENABLED] ?: true,
            flipHorizontal = p[KEY_FLIP_HORIZONTAL] ?: false,
            playbackSpeed = (p[KEY_PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
        )
        return if (loadedPreset != EnhancementPreset.CUSTOM) base.withPreset(loadedPreset) else base
    }

    fun saveOptions(options: ExportOptions) {
        mutate { p ->
            p[KEY_PLATFORM] = options.platform.name
            p[KEY_POST_FORMAT] = options.postFormat.name
            p[KEY_QUALITY] = options.quality.name
            p[KEY_FRAMING] = options.framing.name
            p[KEY_RESOLUTION] = options.resolution.name
            p[KEY_CODEC] = options.codec.name
            p[KEY_TARGET_FPS] = options.targetFps.name
            p[KEY_PRESET] = options.preset.name
            if (options.activeCustomPresetId != null) p[KEY_ACTIVE_CUSTOM_PRESET_ID] = options.activeCustomPresetId else p.remove(KEY_ACTIVE_CUSTOM_PRESET_ID)
            p[KEY_DEBLOCK] = options.deblockStrength
            p[KEY_DENOISE] = options.denoiseStrength
            p[KEY_DETAIL] = options.detailStrength
            p[KEY_CLARITY] = options.clarityStrength
            p[KEY_VIBRANCE] = options.vibranceStrength
            p[KEY_EXPOSURE] = options.exposureStrength
            p[KEY_WARMTH] = options.warmthStrength
            p[KEY_CONTRAST] = options.contrastStrength
            p[KEY_SHADOWS] = options.shadowsStrength
            p[KEY_FILM_GRAIN] = options.filmGrainStrength
            p[KEY_OPTICAL_GLOW] = options.opticalGlowStrength
            p[KEY_VIGNETTE] = options.vignetteStrength
            p[KEY_GLITCH] = options.glitchStrength
            p[KEY_FLUTED_GLASS] = options.flutedGlassStrength
            p[KEY_SPLIT_TONE] = options.splitToneWarmth
            p[KEY_GRADIENT_SCRIM] = options.gradientScrimStrength
            p[KEY_CINEMA_MASK] = options.cinemaMaskMode.name
            p[KEY_TEXT_LAYERS_JSON] = TextLayerJsonCodec.encode(options.textLayers)
            p[KEY_ANTI_BANDING] = options.antiBanding
            p[KEY_AUDIO_NORMALIZE] = options.audioNormalize
            p[KEY_MUTE_AUDIO] = options.muteAudio
            p[KEY_AUDIO_QUALITY] = options.audioQuality.name
            p[KEY_KEEP_HDR] = options.keepHdr
            if (options.addedAudioUriString != null) p[KEY_ADDED_AUDIO_URI] = options.addedAudioUriString else p.remove(KEY_ADDED_AUDIO_URI)
            if (options.addedAudioName != null) p[KEY_ADDED_AUDIO_NAME] = options.addedAudioName else p.remove(KEY_ADDED_AUDIO_NAME)
            p[KEY_REPLACE_ORIGINAL_AUDIO] = options.replaceOriginalAudio
            p[KEY_ORIGINAL_AUDIO_VOL] = options.originalAudioVolume
            p[KEY_ADDED_AUDIO_VOL] = options.addedAudioVolume
            p[KEY_ADDED_AUDIO_START_MS] = options.addedAudioStartMs
            if (options.atharProjectTitle != null) p[KEY_ATHAR_TITLE] = options.atharProjectTitle else p.remove(KEY_ATHAR_TITLE)
            if (options.atharOverlayPath != null) p[KEY_ATHAR_OVERLAY_PATH] = options.atharOverlayPath else p.remove(KEY_ATHAR_OVERLAY_PATH)
            p[KEY_ATHAR_OVERLAY_ENABLED] = options.atharOverlayEnabled
            p[KEY_FLIP_HORIZONTAL] = options.flipHorizontal
            p[KEY_PLAYBACK_SPEED] = options.playbackSpeed
        }
    }

    fun saveProjectSession(session: SavedProjectSession?) {
        mutate { p ->
            if (session == null) {
                p.remove(KEY_SESSION_URI)
                p.remove(KEY_SESSION_TRIM_START)
                p.remove(KEY_SESSION_TRIM_END)
                p.remove(KEY_SESSION_CROP_X)
                p.remove(KEY_SESSION_CROP_Y)
                p.remove(KEY_SESSION_ROTATION)
            } else {
                p[KEY_SESSION_URI] = session.uriString
                p[KEY_SESSION_TRIM_START] = session.trimStartMs
                p[KEY_SESSION_TRIM_END] = session.trimEndMs ?: -1L
                p[KEY_SESSION_CROP_X] = session.cropOffsetX
                p[KEY_SESSION_CROP_Y] = session.cropOffsetY
                p[KEY_SESSION_ROTATION] = session.rotationDegrees
            }
        }
    }

    fun loadProjectSession(): SavedProjectSession? {
        val p = currentPrefs()
        val uri = p[KEY_SESSION_URI]?.takeIf { it.isNotBlank() } ?: return null
        val endRaw = p[KEY_SESSION_TRIM_END] ?: -1L
        return SavedProjectSession(
            uriString = uri,
            trimStartMs = (p[KEY_SESSION_TRIM_START] ?: 0L).coerceAtLeast(0L),
            trimEndMs = if (endRaw > 0L) endRaw else null,
            cropOffsetX = (p[KEY_SESSION_CROP_X] ?: 0f).coerceIn(-1f, 1f),
            cropOffsetY = (p[KEY_SESSION_CROP_Y] ?: 0f).coerceIn(-1f, 1f),
            rotationDegrees = p[KEY_SESSION_ROTATION] ?: 0,
        )
    }

    fun loadCustomPresets(): List<CustomPreset> {
        val raw = currentPrefs()[KEY_CUSTOM_PRESETS_JSON] ?: return emptyList()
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
                    filmGrainStrength = obj.optDouble("filmGrain", 0.0).toFloat().coerceIn(0f, 1f),
                    opticalGlowStrength = obj.optDouble("opticalGlow", 0.0).toFloat().coerceIn(0f, 1f),
                    vignetteStrength = obj.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 1f),
                    glitchStrength = obj.optDouble("glitch", 0.0).toFloat().coerceIn(0f, 1f),
                    flutedGlassStrength = obj.optDouble("flutedGlass", 0.0).toFloat().coerceIn(0f, 1f),
                    splitToneWarmth = obj.optDouble("splitTone", 0.0).toFloat().coerceIn(-1f, 1f),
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
                    put("deblock", preset.deblockStrength.toDouble().finiteOr())
                    put("denoise", preset.denoiseStrength.toDouble().finiteOr())
                    put("detail", preset.detailStrength.toDouble().finiteOr())
                    put("clarity", preset.clarityStrength.toDouble().finiteOr())
                    put("vibrance", preset.vibranceStrength.toDouble().finiteOr())
                    put("exposure", preset.exposureStrength.toDouble().finiteOr())
                    put("warmth", preset.warmthStrength.toDouble().finiteOr())
                    put("contrast", preset.contrastStrength.toDouble().finiteOr())
                    put("shadows", preset.shadowsStrength.toDouble().finiteOr())
                    put("filmGrain", preset.filmGrainStrength.toDouble().finiteOr())
                    put("opticalGlow", preset.opticalGlowStrength.toDouble().finiteOr())
                    put("vignette", preset.vignetteStrength.toDouble().finiteOr())
                    put("glitch", preset.glitchStrength.toDouble().finiteOr())
                    put("flutedGlass", preset.flutedGlassStrength.toDouble().finiteOr())
                    put("splitTone", preset.splitToneWarmth.toDouble().finiteOr())
                },
            )
        }
        mutate { it[KEY_CUSTOM_PRESETS_JSON] = arr.toString() }
    }

    fun loadBatchQueue(): List<BatchQueueItem> {
        val raw = currentPrefs()[KEY_BATCH_QUEUE_JSON] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                runCatching {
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
                        postFormatOverride = obj.optString("postFormatOverride", "").takeIf { it.isNotBlank() }?.let { rawFmt ->
                            PostFormat.entries.firstOrNull { it.name == rawFmt }
                        },
                        trimStartMsOverride = if (!obj.isNull("trimStartMsOverride")) obj.optLong("trimStartMsOverride") else null,
                        trimEndMsOverride = if (!obj.isNull("trimEndMsOverride")) obj.optLong("trimEndMsOverride") else null,
                        cropOffsetXOverride = if (!obj.isNull("cropOffsetXOverride")) obj.optDouble("cropOffsetXOverride").toFloat() else null,
                        cropOffsetYOverride = if (!obj.isNull("cropOffsetYOverride")) obj.optDouble("cropOffsetYOverride").toFloat() else null,
                        rotationDegreesOverride = if (!obj.isNull("rotationDegreesOverride")) obj.optInt("rotationDegreesOverride") else null,
                        presetOverride = obj.optString("presetOverride", "").takeIf { it.isNotBlank() }?.let { rawPreset ->
                            EnhancementPreset.entries.firstOrNull { it.name == rawPreset }
                        },
                        outputUriString = obj.optString("outputUriString").takeIf { it.isNotBlank() },
                        outputSizeBytes = obj.optLong("outputSizeBytes", 0L),
                        errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() },
                    )
                }.getOrNull()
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
                    put("postFormatOverride", item.postFormatOverride?.name ?: "")
                    item.trimStartMsOverride?.let { put("trimStartMsOverride", it) }
                    item.trimEndMsOverride?.let { put("trimEndMsOverride", it) }
                    item.cropOffsetXOverride?.let { put("cropOffsetXOverride", it.toDouble().finiteOr()) }
                    item.cropOffsetYOverride?.let { put("cropOffsetYOverride", it.toDouble().finiteOr()) }
                    item.rotationDegreesOverride?.let { put("rotationDegreesOverride", it) }
                    item.presetOverride?.let { put("presetOverride", it.name) }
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
        mutate { it[KEY_BATCH_QUEUE_JSON] = arr.toString() }
    }

    fun loadSavedProjects(): List<SavedProjectEntry> {
        val raw = currentPrefs()[KEY_SAVED_PROJECTS_JSON] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val uri = obj.optString("uriString").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                SavedProjectEntry(
                    id = id,
                    title = obj.optString("title", "Video"),
                    uriString = uri,
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                    postFormat = enumValueOrDefault(obj.optString("postFormat"), PostFormat.REEL),
                    preset = enumValueOrDefault(obj.optString("preset"), EnhancementPreset.NATURAL),
                    textLayerCount = obj.optInt("textLayerCount", 0),
                    isImageSource = obj.optBoolean("isImageSource", false),
                    optionsSnapshotJson = obj.optString("optionsSnapshotJson", "").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveSavedProjects(entries: List<SavedProjectEntry>) {
        val arr = JSONArray()
        entries.take(24).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("title", entry.title)
                    put("uriString", entry.uriString)
                    put("updatedAtMs", entry.updatedAtMs)
                    put("postFormat", entry.postFormat.name)
                    put("preset", entry.preset.name)
                    put("textLayerCount", entry.textLayerCount)
                    put("isImageSource", entry.isImageSource)
                    entry.optionsSnapshotJson?.let { put("optionsSnapshotJson", it) }
                },
            )
        }
        mutate { it[KEY_SAVED_PROJECTS_JSON] = arr.toString() }
    }

    fun encodeOptionsSnapshot(options: ExportOptions): String {
        return JSONObject().apply {
            put("platform", options.platform.name)
            put("postFormat", options.postFormat.name)
            put("quality", options.quality.name)
            put("framing", options.framing.name)
            put("resolution", options.resolution.name)
            put("codec", options.codec.name)
            put("targetFps", options.targetFps.name)
            put("preset", options.preset.name)
            put("deblock", options.deblockStrength.toDouble().finiteOr())
            put("denoise", options.denoiseStrength.toDouble().finiteOr())
            put("detail", options.detailStrength.toDouble().finiteOr())
            put("clarity", options.clarityStrength.toDouble().finiteOr())
            put("vibrance", options.vibranceStrength.toDouble().finiteOr())
            put("exposure", options.exposureStrength.toDouble().finiteOr())
            put("warmth", options.warmthStrength.toDouble().finiteOr())
            put("contrast", options.contrastStrength.toDouble().finiteOr())
            put("shadows", options.shadowsStrength.toDouble().finiteOr())
            put("filmGrain", options.filmGrainStrength.toDouble().finiteOr())
            put("opticalGlow", options.opticalGlowStrength.toDouble().finiteOr())
            put("vignette", options.vignetteStrength.toDouble().finiteOr())
            put("glitch", options.glitchStrength.toDouble().finiteOr())
            put("flutedGlass", options.flutedGlassStrength.toDouble().finiteOr())
            put("splitTone", options.splitToneWarmth.toDouble().finiteOr())
            put("gradientScrim", options.gradientScrimStrength.toDouble().finiteOr())
            put("cinemaMask", options.cinemaMaskMode.name)
            put("kenBurns", options.kenBurnsMode.name)
            put("atmosphereMask", options.atmosphereMask.name)
            put("atmosphereMaskOpacity", options.atmosphereMaskOpacity.toDouble().finiteOr(0.7))
            put("proceduralPattern", options.proceduralPattern.name)
            put("proceduralPatternAlpha", options.proceduralPatternAlpha.toDouble().finiteOr(0.25))
            put("textLayers", TextLayerJsonCodec.encode(options.textLayers))
            put("trimStartMs", options.trimStartMs)
            options.trimEndMs?.let { put("trimEndMs", it) }
            put("cropOffsetX", options.cropOffsetX.toDouble().finiteOr())
            put("cropOffsetY", options.cropOffsetY.toDouble().finiteOr())
            put("rotationDegrees", options.rotationDegrees)
            put("flipHorizontal", options.flipHorizontal)
            put("playbackSpeed", options.playbackSpeed.toDouble().finiteOr(1.0))
            options.addedAudioUriString?.let { put("addedAudioUri", it) }
            options.addedAudioName?.let { put("addedAudioName", it) }
            put("replaceOriginalAudio", options.replaceOriginalAudio)
        }.toString()
    }

    fun decodeOptionsSnapshot(raw: String?, fallback: ExportOptions): ExportOptions? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            fallback.copy(
                platform = enumValueOrDefault(o.optString("platform"), fallback.platform),
                postFormat = enumValueOrDefault(o.optString("postFormat"), fallback.postFormat),
                quality = enumValueOrDefault(o.optString("quality"), fallback.quality),
                framing = enumValueOrDefault(o.optString("framing"), fallback.framing),
                resolution = enumValueOrDefault(o.optString("resolution"), fallback.resolution),
                codec = enumValueOrDefault(o.optString("codec"), fallback.codec),
                targetFps = enumValueOrDefault(o.optString("targetFps"), fallback.targetFps),
                preset = enumValueOrDefault(o.optString("preset"), fallback.preset),
                deblockStrength = o.optDouble("deblock", fallback.deblockStrength.toDouble()).toFloat(),
                denoiseStrength = o.optDouble("denoise", fallback.denoiseStrength.toDouble()).toFloat(),
                detailStrength = o.optDouble("detail", fallback.detailStrength.toDouble()).toFloat(),
                clarityStrength = o.optDouble("clarity", fallback.clarityStrength.toDouble()).toFloat(),
                vibranceStrength = o.optDouble("vibrance", fallback.vibranceStrength.toDouble()).toFloat(),
                exposureStrength = o.optDouble("exposure", fallback.exposureStrength.toDouble()).toFloat(),
                warmthStrength = o.optDouble("warmth", fallback.warmthStrength.toDouble()).toFloat(),
                contrastStrength = o.optDouble("contrast", fallback.contrastStrength.toDouble()).toFloat(),
                shadowsStrength = o.optDouble("shadows", fallback.shadowsStrength.toDouble()).toFloat(),
                filmGrainStrength = o.optDouble("filmGrain", fallback.filmGrainStrength.toDouble()).toFloat(),
                opticalGlowStrength = o.optDouble("opticalGlow", fallback.opticalGlowStrength.toDouble()).toFloat(),
                vignetteStrength = o.optDouble("vignette", fallback.vignetteStrength.toDouble()).toFloat(),
                glitchStrength = o.optDouble("glitch", fallback.glitchStrength.toDouble()).toFloat(),
                flutedGlassStrength = o.optDouble("flutedGlass", fallback.flutedGlassStrength.toDouble()).toFloat(),
                splitToneWarmth = o.optDouble("splitTone", fallback.splitToneWarmth.toDouble()).toFloat(),
                gradientScrimStrength = o.optDouble("gradientScrim", fallback.gradientScrimStrength.toDouble()).toFloat(),
                cinemaMaskMode = enumValueOrDefault(o.optString("cinemaMask"), fallback.cinemaMaskMode),
                kenBurnsMode = enumValueOrDefault(o.optString("kenBurns"), fallback.kenBurnsMode),
                atmosphereMask = enumValueOrDefault(o.optString("atmosphereMask"), fallback.atmosphereMask),
                atmosphereMaskOpacity = o.optDouble("atmosphereMaskOpacity", 0.7).toFloat().coerceIn(0.1f, 1f),
                proceduralPattern = enumValueOrDefault(o.optString("proceduralPattern"), fallback.proceduralPattern),
                proceduralPatternAlpha = o.optDouble("proceduralPatternAlpha", 0.25).toFloat().coerceIn(0.05f, 1f),
                textLayers = TextLayerJsonCodec.decode(o.optString("textLayers", "")),
                trimStartMs = o.optLong("trimStartMs", 0L).coerceAtLeast(0L),
                trimEndMs = if (!o.isNull("trimEndMs")) o.optLong("trimEndMs") else null,
                cropOffsetX = o.optDouble("cropOffsetX", 0.0).toFloat(),
                cropOffsetY = o.optDouble("cropOffsetY", 0.0).toFloat(),
                rotationDegrees = o.optInt("rotationDegrees", 0),
                flipHorizontal = o.optBoolean("flipHorizontal", false),
                playbackSpeed = o.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.5f, 2f),
                addedAudioUriString = o.optString("addedAudioUri", "").takeIf { it.isNotBlank() },
                addedAudioName = o.optString("addedAudioName", "").takeIf { it.isNotBlank() },
                replaceOriginalAudio = o.optBoolean("replaceOriginalAudio", false),
            )
        }.getOrNull()
    }

    private fun Double.finiteOr(fallback: Double = 0.0): Double = if (isFinite()) this else fallback

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == name } ?: fallback
    }

    companion object {
        private val ioExceptionHandler = CoroutineExceptionHandler { _, _ -> }
        private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + ioExceptionHandler)
        @OptIn(ExperimentalCoroutinesApi::class)
        private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)
        private val writeLock = Any()
        @Volatile
        private var hasPendingMutation = false

        @Volatile
        private var dataStoreInstance: DataStore<Preferences>? = null

        @Volatile
        private var cachedPrefs: Preferences? = null

        private fun getOrCreateStore(appContext: Context): DataStore<Preferences> {
            dataStoreInstance?.let { return it }
            return synchronized(this) {
                dataStoreInstance ?: PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    migrations = listOf(SharedPreferencesMigration(appContext, "upscale_studio_prefs")),
                    scope = ioScope,
                    produceFile = { appContext.preferencesDataStoreFile("upscale_studio_settings") },
                ).also {
                    dataStoreInstance = it
                    if (cachedPrefs == null) {
                        cachedPrefs = emptyPreferences()
                    }
                }
            }
        }

        private val KEY_FAVORITE_FONTS = stringPreferencesKey("favorite_fonts")
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_AMOLED_WHITE = booleanPreferencesKey("amoledWhite")
        private val KEY_LAST_UPDATE_CHECK = longPreferencesKey("lastUpdateCheckMs")
        private val KEY_DISMISSED_UPDATE_VER = longPreferencesKey("dismissedUpdateVersionCode")
        private val KEY_PLATFORM = stringPreferencesKey("platform")
        private val KEY_POST_FORMAT = stringPreferencesKey("postFormat")
        private val KEY_QUALITY = stringPreferencesKey("quality")
        private val KEY_FRAMING = stringPreferencesKey("framing")
        private val KEY_RESOLUTION = stringPreferencesKey("resolution")
        private val KEY_CODEC = stringPreferencesKey("codec")
        private val KEY_TARGET_FPS = stringPreferencesKey("targetFps")
        private val KEY_PRESET = stringPreferencesKey("preset")
        private val KEY_ACTIVE_CUSTOM_PRESET_ID = stringPreferencesKey("activeCustomPresetId")
        private val KEY_DEBLOCK = floatPreferencesKey("deblockStrength")
        private val KEY_DENOISE = floatPreferencesKey("denoiseStrength")
        private val KEY_DETAIL = floatPreferencesKey("detailStrength")
        private val KEY_CLARITY = floatPreferencesKey("clarityStrength")
        private val KEY_VIBRANCE = floatPreferencesKey("vibranceStrength")
        private val KEY_EXPOSURE = floatPreferencesKey("exposureStrength")
        private val KEY_WARMTH = floatPreferencesKey("warmthStrength")
        private val KEY_CONTRAST = floatPreferencesKey("contrastStrength")
        private val KEY_SHADOWS = floatPreferencesKey("shadowsStrength")
        private val KEY_FILM_GRAIN = floatPreferencesKey("filmGrainStrength")
        private val KEY_OPTICAL_GLOW = floatPreferencesKey("opticalGlowStrength")
        private val KEY_VIGNETTE = floatPreferencesKey("vignetteStrength")
        private val KEY_GLITCH = floatPreferencesKey("glitchStrength")
        private val KEY_FLUTED_GLASS = floatPreferencesKey("flutedGlassStrength")
        private val KEY_SPLIT_TONE = floatPreferencesKey("splitToneWarmth")
        private val KEY_GRADIENT_SCRIM = floatPreferencesKey("gradientScrimStrength")
        private val KEY_CINEMA_MASK = stringPreferencesKey("cinemaMaskMode")
        private val KEY_TEXT_LAYERS_JSON = stringPreferencesKey("textLayersJson")
        private val KEY_SAVED_PROJECTS_JSON = stringPreferencesKey("savedProjectsJson")
        private val KEY_ANTI_BANDING = booleanPreferencesKey("antiBanding")
        private val KEY_AUDIO_NORMALIZE = booleanPreferencesKey("audioNormalize")
        private val KEY_MUTE_AUDIO = booleanPreferencesKey("muteAudio")
        private val KEY_AUDIO_QUALITY = stringPreferencesKey("audioQuality")
        private val KEY_KEEP_HDR = booleanPreferencesKey("keepHdr")
        private val KEY_ADDED_AUDIO_URI = stringPreferencesKey("addedAudioUriString")
        private val KEY_ADDED_AUDIO_NAME = stringPreferencesKey("addedAudioName")
        private val KEY_REPLACE_ORIGINAL_AUDIO = booleanPreferencesKey("replaceOriginalAudio")
        private val KEY_ORIGINAL_AUDIO_VOL = floatPreferencesKey("originalAudioVolume")
        private val KEY_ADDED_AUDIO_VOL = floatPreferencesKey("addedAudioVolume")
        private val KEY_ADDED_AUDIO_START_MS = longPreferencesKey("addedAudioStartMs")
        private val KEY_ATHAR_TITLE = stringPreferencesKey("atharProjectTitle")
        private val KEY_ATHAR_OVERLAY_PATH = stringPreferencesKey("atharOverlayPath")
        private val KEY_ATHAR_OVERLAY_ENABLED = booleanPreferencesKey("atharOverlayEnabled")
        private val KEY_FLIP_HORIZONTAL = booleanPreferencesKey("flipHorizontal")
        private val KEY_PLAYBACK_SPEED = floatPreferencesKey("playbackSpeed")
        private val KEY_SESSION_URI = stringPreferencesKey("sessionUri")
        private val KEY_SESSION_TRIM_START = longPreferencesKey("sessionTrimStart")
        private val KEY_SESSION_TRIM_END = longPreferencesKey("sessionTrimEnd")
        private val KEY_SESSION_CROP_X = floatPreferencesKey("sessionCropX")
        private val KEY_SESSION_CROP_Y = floatPreferencesKey("sessionCropY")
        private val KEY_SESSION_ROTATION = intPreferencesKey("sessionRotation")
        private val KEY_CUSTOM_PRESETS_JSON = stringPreferencesKey("customPresetsJson")
        private val KEY_BATCH_QUEUE_JSON = stringPreferencesKey("batchQueueJson")
    }
}
