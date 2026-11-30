package com.example.framemark.domain.usecase

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.framemark.domain.model.CameraBrand
import com.example.framemark.domain.model.CameraBrandMatcher
import com.example.framemark.domain.model.FrameMetrics
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import java.util.Locale

/**
 * Draws the typography and camera brand logo inside the watermark band.
 * The photo and border fill are placed by the caller in the same coordinate space.
 */
object WatermarkPainter {
    fun draw(
        canvas: Canvas,
        metrics: FrameMetrics,
        exif: PhotoExifData,
        config: WatermarkConfig,
    ) {
        if (!config.style.showsMetadata) return
        val brand = if (config.showLogo) {
            CameraBrandMatcher.resolve(config.brandLogo, exif)
        } else {
            null
        }
        canvas.save()
        canvas.clipRect(
            0f,
            metrics.bandTop.toFloat(),
            metrics.canvasWidth.toFloat(),
            (metrics.bandTop + metrics.bandHeight).toFloat(),
        )
        when (config.style) {
            FrameStyle.Classic -> drawClassic(canvas, metrics, exif, config, brand)
            FrameStyle.Gallery -> drawCentered(canvas, metrics, exif, config, brand, tracked = true, serif = false)
            FrameStyle.Polaroid -> drawCentered(canvas, metrics, exif, config, brand, tracked = false, serif = true)
            FrameStyle.Minimal -> Unit
            FrameStyle.Atmosphere -> drawCentered(canvas, metrics, exif, config, brand, tracked = true, serif = false)
        }
        canvas.restore()
    }

    private fun drawClassic(
        canvas: Canvas,
        metrics: FrameMetrics,
        exif: PhotoExifData,
        config: WatermarkConfig,
        brand: CameraBrand?,
    ) {
        val left = mutableListOf<Line>()
        if (config.showCamera) {
            exif.cameraLabel?.let { left += Line(it.uppercase(Locale.ROOT), emphasis = true) }
        }
        if (config.showLens && !exif.lens.isNullOrBlank()) {
            left += Line(exif.lens, emphasis = left.isEmpty())
        }

        val datePart = if (config.showDate) exif.capturedAt?.takeIf { it.isNotBlank() } else null
        val locationPart = config.activeLocation
        val signaturePart = config.activeSignature
        val dateAndLocation = listOfNotNull(datePart, locationPart)
            .joinToString("  ·  ")
            .takeIf { it.isNotEmpty() }

        var signatureOnLeft = false
        if (signaturePart != null && left.size < 2 && dateAndLocation != null) {
            left += Line(signaturePart, emphasis = left.isEmpty())
            signatureOnLeft = true
        }

        val right = mutableListOf<Line>()
        val params = exif.exposureLine(config, separator = "   ")
        if (params.isNotEmpty()) right += Line(params, emphasis = true)
        val rightMeta = listOfNotNull(
            datePart,
            locationPart,
            if (signatureOnLeft) null else signaturePart,
        ).joinToString("  ·  ").takeIf { it.isNotEmpty() }
        if (rightMeta != null) {
            right += Line(rightMeta, emphasis = right.isEmpty())
        }

        if (left.isEmpty() && right.isEmpty()) {
            drawSoloMark(canvas, metrics, config, brand)
            return
        }

        val bandTop = metrics.bandTop.toFloat()
        val bandHeight = metrics.bandHeight.toFloat()
        val usableBandWidth = (metrics.canvasWidth - metrics.horizontalPadding * 2f).coerceAtLeast(1f)

        var logoWidth = 0f
        var logoHeight = 0f
        var dividerGap = 0f
        var dividerThickness = 0f
        val logoSpace: Float
        if (brand != null) {
            val spec = BrandLogoPainter.specFor(brand)
            val targetHeight = if (spec.isWordmark) {
                metrics.primaryTextSize * 0.88f
            } else {
                metrics.primaryTextSize * 1.48f
            }
            val maxHeight = bandHeight * if (spec.isWordmark) 0.36f else 0.54f
            val maxWidth = usableBandWidth * if (spec.isWordmark) 0.24f else 0.14f
            val measured = BrandLogoPainter.measure(brand, targetHeight, maxWidth, maxHeight)
            logoWidth = measured.first
            logoHeight = measured.second
            if (left.isNotEmpty()) {
                dividerGap = metrics.primaryTextSize * 0.42f
                dividerThickness = (metrics.primaryTextSize * 0.045f).coerceAtLeast(1.5f)
                logoSpace = logoWidth + dividerGap * 2f + dividerThickness
            } else {
                logoSpace = logoWidth + metrics.primaryTextSize * 0.55f
            }
        } else {
            logoSpace = 0f
        }

        val contentLeft = metrics.horizontalPadding + logoSpace
        val contentRight = metrics.canvasWidth - metrics.horizontalPadding
        val width = (contentRight - contentLeft).coerceAtLeast(1f)
        val gap = metrics.primaryTextSize * 0.7f
        val leftWidth: Float
        val rightWidth: Float
        when {
            left.isEmpty() -> {
                leftWidth = 0f
                rightWidth = width
            }
            right.isEmpty() -> {
                leftWidth = width
                rightWidth = 0f
            }
            else -> {
                val usable = (width - gap).coerceAtLeast(2f)
                leftWidth = usable * 0.46f
                rightWidth = usable - leftWidth
            }
        }

        val leftLines = prepare(left.take(2), leftWidth, metrics, config, tracking = 0.035f, serif = false)
        val rightLines = prepare(right.take(2), rightWidth, metrics, config, tracking = 0.02f, serif = false)

        if (brand != null) {
            val classicCenterY = bandTop + bandHeight * 0.515f
            BrandLogoPainter.draw(
                canvas = canvas,
                brand = brand,
                left = metrics.horizontalPadding,
                top = classicCenterY - logoHeight / 2f,
                width = logoWidth,
                height = logoHeight,
                palette = config.palette,
            )
            if (leftLines.isNotEmpty()) {
                val leftGap = leftLines.minOf { it.paint.textSize } * 0.24f
                val leftInk = measureInkBounds(leftLines, leftGap)
                val dividerHeight = maxOf(logoHeight, leftInk.height * 0.95f)
                    .coerceAtMost(bandHeight * 0.56f)
                val dividerX = metrics.horizontalPadding + logoWidth + dividerGap
                val dividerTop = classicCenterY - dividerHeight / 2f
                canvas.drawRect(
                    dividerX,
                    dividerTop,
                    dividerX + dividerThickness,
                    dividerTop + dividerHeight,
                    dividerPaint(config),
                )
            }
        }

        drawLines(canvas, leftLines, contentLeft, Paint.Align.LEFT, bandTop, bandHeight)
        drawLines(canvas, rightLines, contentRight, Paint.Align.RIGHT, bandTop, bandHeight)
    }

