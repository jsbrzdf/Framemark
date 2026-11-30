package com.example.framemark.domain.model

enum class FrameStyle(
    val label: String,
    val suggestedRatio: Float,
    val minRatio: Float = FrameLayout.MIN_RATIO,
    val maxRatio: Float = FrameLayout.MAX_RATIO,
    val showsMetadata: Boolean = true,
) {
    Classic("经典", 0.11f),
    Gallery("画廊", 0.12f),
    Polaroid("拍立得", 0.16f),
    Minimal("极简", 0.03f, minRatio = 0.01f, maxRatio = 0.12f, showsMetadata = false),
    Atmosphere("氛围", 0.13f, minRatio = 0.08f, maxRatio = 0.24f),
}

enum class FramePalette(
    val background: Int,
    val foreground: Int,
    val accent: Int,
    val label: String,
) {
    Porcelain(0xFFF4F1EC.toInt(), 0xFF1A1A1A.toInt(), 0xFFD0121A.toInt(), "瓷白"),
    Ivory(0xFFF6F0E4.toInt(), 0xFF2C261C.toInt(), 0xFF8C3A2F.toInt(), "象牙"),
    Ink(0xFF141414.toInt(), 0xFFF3F1EC.toInt(), 0xFFE8E4DC.toInt(), "墨黑"),
    Graphite(0xFF2A2A2A.toInt(), 0xFFF2F2F2.toInt(), 0xFFD0D0D0.toInt(), "石墨"),
}

data class WatermarkConfig(
    val style: FrameStyle = FrameStyle.Classic,
    val frameRatio: Float = 0.11f,
    val textScale: Float = 1f,
    val palette: FramePalette = FramePalette.Porcelain,
    val showCamera: Boolean = true,
    val showLens: Boolean = true,
    val showFocalLength: Boolean = true,
    val showAperture: Boolean = true,
    val showShutter: Boolean = true,
    val showIso: Boolean = true,
    val showDate: Boolean = true,
    val showLocation: Boolean = true,
    val location: String = "",
    val showSignature: Boolean = true,
    val signature: String = "",
    val showLogo: Boolean = true,
    val brandLogo: BrandLogoSelection = BrandLogoSelection.Auto,
    val prefer35mm: Boolean = true,
) {
    val activeLocation: String?
        get() = if (showLocation) location.trim().takeIf { it.isNotEmpty() } else null

    val activeSignature: String?
        get() = if (showSignature) signature.trim().takeIf { it.isNotEmpty() } else null
}
