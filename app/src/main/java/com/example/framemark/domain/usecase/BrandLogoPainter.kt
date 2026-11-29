package com.example.framemark.domain.usecase

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import com.example.framemark.domain.model.CameraBrand
import com.example.framemark.domain.model.FramePalette

/**
 * Pure vector renderer for supported camera and phone brand logos.
 * Uses native Android Paths directly on the Canvas so both screen previews
 * and full-resolution exports stay razor sharp at any scale.
 */
object BrandLogoPainter {
    internal enum class FillRole {
        Foreground,
        XiaomiOrange,
        White,
    }

    internal data class VectorLayer(
        val pathData: String,
        val fillRole: FillRole,
    )

    class LogoSpec internal constructor(
        val viewportLeft: Float,
        val viewportTop: Float,
        val viewportWidth: Float,
        val viewportHeight: Float,
        val isWordmark: Boolean,
        private val layers: List<VectorLayer>,
    ) {
        val aspectRatio: Float
            get() = viewportWidth / viewportHeight

        internal fun parseLayers(): List<ParsedLayer> {
            return layers.map { layer ->
                ParsedLayer(
                    path = PathParser.createPathFromPathData(layer.pathData),
                    fillRole = layer.fillRole,
                )
            }
        }
    }

    internal data class ParsedLayer(
        val path: Path,
        val fillRole: FillRole,
    )

    private const val XIAOMI_ORANGE = 0xFFFF6900.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    // Panasonic LUMIX geometric wordmark (viewport 0..220 x 0..48)
    private val lumixSpec = LogoSpec(
        viewportLeft = 0f,
        viewportTop = 0f,
        viewportWidth = 220f,
        viewportHeight = 48f,
        isWordmark = true,
        layers = listOf(
            VectorLayer(
                pathData = buildString {
                    // L
                    append("M0 0 H10 V38.5 H34 V48 H0 Z ")
                    // U
                    append("M42 0 H52 V30 C52 35.5 55.8 39 61 39 C66.2 39 70 35.5 70 30 V0 H80 V30 C80 41.2 72.2 48 61 48 C49.8 48 42 41.2 42 30 Z ")
                    // M
                    append("M91 0 H103.5 L117 33 L130.5 0 H143 V48 H133.5 V16.5 L120.5 48 H113.5 L100.5 16.5 V48 H91 Z ")
                    // I
                    append("M155 0 H165 V48 H155 Z ")
                    // X
                    append("M175 0 H186.5 L197.5 15.76 L208.5 0 H220 L203.25 24 L220 48 H208.5 L197.5 32.24 L186.5 48 H175 L191.75 24 Z")
                },
                fillRole = FillRole.Foreground,
            ),
        ),
    )

