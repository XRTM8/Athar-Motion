package com.xrtm8.atharmotion.data

import com.xrtm8.atharmotion.model.AtmosphereMask
import com.xrtm8.atharmotion.model.AudioQuality
import com.xrtm8.atharmotion.model.CinemaMaskMode
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.KenBurnsMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PlatformPreset
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.ProceduralPattern
import com.xrtm8.atharmotion.model.QualityMode
import com.xrtm8.atharmotion.model.TargetFps
import com.xrtm8.atharmotion.model.TextLayerJsonCodec
import com.xrtm8.atharmotion.model.VideoCodecChoice
import com.xrtm8.atharmotion.model.VideoMetadata
import org.json.JSONArray
import org.json.JSONObject

object OptionsJsonCodec {

    fun encode(options: ExportOptions): String {
        return JSONObject().apply {
            put("platform", options.platform.name)
            put("postFormat", options.postFormat.name)
            put("quality", options.quality.name)
            put("framing", options.framing.name)
            put("resolution", options.resolution.name)
            put("codec", options.codec.name)
            put("targetFps", options.targetFps.name)
            put("preset", options.preset.name)
            options.activeCustomPresetId?.let { put("activeCustomPresetId", it) }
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
            put("shadowWarmth", options.shadowWarmth.toDouble().finiteOr())
            put("midtoneTint", options.midtoneTint.toDouble().finiteOr())
            put("highlightWarmth", options.highlightWarmth.toDouble().finiteOr())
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
            put("antiBanding", options.antiBanding)
            put("audioNormalize", options.audioNormalize)
            put("muteAudio", options.muteAudio)
            put("audioQuality", options.audioQuality.name)
            put("originalAudioVolume", options.originalAudioVolume.toDouble().finiteOr(1.0))
            put("addedAudioVolume", options.addedAudioVolume.toDouble().finiteOr(0.85))
            put("addedAudioStartMs", options.addedAudioStartMs)
            options.atharProjectTitle?.let { put("atharProjectTitle", it) }
            options.atharOverlayPath?.let { put("atharOverlayPath", it) }
            put("atharOverlayEnabled", options.atharOverlayEnabled)
            put("keepHdr", options.keepHdr)
            if (options.extraClips.isNotEmpty()) {
                val arr = JSONArray()
                options.extraClips.forEach { clip ->
                    arr.put(
                        JSONObject().apply {
                            put("uri", clip.uriString)
                            put("name", clip.name)
                            put("dur", clip.durationMs)
                            put("w", clip.width)
                            put("h", clip.height)
                            put("dw", clip.displayWidth)
                            put("dh", clip.displayHeight)
                            put("mime", clip.mimeType)
                            put("size", clip.sizeBytes)
                            put("fps", clip.frameRate.finiteOr(30.0))
                            put("audio", clip.hasAudio)
                            put("hdr", clip.isHdr)
                            put("img", clip.isImageSource)
                        },
                    )
                }
                put("extraClips", arr)
            }
        }.toString()
    }

    fun decode(raw: String?, fallback: ExportOptions): ExportOptions? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            fallback.copy(
                platform = enumOrDefault(o.optString("platform"), fallback.platform),
                postFormat = enumOrDefault(o.optString("postFormat"), fallback.postFormat),
                quality = enumOrDefault(o.optString("quality"), fallback.quality),
                framing = enumOrDefault(o.optString("framing"), fallback.framing),
                resolution = enumOrDefault(o.optString("resolution"), fallback.resolution),
                codec = enumOrDefault(o.optString("codec"), fallback.codec),
                targetFps = enumOrDefault(o.optString("targetFps"), fallback.targetFps),
                preset = enumOrDefault(o.optString("preset"), fallback.preset),
                activeCustomPresetId = o.optString("activeCustomPresetId", "").takeIf { it.isNotBlank() },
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
                shadowWarmth = o.optDouble("shadowWarmth", fallback.shadowWarmth.toDouble()).toFloat(),
                midtoneTint = o.optDouble("midtoneTint", fallback.midtoneTint.toDouble()).toFloat(),
                highlightWarmth = o.optDouble("highlightWarmth", fallback.highlightWarmth.toDouble()).toFloat(),
                gradientScrimStrength = o.optDouble("gradientScrim", fallback.gradientScrimStrength.toDouble()).toFloat(),
                cinemaMaskMode = enumOrDefault(o.optString("cinemaMask"), fallback.cinemaMaskMode),
                kenBurnsMode = enumOrDefault(o.optString("kenBurns"), fallback.kenBurnsMode),
                atmosphereMask = enumOrDefault(o.optString("atmosphereMask"), fallback.atmosphereMask),
                atmosphereMaskOpacity = o.optDouble("atmosphereMaskOpacity", 0.7).toFloat().coerceIn(0.1f, 1f),
                proceduralPattern = enumOrDefault(o.optString("proceduralPattern"), fallback.proceduralPattern),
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
                antiBanding = o.optBoolean("antiBanding", true),
                audioNormalize = o.optBoolean("audioNormalize", true),
                muteAudio = o.optBoolean("muteAudio", false),
                audioQuality = enumOrDefault(o.optString("audioQuality"), AudioQuality.AAC_192),
                originalAudioVolume = o.optDouble("originalAudioVolume", 1.0).toFloat().coerceIn(0f, 1.5f),
                addedAudioVolume = o.optDouble("addedAudioVolume", 0.85).toFloat().coerceIn(0f, 1.5f),
                addedAudioStartMs = o.optLong("addedAudioStartMs", 0L).coerceAtLeast(0L),
                atharProjectTitle = o.optString("atharProjectTitle", "").takeIf { it.isNotBlank() },
                atharOverlayPath = o.optString("atharOverlayPath", "").takeIf { it.isNotBlank() },
                atharOverlayEnabled = o.optBoolean("atharOverlayEnabled", true),
                keepHdr = o.optBoolean("keepHdr", false),
                extraClips = o.optJSONArray("extraClips")?.let { arr ->
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val uri = obj.optString("uri", "").takeIf { it.isNotBlank() } ?: continue
                            add(
                                VideoMetadata(
                                    uriString = uri,
                                    name = obj.optString("name", "Clip"),
                                    width = obj.optInt("w", 1080),
                                    height = obj.optInt("h", 1920),
                                    displayWidth = obj.optInt("dw", obj.optInt("w", 1080)),
                                    displayHeight = obj.optInt("dh", obj.optInt("h", 1920)),
                                    durationMs = obj.optLong("dur", 5_000L).coerceAtLeast(0L),
                                    frameRate = obj.optDouble("fps", 30.0),
                                    mimeType = obj.optString("mime", "video/mp4"),
                                    hasAudio = obj.optBoolean("audio", false),
                                    isHdr = obj.optBoolean("hdr", false),
                                    sizeBytes = obj.optLong("size", 0L),
                                    isImageSource = obj.optBoolean("img", false),
                                ),
                            )
                        }
                    }
                } ?: emptyList(),
            )
        }.getOrNull()
    }

    private fun Double.finiteOr(default: Double = 0.0): Double = if (isFinite()) this else default

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
