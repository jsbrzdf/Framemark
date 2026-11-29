package com.example.framemark.domain.model

import kotlin.math.roundToInt

/**
 * Pixel geometry shared by the on-screen preview and the export canvas.
 * Every inset and font size is a fraction of the photo dimensions, so a preview
 * scaled to the screen matches the file written to the gallery.
 */
data class FrameMetrics(
    val photoWidth: Int,
    val photoHeight: Int,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val photoLeft: Int,
    val photoTop: Int,
    val bandTop: Int,
    val bandHeight: Int,
    val primaryTextSize: Float,
    val secondaryTextSize: Float,
    val horizontalPadding: Float,
    val photoCornerRadius: Float = 0f,
)

object FrameLayout {
    const val MIN_RATIO = 0.06f
    const val MAX_RATIO = 0.24f
    const val MIN_TEXT_SCALE = 0.6f
    const val MAX_TEXT_SCALE = 1.8f

    fun measure(photoWidth: Int, photoHeight: Int, config: WatermarkConfig): FrameMetrics {
        require(photoWidth > 0 && photoHeight > 0) { "照片尺寸无效" }
        val ratio = config.frameRatio.coerceIn(config.style.minRatio, config.style.maxRatio)
        val minEdge = minOf(photoWidth, photoHeight)
        val side: Int
        val top: Int
        val bottom: Int
        when (config.style) {
            FrameStyle.Classic -> {
                side = 0
                top = 0
                bottom = (photoWidth * ratio).roundToInt().coerceAtLeast(1)
            }
            FrameStyle.Gallery -> {
                side = (photoWidth * ratio * 0.45f).roundToInt().coerceAtLeast(1)
                top = side
                bottom = (photoWidth * ratio * 1.15f).roundToInt().coerceAtLeast(side + 1)
            }
            FrameStyle.Polaroid -> {
                side = (photoWidth * ratio * 0.30f).roundToInt().coerceAtLeast(1)
                top = side
                bottom = (photoWidth * ratio * 1.85f).roundToInt().coerceAtLeast(side * 2)
            }
            FrameStyle.Minimal -> {
                val inset = (minEdge * ratio).roundToInt().coerceAtLeast(1)
                side = inset
                top = inset
                bottom = inset
            }
            FrameStyle.Atmosphere -> {
                side = (photoWidth * ratio * 0.56f).roundToInt().coerceAtLeast(1)
                top = side
                bottom = (photoWidth * ratio * 1.48f).roundToInt().coerceAtLeast(side + 1)
            }
        }
        val textScale = config.textScale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)
        val referenceRatio = config.style.suggestedRatio
        val referenceBottom = when (config.style) {
            FrameStyle.Classic -> photoWidth * referenceRatio
            FrameStyle.Gallery -> photoWidth * referenceRatio * 1.15f
            FrameStyle.Polaroid -> photoWidth * referenceRatio * 1.85f
            FrameStyle.Minimal -> minEdge * referenceRatio
            FrameStyle.Atmosphere -> photoWidth * referenceRatio * 1.48f
        }
        val primary = when (config.style) {
            FrameStyle.Classic -> referenceBottom * 0.27f
            FrameStyle.Gallery -> referenceBottom * 0.20f
            FrameStyle.Polaroid -> referenceBottom * 0.15f
            FrameStyle.Minimal -> 0f
            FrameStyle.Atmosphere -> referenceBottom * 0.165f
        } * textScale
        val padding = when (config.style) {
            FrameStyle.Classic -> bottom * 0.32f
            FrameStyle.Gallery -> side * 0.55f
            FrameStyle.Polaroid -> side * 0.45f
            FrameStyle.Minimal -> side.toFloat()
            FrameStyle.Atmosphere -> side * 0.85f
        }.coerceAtLeast(8f)
        val cornerRadius = when (config.style) {
            FrameStyle.Atmosphere -> (minEdge * 0.018f).coerceAtLeast(4f)
            else -> 0f
        }
        return FrameMetrics(
            photoWidth = photoWidth,
            photoHeight = photoHeight,
            canvasWidth = photoWidth + side * 2,
            canvasHeight = photoHeight + top + bottom,
            photoLeft = side,
            photoTop = top,
            bandTop = photoHeight + top,
            bandHeight = bottom,
            primaryTextSize = primary,
            secondaryTextSize = primary * 0.72f,
            horizontalPadding = padding,
            photoCornerRadius = cornerRadius,
        )
    }
}