    // Official Samsung wordmark geometry (x: 0..24, y: 10.15..13.85)
    private val samsungSpec = LogoSpec(
        viewportLeft = 0f,
        viewportTop = 10.15f,
        viewportWidth = 24f,
        viewportHeight = 3.70f,
        isWordmark = true,
        layers = listOf(
            VectorLayer(
                pathData = buildString {
                    // S (first)
                    append("M1.582 12.734 a0.5 0.5 0 0 1 0.011 0.252 c-0.023 0.114 -0.103 0.229 -0.332 0.229 c-0.218 0 -0.344 -0.126 -0.344 -0.31 v-0.332 H0 v0.264 c0 0.768 0.607 0.997 1.25 0.997 c0.618 0 1.134 -0.218 1.214 -0.78 c0.046 -0.298 0.012 -0.492 0 -0.561 c-0.16 -0.722 -1.467 -0.929 -1.559 -1.33 a0.5 0.5 0 0 1 0 -0.183 c0.023 -0.115 0.104 -0.23 0.31 -0.23 c0.206 0 0.32 0.127 0.32 0.31 v0.206 h0.86 v-0.24 c0 -0.745 -0.676 -0.86 -1.157 -0.86 c-0.608 0 -1.112 0.206 -1.204 0.757 a1.04 1.04 0 0 0 0.012 0.458 c0.137 0.71 1.364 0.917 1.536 1.352 Z ")
                    // A
                    append("M3.667 10.28 l-0.641 3.428 h0.928 l0.47 -3.118 h0.023 l0.459 3.118 h0.916 l-0.63 -3.427 Z ")
                    // M
                    append("M8.848 10.28 l-0.424 2.614 h-0.023 l-0.424 -2.613 H6.58 l-0.069 3.427 h0.86 l0.023 -3.083 h0.011 l0.573 3.083 h0.871 l0.573 -3.083 h0.023 l0.023 3.083 h0.86 l-0.08 -3.427 Z ")
                    // S (second)
                    append("M12.734 12.734 c0.034 0.08 0.022 0.184 0.011 0.253 c-0.023 0.114 -0.103 0.229 -0.332 0.229 c-0.218 0 -0.344 -0.126 -0.344 -0.31 v-0.332 h-0.917 v0.264 c0 0.756 0.596 0.985 1.238 0.985 c0.619 0 1.123 -0.206 1.203 -0.779 c0.046 -0.298 0.012 -0.481 0 -0.562 c-0.137 -0.71 -1.433 -0.928 -1.524 -1.318 a0.5 0.5 0 0 1 0 -0.183 c0.023 -0.115 0.103 -0.23 0.31 -0.23 c0.194 0 0.32 0.127 0.32 0.31 v0.206 h0.848 v-0.24 c0 -0.745 -0.665 -0.86 -1.146 -0.86 c-0.607 0 -1.1 0.195 -1.192 0.757 c-0.023 0.149 -0.023 0.286 0.012 0.458 c0.137 0.71 1.34 0.905 1.513 1.352 Z ")
                    // U
                    append("M15.622 13.193 c0.24 0 0.31 -0.16 0.332 -0.252 c0.012 -0.035 0.012 -0.092 0.012 -0.126 V10.28 h0.87 v2.464 c0 0.069 0 0.195 -0.01 0.23 c-0.058 0.641 -0.562 0.847 -1.193 0.847 c-0.63 0 -1.134 -0.206 -1.192 -0.848 c0 -0.034 -0.011 -0.16 -0.011 -0.229 V10.28 h0.87 v2.533 c0 0.046 0 0.091 0.012 0.126 c0 0.091 0.07 0.252 0.31 0.252 Z ")
                    // N
                    append("M19.817 10.28 l0.046 2.694 h-0.023 l-0.78 -2.693 h-1.283 v3.392 h0.848 l-0.046 -2.785 h0.023 l0.836 2.785 h1.227 v-3.392 Z ")
                    // G
                    append("M22.774 13.159 c0.252 0 0.332 -0.16 0.355 -0.253 c0.011 -0.034 0.011 -0.091 0.011 -0.126 v-0.493 h-0.355 v-0.504 H24 v0.917 c0 0.069 0 0.115 -0.011 0.23 c-0.058 0.63 -0.597 0.847 -1.204 0.847 c-0.607 0 -1.146 -0.217 -1.203 -0.848 c-0.012 -0.114 -0.012 -0.16 -0.012 -0.229 v-1.444 c0 -0.057 0.012 -0.172 0.012 -0.23 c0.08 -0.641 0.596 -0.847 1.203 -0.847 c0.607 0 1.134 0.218 1.192 0.847 c0.011 0.092 0.011 0.16 0.011 0.23 v0.184 h-0.86 v-0.184 c0 -0.046 0 -0.092 -0.011 -0.126 c-0.023 -0.092 -0.103 -0.253 -0.343 -0.253 c-0.24 0 -0.32 0.161 -0.343 0.253 c-0.011 0.034 -0.011 0.08 -0.011 0.126 v1.524 c0 0.035 0 0.092 0.011 0.126 c0.023 0.093 0.103 0.253 0.343 0.253 Z")
                },
                fillRole = FillRole.Foreground,
            ),
        ),
    )

