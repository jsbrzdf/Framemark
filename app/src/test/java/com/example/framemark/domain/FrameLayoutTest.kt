package com.example.framemark.domain

import com.example.framemark.domain.model.FrameLayout
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.WatermarkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class FrameLayoutTest {
    @Test
    fun classicFrameKeepsThePhotoFlushAndAddsABottomBand() {
        val metrics = FrameLayout.measure(1000, 800, WatermarkConfig(frameRatio = 0.10f))
        assertEquals(1000, metrics.canvasWidth)
        assertEquals(900, metrics.canvasHeight)
        assertEquals(0, metrics.photoLeft)
        assertEquals(0, metrics.photoTop)
        assertEquals(800, metrics.bandTop)
        assertEquals(100, metrics.bandHeight)
    }

    @Test
    fun galleryAndPolaroidInsetThePhoto() {
        val gallery = FrameLayout.measure(
            1000,
            1000,
            WatermarkConfig(style = FrameStyle.Gallery, frameRatio = 0.12f),
        )
        val polaroid = FrameLayout.measure(
            1000,
            1000,
            WatermarkConfig(style = FrameStyle.Polaroid, frameRatio = 0.12f),
        )
        assertTrue(gallery.photoLeft > 0)
        assertEquals(1000 + gallery.photoLeft * 2, gallery.canvasWidth)
        assertTrue(gallery.bandHeight > gallery.photoLeft)
        assertTrue(polaroid.bandHeight > gallery.bandHeight)
        assertEquals(polaroid.photoTop, polaroid.photoLeft)
    }

    @Test
    fun fontSizeStaysPutWhenTheFrameRatioChanges() {
        val thin = FrameLayout.measure(
            2000,
            1500,
            WatermarkConfig(frameRatio = FrameLayout.MIN_RATIO, textScale = 1f),
        )
        val thick = FrameLayout.measure(
            2000,
            1500,
            WatermarkConfig(frameRatio = FrameLayout.MAX_RATIO, textScale = 1f),
        )
        assertTrue(thick.bandHeight > thin.bandHeight)
        assertEquals(thin.primaryTextSize, thick.primaryTextSize)
        val larger = FrameLayout.measure(
            2000,
            1500,
            WatermarkConfig(frameRatio = FrameLayout.MIN_RATIO, textScale = 1.5f),
        )
        assertEquals(thin.primaryTextSize * 1.5f, larger.primaryTextSize, 0.01f)
    }

    @Test
    fun ratioIsClampedToTheSupportedRange() {
        val low = FrameLayout.measure(2000, 1000, WatermarkConfig(frameRatio = 0.01f))
        val high = FrameLayout.measure(2000, 1000, WatermarkConfig(frameRatio = 0.9f))
        val capped = FrameLayout.measure(2000, 1000, WatermarkConfig(frameRatio = FrameLayout.MAX_RATIO))
        assertEquals((2000 * FrameLayout.MIN_RATIO).roundToInt(), low.bandHeight)
        assertEquals(capped.bandHeight, high.bandHeight)
        assertTrue(high.bandHeight > low.bandHeight)
    }

    @Test
    fun minimalUsesEqualNarrowFourSidedBorderWithNoText() {
        val landscape = FrameLayout.measure(
            2000,
            1000,
            WatermarkConfig(style = FrameStyle.Minimal, frameRatio = 0.03f),
        )
        assertEquals(30, landscape.photoLeft)
        assertEquals(30, landscape.photoTop)
        assertEquals(30, landscape.bandHeight)
        assertEquals(2060, landscape.canvasWidth)
        assertEquals(1060, landscape.canvasHeight)
        assertEquals(0f, landscape.primaryTextSize, 0.001f)
        assertEquals(0f, landscape.photoCornerRadius, 0.001f)

        val ultraThin = FrameLayout.measure(
            2000,
            1000,
            WatermarkConfig(style = FrameStyle.Minimal, frameRatio = 0.001f),
        )
        assertEquals(10, ultraThin.photoLeft)
    }

    @Test
    fun atmosphereAddsRoundedCornersAndBottomBand() {
        val metrics = FrameLayout.measure(
            2000,
            1500,
            WatermarkConfig(style = FrameStyle.Atmosphere, frameRatio = FrameStyle.Atmosphere.suggestedRatio),
        )
        assertTrue(metrics.photoLeft > 0)
        assertEquals(metrics.photoLeft, metrics.photoTop)
        assertTrue(metrics.bandHeight > metrics.photoLeft)
        assertTrue(metrics.photoCornerRadius > 0f)
        assertTrue(metrics.primaryTextSize > 0f)
    }
}
