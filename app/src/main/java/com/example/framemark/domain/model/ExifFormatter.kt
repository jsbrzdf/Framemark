package com.example.framemark.domain.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Turns raw EXIF numbers into the short labels printed on the frame.
 * Pure Kotlin so the formatting can be unit tested without a device.
 */
object ExifFormatter {
    private val makeNoise = setOf(
        "CORPORATION", "CORP", "INC", "INCORPORATED", "CO", "LTD", "LIMITED",
        "GMBH", "AG", "COMPANY", "CAMERA", "CAMERAS", "IMAGING", "DIGITAL",
        "ELECTRONICS", "OPTICAL", "PRECISION", "INDUSTRIAL",
    )

    private val capturedAtPattern = Regex("""(\d{4}):(\d{2}):(\d{2})""")

    fun cameraLabel(make: String?, model: String?): String? {
        val modelClean = model?.trim()?.takeIf { it.isNotEmpty() }
        val makeTokens = make?.trim()
            ?.split(Regex("\\s+"))
            ?.map { it.trim('.', ',') }
            ?.filter { token -> token.isNotEmpty() && token.uppercase(Locale.ROOT) !in makeNoise }
            .orEmpty()
        val makeClean = makeTokens.joinToString(" ").takeIf { it.isNotEmpty() }
        if (modelClean == null) return makeClean
        if (makeClean == null) return modelClean
        val head = makeTokens.first()
        return if (modelClean.contains(head, ignoreCase = true)) {
            modelClean
        } else {
            "$makeClean $modelClean"
        }
    }

    fun focal(mm: Double): String? {
        if (!mm.isFinite() || mm <= 0.0) return null
        val nearest = mm.roundToInt()
        val text = if (abs(mm - nearest) < 0.2) {
            nearest.toString()
        } else {
            String.format(Locale.US, "%.1f", mm)
        }
        return "${text}mm"
    }

    fun aperture(value: Double): String? {
        if (!value.isFinite() || value <= 0.0) return null
        val rounded = (value * 10.0).roundToInt() / 10.0
        val text = if (abs(rounded - rounded.toInt()) < 0.05) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
        return "f/$text"
    }

    fun shutter(seconds: Double): String? {
        if (!seconds.isFinite() || seconds <= 0.0) return null
        if (seconds >= 1.0) {
            val nearest = seconds.roundToInt()
            val text = if (abs(seconds - nearest) < 0.05) {
                nearest.toString()
            } else {
                String.format(Locale.US, "%.1f", seconds)
            }
            return "${text}s"
        }
        val exact = 1.0 / seconds
        val nearestStandard = shutterDenominators.minBy { abs(it - exact) }
        val relativeError = abs(nearestStandard - exact) / exact
        val denominator = if (relativeError < 0.08) {
            nearestStandard
        } else {
            exact.roundToInt().coerceAtLeast(1)
        }
        return "1/${denominator}s"
    }

    private val shutterDenominators = intArrayOf(
        2, 4, 5, 8, 10, 13, 15, 20, 25, 30, 40, 50, 60, 80, 100, 125, 160,
        200, 250, 320, 400, 500, 640, 800, 1000, 1250, 1600, 2000, 2500,
        3200, 4000, 5000, 6400, 8000,
    )

    fun iso(value: Int): String? = if (value > 0) "ISO $value" else null

    fun captureDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = capturedAtPattern.find(raw) ?: return null
        val (year, month, day) = match.destructured
        return "$year.$month.$day"
    }

    fun coordinates(latitude: Double, longitude: Double): String? {
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (abs(latitude) > 90.0 || abs(longitude) > 180.0) return null
        if (latitude == 0.0 && longitude == 0.0) return null
        val latDir = if (latitude >= 0.0) "N" else "S"
        val lonDir = if (longitude >= 0.0) "E" else "W"
        val latText = String.format(Locale.US, "%.2f", abs(latitude))
        val lonText = String.format(Locale.US, "%.2f", abs(longitude))
        return "$latText°$latDir $lonText°$lonDir"
    }

    fun formatPlace(
        locality: String?,
        subLocality: String?,
        adminArea: String?,
        countryName: String?,
    ): String? {
        val primary = listOf(locality, adminArea, subLocality, countryName)
            .firstNotNullOfOrNull { cleanPlaceComponent(it) }
        return primary
    }

    private fun cleanPlaceComponent(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            trimmed.length >= 3 && trimmed.endsWith("市") -> trimmed.dropLast(1)
            trimmed.length >= 3 && trimmed.endsWith("省") -> trimmed.dropLast(1)
            else -> trimmed
        }
    }
}
