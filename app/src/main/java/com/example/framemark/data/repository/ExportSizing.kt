package com.example.framemark.data.repository

import kotlin.math.max

/**
 * Picks a power-of-two downsample so the export bitmap stays inside the
 * process heap. The frame is still drawn at that bitmap's full pixel size.
 */
object ExportSizing {
    const val MAX_EDGE = 8192

    fun maxPixels(maxMemoryBytes: Long): Long {
        val budget = (maxMemoryBytes * 0.22).toLong()
        return (budget / 4L).coerceIn(8_000_000L, 20_000_000L)
    }

    fun sampleSize(
        width: Int,
        height: Int,
        maxPixels: Long,
        maxEdge: Int = MAX_EDGE,
    ): Int {
        var sample = 1
        val longest = max(width, height).coerceAtLeast(1)
        while (sample < longest) {
            val scaledWidth = (width / sample).coerceAtLeast(1)
            val scaledHeight = (height / sample).coerceAtLeast(1)
            val tooWide = scaledWidth > maxEdge || scaledHeight > maxEdge
            val tooHeavy = scaledWidth.toLong() * scaledHeight > maxPixels
            if (!tooWide && !tooHeavy) break
            val next = sample shl 1
            if (next <= sample) break
            sample = next
        }
        return sample
    }
}