    private fun drawCentered(
        canvas: Canvas,
        metrics: FrameMetrics,
        exif: PhotoExifData,
        config: WatermarkConfig,
        brand: CameraBrand?,
        tracked: Boolean,
        serif: Boolean,
    ) {
        val lines = mutableListOf<Line>()
        if (config.showCamera) {
            exif.cameraLabel?.let { label ->
                lines += Line(
                    text = if (tracked) label.uppercase(Locale.ROOT) else label,
                    emphasis = true,
                )
            }
        }
        val params = exif.exposureLine(config, separator = "  ·  ")
        if (params.isNotEmpty()) lines += Line(params, emphasis = lines.isEmpty())
        metadataLine(exif, config)?.let { meta ->
            lines += Line(meta, emphasis = lines.isEmpty())
        }
        if (lines.isEmpty()) {
            drawSoloMark(canvas, metrics, config, brand)
            return
        }

        val maxWidth = (metrics.canvasWidth - metrics.horizontalPadding * 2f).coerceAtLeast(1f)
        val prepared = prepare(
            lines = lines.take(3),
            maxWidth = maxWidth,
            metrics = metrics,
            config = config,
            tracking = if (tracked) 0.16f else 0.015f,
            serif = serif,
        )

        var logoWidth = 0f
        var logoHeight = 0f
        var markGap = 0f
        if (brand != null) {
            val spec = BrandLogoPainter.specFor(brand)
            val targetHeight = if (spec.isWordmark) {
                metrics.primaryTextSize * 0.88f
            } else {
                metrics.primaryTextSize * 1.36f
            }
            val maxLogoHeight = metrics.bandHeight * if (spec.isWordmark) 0.22f else 0.28f
            val maxLogoWidth = maxWidth * if (spec.isWordmark) 0.44f else 0.26f
            val measured = BrandLogoPainter.measure(brand, targetHeight, maxLogoWidth, maxLogoHeight)
            logoWidth = measured.first
            logoHeight = measured.second
            markGap = metrics.primaryTextSize * 0.50f
        }

        var textGap = prepared.minOf { it.paint.textSize } * 0.26f
        var textInk = measureInkBounds(prepared, textGap)
        var totalVisualHeight = if (brand != null) {
            logoHeight + markGap + textInk.height
        } else {
            textInk.height
        }

        val topPad = metrics.bandHeight * if (config.style == FrameStyle.Atmosphere) 0.19f else 0.17f
        val bottomPad = metrics.bandHeight * 0.14f
        val availableHeight = (metrics.bandHeight - topPad - bottomPad).coerceAtLeast(1f)

        if (totalVisualHeight > availableHeight) {
            val fitScale = (availableHeight / totalVisualHeight).coerceIn(0.35f, 1f)
            logoWidth *= fitScale
            logoHeight *= fitScale
            markGap *= fitScale
            textGap *= fitScale
            prepared.forEach { it.paint.textSize *= fitScale }
            textInk = measureInkBounds(prepared, textGap)
            totalVisualHeight = if (brand != null) {
                logoHeight + markGap + textInk.height
            } else {
                textInk.height
            }
        }

        val visualTop = metrics.bandTop + topPad + (availableHeight - totalVisualHeight) / 2f
        val center = metrics.canvasWidth / 2f

        val textVisualTop = if (brand != null) {
            BrandLogoPainter.draw(
                canvas = canvas,
                brand = brand,
                left = center - logoWidth / 2f,
                top = visualTop,
                width = logoWidth,
                height = logoHeight,
                palette = config.palette,
            )
            visualTop + logoHeight + markGap
        } else {
            visualTop
        }
        drawLinesAt(canvas, prepared, center, Paint.Align.CENTER, textVisualTop - textInk.top, textGap)
    }

