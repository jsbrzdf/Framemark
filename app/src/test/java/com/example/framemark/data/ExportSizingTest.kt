package com.example.framemark.data

import com.example.framemark.data.repository.ExportSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportSizingTest {
    @Test
    fun smallPhotosStayAtFullResolution() {
        assertEquals(1, ExportSizing.sampleSize(1000, 1000, maxPixels = 2_000_000))
    }

    @Test
    fun sampleSizeIsThePowerOfTwoThatFitsThePixelBudget() {
        assertEquals(2, ExportSizing.sampleSize(4000, 4000, maxPixels = 8_000_000))
        assertEquals(4, ExportSizing.sampleSize(8000, 6000, maxPixels = 4_000_000))
    }

    @Test
    fun longEdgeIsCappedEvenWhenThePixelCountWouldFit() {
        assertEquals(2, ExportSizing.sampleSize(10_000, 1000, maxPixels = 40_000_000, maxEdge = 8192))
    }

    @Test
    fun memoryBudgetStaysInsideAPracticalRange() {
        val pixels = ExportSizing.maxPixels(256L * 1024L * 1024L)
        assertTrue(pixels in 8_000_000L..20_000_000L)
    }
}
