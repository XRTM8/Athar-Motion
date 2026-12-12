package com.xrtm8.atharmotion.model

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false),
}

enum class PlatformPreset(val label: String) {
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
}

enum class PostFormat(val aspectLabel: String, val ratioWidth: Int, val ratioHeight: Int) {
    ORIGINAL("Original", 0, 0),
    REEL("9:16", 9, 16),
    FEED("4:5", 4, 5),
    STORY("9:16", 9, 16),
    LANDSCAPE("16:9", 16, 9),
}

enum class QualityMode {
    MAXIMUM,
    BALANCED,
    COMPACT,
}

enum class FramingMode {
    CONTAIN,
    COVER,
}

enum class OutputResolution(val shortEdge: Int, val label: String) {
    SOURCE(0, "Original"),
    FHD_1080P(1080, "1080p"),
    UHD_4K(2160, "4K"),
}

enum class VideoCodecChoice(val label: String) {
    H264("H.264"),
    HEVC("HEVC"),
}

enum class TargetFps(val fps: Int?) {
    SOURCE(null),
    FPS_30(30),
    FPS_60(60),
}

enum class AudioQuality(val bitrateBps: Int, val label: String) {
    AAC_128(128_000, "128k"),
    AAC_192(192_000, "192k"),
    AAC_320(320_000, "320k"),
}

enum class BatchItemStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

enum class EnhancementPreset {
    NATURAL,
    CRISP_TEXT,
    LOW_LIGHT,
    CINEMA,
    KODAK_GOLD,
    CINESTILL_800T,
    BW_NOIR,
    SOCIAL_POP,
    CUSTOM,
}

enum class FourKBlockReason {
    NONE,
    PLATFORM_LIMIT,
    DEVICE_UNSUPPORTED,
}

enum class AtmosphereMask(val assetName: String?, val labelEn: String, val labelAr: String) {
    NONE(null, "None", "بدون"),
    OLIVE("mask_olive_dappled.webp", "Olive Shade", "ظل زيتون"),
    PALM("mask_palm_canopy.webp", "Palm Shade", "ظل نخيل"),
    SUNSET("mask_sunset_leak.webp", "Sunset Leak", "ضوء غروب"),
    PRISM("mask_prism_caustic.webp", "Prism", "انكسار ضوئي"),
    INCENSE("mask_smoke_incense.webp", "Incense", "دخان بخور"),
    MIST("mask_smoke_ambient_mist.webp", "Mist", "ضباب ناعم"),
    HALO("mask_smoke_halo.webp", "Smoke Halo", "هالة دخان"),
}

enum class KenBurnsMode(val labelEn: String, val labelAr: String) {
    NONE("Static", "ثابت"),
    ZOOM_IN("Zoom In", "تقريب بطيء"),
    ZOOM_OUT("Zoom Out", "تبعيد بطيء"),
    PAN_LEFT("Pan", "تحريك أفقي"),
}

enum class ProceduralPattern(val labelEn: String, val labelAr: String) {
    NONE("None", "بدون"),
    GRID("Grid", "شبكة"),
    DOTS("Dots", "نقاط"),
    FRAME_BORDER("Editorial Frame", "إطار تحريري"),
    ISLAMIC_STAR("Geometric Star", "نجمة هندسية"),
}