    private fun drawSoloMark(
        canvas: Canvas,
        metrics: FrameMetrics,
        config: WatermarkConfig,
        brand: CameraBrand?,
    ) {
        if (brand == null) return
        val spec = BrandLogoPainter.specFor(brand)
        val usableWidth = (metrics.canvasWidth - metrics.horizontalPadding * 2f).coerceAtLeast(1f)
        val targetHeight = metrics.primaryTextSize * if (spec.isWordmark) 1.2f else 1.8f
        val maxHeight = metrics.bandHeight * if (spec.isWordmark) 0.34f else 0.48f
        val maxWidth = usableWidth * 0.48f
        val (logoWidth, logoHeight) = BrandLogoPainter.measure(brand, targetHeight, maxWidth, maxHeight)
        BrandLogoPainter.draw(
            canvas = canvas,
            brand = brand,
            left = (metrics.canvasWidth - logoWidth) / 2f,
            top = metrics.bandTop + (metrics.bandHeight - logoHeight) / 2f,
            width = logoWidth,
            height = logoHeight,
            palette = config.palette,
        )
    }

    private fun prepare(
        lines: List<Line>,
        maxWidth: Float,
        metrics: FrameMetrics,
        config: WatermarkConfig,
        tracking: Float,
        serif: Boolean,
    ): List<PreparedLine> {
        if (lines.isEmpty() || maxWidth <= 0f) return emptyList()
        val prepared = lines.map { line ->
            val preferred = if (line.emphasis) metrics.primaryTextSize else metrics.secondaryTextSize
            val paint = textPaint(
                color = if (line.emphasis) config.palette.foreground else config.palette.foreground.withAlpha(0xC4),
                size = preferred,
                emphasis = line.emphasis,
                tracking = if (line.emphasis) tracking else tracking * 0.4f,
                serif = serif && line.emphasis,
            )
            PreparedLine(fitText(paint, line.text, maxWidth, preferred, preferred * 0.42f), paint)
        }
        return prepared
    }

