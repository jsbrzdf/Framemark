package com.example.framemark.domain.model

/**
 * Cleaned, display-ready EXIF. Empty strings are stored as null so the frame
 * can omit a line instead of printing a blank gap.
 */
data class PhotoExifData(
    val make: String? = null,
    val model: String? = null,
    val lens: String? = null,
    val focalLength: String? = null,
    val focalLength35mm: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val capturedAt: String? = null,
    val capturedAtRaw: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val location: String? = null,
) {
    val cameraLabel: String?
        get() = ExifFormatter.cameraLabel(make, model)

    val hasGps: Boolean
        get() = latitude != null && longitude != null

    val coordinatesLabel: String?
        get() = if (latitude != null && longitude != null) {
            ExifFormatter.coordinates(latitude, longitude)
        } else {
            null
        }

    fun focalLabel(prefer35mm: Boolean): String? {
        return if (prefer35mm) focalLength35mm ?: focalLength else focalLength ?: focalLength35mm
    }

    fun exposureLine(config: WatermarkConfig, separator: String = "  "): String {
        return buildList {
            if (config.showFocalLength) focalLabel(config.prefer35mm)?.let(::add)
            if (config.showAperture) aperture?.let(::add)
            if (config.showShutter) shutterSpeed?.let(::add)
            if (config.showIso) iso?.let(::add)
        }.joinToString(separator)
    }

    companion object {
        val Empty = PhotoExifData()
    }
}
