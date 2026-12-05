package com.xrtm8.atharmotion.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CinemaMaskMode(val labelEn: String, val labelAr: String) {
    NONE("None", "بدون"),
    LETTERBOX_239("Cinema 2.39:1", "سينما 2.39:1"),
    ROUNDED_FRAME("Soft Frame", "إطار ناعم"),
    VIGNETTE_OVAL("Oval Mask", "قناع بيضاوي"),
}

enum class KashidaMode(val labelEn: String, val labelAr: String) {
    SMART("Smart", "ذكي"),
    PRE_FINAL("Pre-Final", "قبل الأخير"),
    TEETH("Teeth", "أسنان"),
    ALL("All", "الكل"),
}

data class TextWordSpan(
    val wordIndex: Int,
    val colorArgb: Int,
    val scaleFactor: Float = 1f,
)

enum class TextAnimationMode(val labelEn: String, val labelAr: String) {
    NONE("Static", "ثابت"),
    FADE("Fade", "تلاشي"),
    SLIDE_UP("Slide Up", "انزلاق"),
    POP("Scale Pop", "تكبير مرن"),
}

data class VideoTextLayer(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val fontKey: String = "tajawal_bold",
    val fontSizeSp: Float = 28f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val strokeColorArgb: Int = 0xCC000000.toInt(),
    val strokeWidthPx: Float = 3f,
    val hasShadow: Boolean = true,
    val kashidaLevel: Int = 0,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val animationMode: TextAnimationMode = TextAnimationMode.NONE,
    val balanceLines: Boolean = false,
    val backdropAlpha: Float = 0f,
    val backdropColorArgb: Int = 0xFF141418.toInt(),
    val kashidaMode: KashidaMode = KashidaMode.SMART,
    val lineHeightMult: Float = 1.15f,
    val curveAmount: Float = 0f,
    val spans: List<TextWordSpan> = emptyList(),
) {
    fun isVisibleAt(positionMs: Long): Boolean {
        if (positionMs < startMs) return false
        val end = endMs ?: return true
        return positionMs <= end
    }
}

data class SavedProjectEntry(
    val id: String,
    val title: String,
    val uriString: String,
    val updatedAtMs: Long,
    val postFormat: PostFormat,
    val preset: EnhancementPreset,
    val textLayerCount: Int,
    val isImageSource: Boolean = false,
    val optionsSnapshotJson: String? = null,
)

object TextLayerJsonCodec {
    fun encode(layers: List<VideoTextLayer>): String {
        val arr = JSONArray()
        layers.forEach { layer ->
            arr.put(
                JSONObject().apply {
                    put("id", layer.id)
                    put("text", layer.text)
                    put("fontKey", layer.fontKey)
                    put("fontSizeSp", layer.fontSizeSp.takeIf { it.isFinite() }?.toDouble() ?: 26.0)
                    put("colorArgb", layer.colorArgb)
                    put("strokeColorArgb", layer.strokeColorArgb)
                    put("strokeWidthPx", layer.strokeWidthPx.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
                    put("hasShadow", layer.hasShadow)
                    put("kashidaLevel", layer.kashidaLevel)
                    put("normX", layer.normX.takeIf { it.isFinite() }?.toDouble() ?: 0.5)
                    put("normY", layer.normY.takeIf { it.isFinite() }?.toDouble() ?: 0.5)
                    put("rotationDeg", layer.rotationDeg.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
                    put("scale", layer.scale.takeIf { it.isFinite() }?.toDouble() ?: 1.0)
                    put("startMs", layer.startMs)
                    layer.endMs?.let { put("endMs", it) }
                    put("animationMode", layer.animationMode.name)
                    put("balanceLines", layer.balanceLines)
                    put("backdropAlpha", layer.backdropAlpha.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
                    put("backdropColorArgb", layer.backdropColorArgb)
                    put("kashidaMode", layer.kashidaMode.name)
                    put("lineHeightMult", layer.lineHeightMult.takeIf { it.isFinite() }?.toDouble() ?: 1.15)
                    put("curveAmount", layer.curveAmount.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
                    if (layer.spans.isNotEmpty()) {
                        val sArr = JSONArray()
                        layer.spans.forEach { sp ->
                            sArr.put(
                                JSONObject().apply {
                                    put("wordIndex", sp.wordIndex)
                                    put("colorArgb", sp.colorArgb)
                                    put("scaleFactor", sp.scaleFactor.takeIf { it.isFinite() }?.toDouble() ?: 1.0)
                                },
                            )
                        }
                        put("spans", sArr)
                    }
                },
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<VideoTextLayer> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val text = obj.optString("text", "")
                if (text.isBlank()) return@mapNotNull null
                val rawRot = obj.optDouble("rotationDeg", 0.0).toFloat()
                val safeRot = if (rawRot.isFinite()) rawRot else 0f
                val safeStart = obj.optLong("startMs", 0L).coerceAtLeast(0L)
                val safeEnd = if (!obj.isNull("endMs")) obj.optLong("endMs").coerceAtLeast(safeStart) else null
                VideoTextLayer(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    text = text,
                    fontKey = obj.optString("fontKey", "tajawal_bold"),
                    fontSizeSp = obj.optDouble("fontSizeSp", 28.0).toFloat().coerceIn(12f, 96f),
                    colorArgb = obj.optInt("colorArgb", 0xFFFFFFFF.toInt()),
                    strokeColorArgb = obj.optInt("strokeColorArgb", 0xCC000000.toInt()),
                    strokeWidthPx = obj.optDouble("strokeWidthPx", 3.0).toFloat().coerceIn(0f, 16f),
                    hasShadow = obj.optBoolean("hasShadow", true),
                    kashidaLevel = obj.optInt("kashidaLevel", 0).coerceIn(0, 3),
                    normX = obj.optDouble("normX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                    normY = obj.optDouble("normY", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                    rotationDeg = safeRot,
                    scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.4f, 3.5f),
                    startMs = safeStart,
                    endMs = safeEnd,
                    animationMode = obj.optString("animationMode", "").let { rawAnim ->
                        TextAnimationMode.entries.firstOrNull { it.name == rawAnim } ?: TextAnimationMode.NONE
                    },
                    balanceLines = obj.optBoolean("balanceLines", false),
                    backdropAlpha = obj.optDouble("backdropAlpha", 0.0).toFloat().coerceIn(0f, 1f),
                    backdropColorArgb = obj.optInt("backdropColorArgb", 0xFF141418.toInt()),
                    kashidaMode = obj.optString("kashidaMode", "").let { rawKm ->
                        KashidaMode.entries.firstOrNull { it.name == rawKm } ?: KashidaMode.SMART
                    },
                    lineHeightMult = obj.optDouble("lineHeightMult", 1.15).toFloat().coerceIn(0.8f, 2.2f),
                    curveAmount = obj.optDouble("curveAmount", 0.0).toFloat().coerceIn(-1f, 1f),
                    spans = obj.optJSONArray("spans")?.let { sArr ->
                        (0 until sArr.length()).mapNotNull { sIdx ->
                            val so = sArr.optJSONObject(sIdx) ?: return@mapNotNull null
                            TextWordSpan(
                                wordIndex = so.optInt("wordIndex", 0).coerceAtLeast(0),
                                colorArgb = so.optInt("colorArgb", 0xFFF5C542.toInt()),
                                scaleFactor = so.optDouble("scaleFactor", 1.0).toFloat().coerceIn(0.7f, 1.8f),
                            )
                        }
                    }.orEmpty(),
                )
            }
        }.getOrDefault(emptyList())
    }
}