    private fun drawLines(
        canvas: Canvas,
        lines: List<PreparedLine>,
        x: Float,
        align: Paint.Align,
        bandTop: Float,
        bandHeight: Float,
    ) {
        if (lines.isEmpty()) return
        var gap = lines.minOf { it.paint.textSize } * 0.24f
        var ink = measureInkBounds(lines, gap)
        val availableHeight = (bandHeight * 0.72f).coerceAtLeast(1f)
        if (ink.height > availableHeight) {
            val fitScale = (availableHeight / ink.height).coerceIn(0.4f, 1f)
            gap *= fitScale
            lines.forEach { it.paint.textSize *= fitScale }
            ink = measureInkBounds(lines, gap)
        }
        val visualTop = bandTop + (bandHeight - ink.height) / 2f + bandHeight * 0.015f
        drawLinesAt(canvas, lines, x, align, visualTop - ink.top, gap)
    }

    private fun drawLinesAt(
        canvas: Canvas,
        lines: List<PreparedLine>,
        x: Float,
        align: Paint.Align,
        top: Float,
        gap: Float,
    ) {
        var cursor = top
        lines.forEach { line ->
            line.paint.textAlign = align
            val baseline = cursor - line.paint.fontMetrics.ascent
            canvas.drawText(line.text, x, baseline, line.paint)
            cursor += line.paint.lineHeight() + gap
        }
    }

    private fun measureInkBounds(lines: List<PreparedLine>, gap: Float): InkBounds {
        if (lines.isEmpty()) return InkBounds(0f, 0f)
        val rect = Rect()
        var cursor = 0f
        var minTop = Float.POSITIVE_INFINITY
        var maxBottom = Float.NEGATIVE_INFINITY
        lines.forEachIndexed { index, line ->
            val baseline = cursor - line.paint.fontMetrics.ascent
            if (line.text.isNotEmpty()) {
                line.paint.getTextBounds(line.text, 0, line.text.length, rect)
                minTop = minOf(minTop, baseline + rect.top)
                maxBottom = maxOf(maxBottom, baseline + rect.bottom)
            } else {
                minTop = minOf(minTop, cursor)
                maxBottom = maxOf(maxBottom, cursor + line.paint.lineHeight())
            }
            cursor += line.paint.lineHeight()
            if (index != lines.lastIndex) cursor += gap
        }
        if (!minTop.isFinite() || !maxBottom.isFinite() || maxBottom <= minTop) {
            return InkBounds(0f, cursor.coerceAtLeast(1f))
        }
        return InkBounds(minTop, maxBottom)
    }

    private fun fitText(
        paint: Paint,
        text: String,
        maxWidth: Float,
        preferred: Float,
        min: Float,
    ): String {
        paint.textSize = preferred
        while (paint.measureText(text) > maxWidth && paint.textSize > min) {
            paint.textSize *= 0.92f
        }
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end).trimEnd() + ellipsis) > maxWidth) {
            end--
        }
        if (end <= 0) return ""
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun textPaint(
        color: Int,
        size: Float,
        emphasis: Boolean,
        tracking: Float,
        serif: Boolean,
    ): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.color = color
            textSize = size
            typeface = when {
                serif -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                emphasis -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                else -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            }
            letterSpacing = tracking
            isSubpixelText = true
        }
    }

    private fun metadataLine(exif: PhotoExifData, config: WatermarkConfig): String? {
        return listOfNotNull(
            if (config.showDate) exif.capturedAt?.takeIf { it.isNotBlank() } else null,
            config.activeLocation,
            config.activeSignature,
        ).joinToString("  ·  ").takeIf { it.isNotEmpty() }
    }

    private fun dividerPaint(config: WatermarkConfig): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.palette.foreground.withAlpha(0x38)
            style = Paint.Style.FILL
        }
    }

    private fun Paint.lineHeight(): Float = fontMetrics.descent - fontMetrics.ascent

    private fun Int.withAlpha(alpha: Int): Int = (this and 0x00FFFFFF) or (alpha shl 24)

    private data class Line(val text: String, val emphasis: Boolean)

    private data class PreparedLine(val text: String, val paint: Paint)

    private data class InkBounds(val top: Float, val bottom: Float) {
        val height: Float get() = (bottom - top).coerceAtLeast(1f)
    }
}