    // Official Xiaomi 2021 squircle + white "mi" emblem (viewport 0..24 x 0..24)
    private val xiaomiSpec = LogoSpec(
        viewportLeft = 0f,
        viewportTop = 0f,
        viewportWidth = 24f,
        viewportHeight = 24f,
        isWordmark = false,
        layers = listOf(
            VectorLayer(
                pathData = "M12 0 C8.016 0 4.756 0.255 2.493 2.516 C0.23 4.776 0 8.033 0 12.012 s0.23 7.235 2.494 9.497 C4.757 23.77 8.017 24 12 24 s7.243 -0.23 9.506 -2.491 S24 15.99 24 12.012 c0 -3.984 -0.233 -7.243 -2.502 -9.504 C19.234 0.252 15.978 0 12 0 Z",
                fillRole = FillRole.XiaomiOrange,
            ),
            VectorLayer(
                pathData = buildString {
                    // m outer arch
                    append("M4.906 7.405 h5.624 c1.47 0 3.007 0.068 3.764 0.827 c0.746 0.746 0.827 2.233 0.83 3.676 v4.54 a0.15 0.15 0 0 1 -0.152 0.147 h-1.947 a0.15 0.15 0 0 1 -0.152 -0.148 V11.83 c-0.002 -0.806 -0.048 -1.634 -0.464 -2.051 c-0.358 -0.36 -1.026 -0.441 -1.72 -0.458 H7.158 a0.15 0.15 0 0 0 -0.151 0.147 v6.98 a0.15 0.15 0 0 1 -0.152 0.148 H4.906 a0.15 0.15 0 0 1 -0.15 -0.148 V7.554 a0.15 0.15 0 0 1 0.15 -0.149 Z ")
                    // i stem
                    append("M17.037 7.405 h1.949 a0.15 0.15 0 0 1 0.15 0.15 v8.892 a0.15 0.15 0 0 1 -0.15 0.148 h-1.949 a0.15 0.15 0 0 1 -0.151 -0.148 V7.554 a0.15 0.15 0 0 1 0.151 -0.149 Z ")
                    // m inner stem
                    append("M8.92 10.948 h2.046 c0.083 0 0.15 0.066 0.15 0.147 v5.352 a0.15 0.15 0 0 1 -0.15 0.148 H8.92 a0.15 0.15 0 0 1 -0.152 -0.148 v-5.352 a0.15 0.15 0 0 1 0.152 -0.147 Z")
                },
                fillRole = FillRole.White,
            ),
        ),
    )

    private val threadLocalCache = object : ThreadLocal<MutableMap<CameraBrand, List<ParsedLayer>>>() {
        override fun initialValue(): MutableMap<CameraBrand, List<ParsedLayer>> = mutableMapOf()
    }

    fun specFor(brand: CameraBrand): LogoSpec = when (brand) {
        CameraBrand.Lumix -> lumixSpec
        CameraBrand.Samsung -> samsungSpec
        CameraBrand.Xiaomi -> xiaomiSpec
    }

    fun measure(
        brand: CameraBrand,
        targetHeight: Float,
        maxWidth: Float,
        maxHeight: Float,
    ): Pair<Float, Float> {
        val spec = specFor(brand)
        val aspect = spec.aspectRatio
        var height = targetHeight.coerceAtMost(maxHeight).coerceAtLeast(1f)
        var width = height * aspect
        if (width > maxWidth) {
            width = maxWidth.coerceAtLeast(1f)
            height = width / aspect
        }
        return width to height
    }

    fun draw(
        canvas: Canvas,
        brand: CameraBrand,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        palette: FramePalette,
    ) {
        val spec = specFor(brand)
        val cache = threadLocalCache.get()!!
        val layers = cache.getOrPut(brand) { spec.parseLayers() }

        val scaleX = width / spec.viewportWidth
        val scaleY = height / spec.viewportHeight
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scaleX, scaleY)
        canvas.translate(-spec.viewportLeft, -spec.viewportTop)
        layers.forEach { layer ->
            paint.color = when (layer.fillRole) {
                FillRole.Foreground -> palette.foreground
                FillRole.XiaomiOrange -> XIAOMI_ORANGE
                FillRole.White -> WHITE
            }
            canvas.drawPath(layer.path, paint)
        }
        canvas.restore()
    }
}
