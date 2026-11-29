package com.example.framemark.domain.usecase

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.framemark.domain.model.FrameLayout
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig

/**
 * Composites the border onto a real bitmap. Callers pass the decoded photo,
 * never a screenshot of the preview, so the saved file keeps the source pixels.
 */
class RenderWatermarkUseCase {
    fun render(
        source: Bitmap,
        exif: PhotoExifData,
        config: WatermarkConfig,
    ): Bitmap {
        val metrics = FrameLayout.measure(source.width, source.height, config)
        if (metrics.canvasWidth > 16_000 || metrics.canvasHeight > 16_000) {
            error("照片尺寸超出可导出范围")
        }
        val output = Bitmap.createBitmap(
            metrics.canvasWidth,
            metrics.canvasHeight,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (config.style == FrameStyle.Atmosphere) {
            val blurred = BackdropBlur.createBlurredBackdrop(source)
            try {
                BackdropBlur.drawBackdrop(
                    canvas = canvas,
                    blurred = blurred,
                    canvasWidth = metrics.canvasWidth,
                    canvasHeight = metrics.canvasHeight,
                    palette = config.palette,
                )
            } finally {
                blurred.recycle()
            }
            BackdropBlur.drawPhotoShadow(canvas, metrics, config.palette)
            val photoRect = RectF(
                metrics.photoLeft.toFloat(),
                metrics.photoTop.toFloat(),
                (metrics.photoLeft + metrics.photoWidth).toFloat(),
                (metrics.photoTop + metrics.photoHeight).toFloat(),
            )
            val clipPath = Path().apply {
                addRoundRect(
                    photoRect,
                    metrics.photoCornerRadius,
                    metrics.photoCornerRadius,
                    Path.Direction.CW,
                )
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(source, metrics.photoLeft.toFloat(), metrics.photoTop.toFloat(), bitmapPaint)
            canvas.restore()

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BackdropBlur.photoRimColor(config.palette)
                style = Paint.Style.STROKE
                strokeWidth = (metrics.canvasWidth * 0.0012f).coerceAtLeast(1f)
            }
            canvas.drawRoundRect(
                photoRect,
                metrics.photoCornerRadius,
                metrics.photoCornerRadius,
                rimPaint,
            )
        } else {
            canvas.drawColor(config.palette.background)
            canvas.drawBitmap(
                source,
                metrics.photoLeft.toFloat(),
                metrics.photoTop.toFloat(),
                bitmapPaint,
            )
        }

        WatermarkPainter.draw(canvas, metrics, exif, config)
        return output
    }
}
