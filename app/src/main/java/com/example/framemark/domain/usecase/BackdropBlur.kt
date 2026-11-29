package com.example.framemark.domain.usecase

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.example.framemark.domain.model.FrameMetrics
import com.example.framemark.domain.model.FramePalette
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Builds the smooth translucent/blurred photo backdrop and floating card shadow
 * shared by both the live Compose preview and full-resolution export.
 */
object BackdropBlur {
    private const val MAX_WORK_EDGE = 160
    private const val BLUR_RADIUS = 12
    private const val BLUR_PASSES = 3
    private const val OVERSCAN = 1.08f
    private const val MAX_SHADOW_EDGE = 480

    fun createBlurredBackdrop(source: Bitmap): Bitmap {
        val srcW = source.width.coerceAtLeast(1)
        val srcH = source.height.coerceAtLeast(1)
        val scale = (MAX_WORK_EDGE.toFloat() / max(srcW, srcH)).coerceAtMost(1f)
        val w = (srcW * scale).roundToInt().coerceAtLeast(2)
        val h = (srcH * scale).roundToInt().coerceAtLeast(2)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val working = if (small.config == Bitmap.Config.ARGB_8888 && small.isMutable) {
            small
        } else {
            val copy = small.copy(Bitmap.Config.ARGB_8888, true)
            if (small !== source) small.recycle()
            copy
        }
        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val radius = BLUR_RADIUS.coerceAtMost(max(1, minOf(w, h) / 3))
        repeat(BLUR_PASSES) {
            boxBlurHorizontal(pixels, temp, w, h, radius)
            boxBlurVertical(temp, pixels, w, h, radius)
        }
        working.setPixels(pixels, 0, w, 0, 0, w, h)
        return working
    }

    fun veilColor(palette: FramePalette): Int = when (palette) {
        FramePalette.Porcelain -> 0x94F4F1EC.toInt()
        FramePalette.Ivory -> 0x99F6F0E4.toInt()
        FramePalette.Ink -> 0x85141414.toInt()
        FramePalette.Graphite -> 0x702A2A2A.toInt()
    }

    fun photoRimColor(palette: FramePalette): Int = when (palette) {
        FramePalette.Porcelain, FramePalette.Ivory -> 0x18000000
        FramePalette.Ink, FramePalette.Graphite -> 0x26FFFFFF
    }

    fun drawBackdrop(
        canvas: Canvas,
        blurred: Bitmap,
        canvasWidth: Int,
        canvasHeight: Int,
        palette: FramePalette,
    ) {
        val dstW = canvasWidth.toFloat()
        val dstH = canvasHeight.toFloat()
        val srcW = blurred.width.toFloat()
        val srcH = blurred.height.toFloat()
        val fillScale = max(dstW / srcW, dstH / srcH) * OVERSCAN
        val drawW = srcW * fillScale
        val drawH = srcH * fillScale
        val left = (dstW - drawW) / 2f
        val top = (dstH - drawH) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val veilPaint = Paint().apply {
            color = veilColor(palette)
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.clipRect(0f, 0f, dstW, dstH)
        canvas.drawBitmap(
            blurred,
            Rect(0, 0, blurred.width, blurred.height),
            RectF(left, top, left + drawW, top + drawH),
            paint,
        )
        canvas.drawRect(0f, 0f, dstW, dstH, veilPaint)
        canvas.restore()
    }

    fun drawPhotoShadow(
        canvas: Canvas,
        metrics: FrameMetrics,
        palette: FramePalette,
    ) {
        val maxEdge = max(metrics.canvasWidth, metrics.canvasHeight).coerceAtLeast(1)
        val scale = (MAX_SHADOW_EDGE.toFloat() / maxEdge).coerceAtMost(1f)
        val sw = (metrics.canvasWidth * scale).roundToInt().coerceAtLeast(2)
        val sh = (metrics.canvasHeight * scale).roundToInt().coerceAtLeast(2)
        val shadowBitmap = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        try {
            val shadowCanvas = Canvas(shadowBitmap)
            val blurRadius = (minOf(metrics.photoWidth, metrics.photoHeight) * 0.024f * scale)
                .coerceIn(2f, 40f)
            val dy = minOf(metrics.photoWidth, metrics.photoHeight) * 0.011f * scale
            val rect = RectF(
                metrics.photoLeft * scale,
                metrics.photoTop * scale + dy,
                (metrics.photoLeft + metrics.photoWidth) * scale,
                (metrics.photoTop + metrics.photoHeight) * scale + dy,
            )
            val corner = metrics.photoCornerRadius * scale
            val shadowAlpha = when (palette) {
                FramePalette.Porcelain, FramePalette.Ivory -> 0x3D000000
                FramePalette.Ink, FramePalette.Graphite -> 0x6E000000
            }
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shadowAlpha
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
            shadowCanvas.drawRoundRect(rect, corner, corner, shadowPaint)
            val blitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(
                shadowBitmap,
                Rect(0, 0, sw, sh),
                RectF(0f, 0f, metrics.canvasWidth.toFloat(), metrics.canvasHeight.toFloat()),
                blitPaint,
            )
        } finally {
            shadowBitmap.recycle()
        }
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = src[row + i.coerceIn(0, w - 1)]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)
                val outPx = src[row + (x - radius).coerceIn(0, w - 1)]
                val inPx = src[row + (x + radius + 1).coerceIn(0, w - 1)]
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window)
                val outPx = src[(y - radius).coerceIn(0, h - 1) * w + x]
                val inPx = src[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }
}
