package com.example.framemark.domain

import com.example.framemark.domain.model.BrandLogoSelection
import com.example.framemark.domain.model.CameraBrand
import com.example.framemark.domain.model.CameraBrandMatcher
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.usecase.BrandLogoPainter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraBrandMatcherTest {
    @Test
    fun detectsPanasonicAndLumixCameras() {
        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.detect("Panasonic", "DC-S5M2"))
        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.detect("PANASONIC", "DC-S5M2X"))
        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.detect(null, "DC-S5M2"))
        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.detect(null, "DMC-GX85"))
        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.detect("Matsushita", "LUMIX S5"))
    }

    @Test
    fun detectsSamsungDevices() {
        assertEquals(CameraBrand.Samsung, CameraBrandMatcher.detect("samsung", "SM-S9280"))
        assertEquals(CameraBrand.Samsung, CameraBrandMatcher.detect("SAMSUNG", "Galaxy S24 Ultra"))
        assertEquals(CameraBrand.Samsung, CameraBrandMatcher.detect(null, "SM-S918B"))
    }

    @Test
    fun detectsXiaomiSubBrands() {
        assertEquals(CameraBrand.Xiaomi, CameraBrandMatcher.detect("Xiaomi", "23116PN5BC"))
        assertEquals(CameraBrand.Xiaomi, CameraBrandMatcher.detect("Xiaomi", "Xiaomi 14 Ultra"))
        assertEquals(CameraBrand.Xiaomi, CameraBrandMatcher.detect("Redmi", "Redmi K70 Pro"))
        assertEquals(CameraBrand.Xiaomi, CameraBrandMatcher.detect(null, "POCO F6"))
    }

    @Test
    fun returnsNullForUnsupportedOrEmptyExif() {
        assertNull(CameraBrandMatcher.detect("Apple", "iPhone 16 Pro"))
        assertNull(CameraBrandMatcher.detect("SONY", "ILCE-7M4"))
        assertNull(CameraBrandMatcher.detect(null, null))
        assertNull(CameraBrandMatcher.detect("   ", ""))
    }

    @Test
    fun resolveHonorsAutoAndManualOverride() {
        val lumixExif = PhotoExifData(make = "Panasonic", model = "DC-S5M2")
        val unknownExif = PhotoExifData(make = "Sony", model = "ILCE-7M4")

        assertEquals(CameraBrand.Lumix, CameraBrandMatcher.resolve(BrandLogoSelection.Auto, lumixExif))
        assertNull(CameraBrandMatcher.resolve(BrandLogoSelection.Auto, unknownExif))
        assertEquals(CameraBrand.Xiaomi, CameraBrandMatcher.resolve(BrandLogoSelection.Xiaomi, lumixExif))
        assertEquals(CameraBrand.Samsung, CameraBrandMatcher.resolve(BrandLogoSelection.Samsung, unknownExif))
    }

    @Test
    fun measurePreservesAspectRatioAndClampsWithinBounds() {
        CameraBrand.entries.forEach { brand ->
            val spec = BrandLogoPainter.specFor(brand)
            val (w, h) = BrandLogoPainter.measure(
                brand = brand,
                targetHeight = 100f,
                maxWidth = 300f,
                maxHeight = 80f,
            )
            assertTrue("width exceeds bound for $brand", w <= 300.01f)
            assertTrue("height exceeds bound for $brand", h <= 80.01f)
            assertEquals(spec.aspectRatio, w / h, 0.01f)
        }
    }
}
