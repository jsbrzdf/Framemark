package com.example.framemark.domain

import com.example.framemark.domain.model.ExifFormatter
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExifFormatterTest {
    @Test
    fun shutterUsesClassicFractionsAndWholeSeconds() {
        assertEquals("1/250s", ExifFormatter.shutter(1.0 / 250.0))
        assertEquals("1/2s", ExifFormatter.shutter(0.5))
        assertEquals("2s", ExifFormatter.shutter(2.0))
        assertEquals("1.3s", ExifFormatter.shutter(1.3))
        assertNull(ExifFormatter.shutter(Double.NaN))
        assertNull(ExifFormatter.shutter(0.0))
    }

    @Test
    fun apertureDropsATrailingZero() {
        assertEquals("f/1.8", ExifFormatter.aperture(1.78))
        assertEquals("f/2", ExifFormatter.aperture(2.0))
        assertEquals("f/11", ExifFormatter.aperture(11.0))
        assertNull(ExifFormatter.aperture(-1.0))
    }

    @Test
    fun focalRoundsToTheNearestMillimetre() {
        assertEquals("35mm", ExifFormatter.focal(35.0))
        assertEquals("50mm", ExifFormatter.focal(49.9))
        assertNull(ExifFormatter.focal(0.0))
    }

    @Test
    fun cameraLabelDropsCorporateNoiseAndDoesNotRepeatTheBrand() {
        assertEquals("NIKON Z f", ExifFormatter.cameraLabel("NIKON CORPORATION", "NIKON Z f"))
        assertEquals("Canon EOS R5", ExifFormatter.cameraLabel("Canon", "EOS R5"))
        assertEquals("LEICA Q2", ExifFormatter.cameraLabel("Leica Camera AG", "LEICA Q2"))
        assertEquals("Apple iPhone 16 Pro", ExifFormatter.cameraLabel("Apple", "iPhone 16 Pro"))
        assertNull(ExifFormatter.cameraLabel("  ", null))
    }

    @Test
    fun captureDateReadsExifColonFormat() {
        assertEquals("2024.01.09", ExifFormatter.captureDate("2024:01:09 10:11:12"))
        assertNull(ExifFormatter.captureDate("not a date"))
        assertNull(ExifFormatter.captureDate(null))
    }

    @Test
    fun isoIgnoresMissingValues() {
        assertEquals("ISO 200", ExifFormatter.iso(200))
        assertNull(ExifFormatter.iso(0))
    }

    @Test
    fun exposureLineHonorsTogglesAndPrefers35mmEquivalent() {
        val exif = PhotoExifData(
            focalLength = "28mm",
            focalLength35mm = "28mm",
            aperture = "f/1.7",
            shutterSpeed = "1/200s",
            iso = "ISO 100",
        )
        assertEquals(
            "28mm  f/1.7  1/200s  ISO 100",
            exif.exposureLine(WatermarkConfig()),
        )
        assertEquals(
            "f/1.7",
            exif.exposureLine(
                WatermarkConfig(
                    showFocalLength = false,
                    showShutter = false,
                    showIso = false,
                ),
            ),
        )
        val mixed = PhotoExifData(focalLength = "85mm", focalLength35mm = "128mm")
        assertEquals("128mm", mixed.focalLabel(prefer35mm = true))
        assertEquals("85mm", mixed.focalLabel(prefer35mm = false))
    }

    @Test
    fun formatsCoordinatesAndPlaceNamesCleanly() {
        assertEquals("30.27°N 120.16°E", ExifFormatter.coordinates(30.2741, 120.1551))
        assertEquals("33.87°S 151.21°E", ExifFormatter.coordinates(-33.8688, 151.2093))
        assertNull(ExifFormatter.coordinates(0.0, 0.0))
        assertNull(ExifFormatter.coordinates(Double.NaN, 120.0))

        assertEquals("杭州", ExifFormatter.formatPlace("杭州市", "西湖区", "浙江省", "中国"))
        assertEquals("上海", ExifFormatter.formatPlace(null, "徐汇区", "上海市", "中国"))
        assertEquals("Tokyo", ExifFormatter.formatPlace("Tokyo", null, "Tokyo", "Japan"))
        assertNull(ExifFormatter.formatPlace(null, null, null, null))
    }

    @Test
    fun activeLocationAndSignatureRespectTogglesAndBlankStrings() {
        val visible = WatermarkConfig(
            showLocation = true,
            location = "  杭州  ",
            showSignature = true,
            signature = "  Z.Y.  ",
        )
        assertEquals("杭州", visible.activeLocation)
        assertEquals("Z.Y.", visible.activeSignature)

        val hidden = visible.copy(showLocation = false, showSignature = false)
        assertNull(hidden.activeLocation)
        assertNull(hidden.activeSignature)

        val blank = WatermarkConfig(location = "   ", signature = "")
        assertNull(blank.activeLocation)
        assertNull(blank.activeSignature)
    }
}
