package com.example.framemark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.framemark.domain.model.BrandLogoSelection
import com.example.framemark.domain.model.FramePalette
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import com.example.framemark.domain.usecase.RenderWatermarkUseCase
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrandLogoRenderInstrumentedTest {
    @Test
    fun rendersLumixSamsungAndXiaomiLogosAcrossStylesAndPalettes() {
        val renderer = RenderWatermarkUseCase()
        val photo = createSamplePhoto(1200, 800)

        val lumixExif = PhotoExifData(
            make = "Panasonic",
            model = "DC-S5M2",
            lens = "LUMIX S 50/F1.8",
            focalLength = "50mm",
            focalLength35mm = "50mm",
            aperture = "f/1.8",
            shutterSpeed = "1/250s",
            iso = "ISO 100",
            capturedAt = "2026.11.29",
        )
        val samsungExif = PhotoExifData(
            make = "samsung",
            model = "SM-S9280",
            focalLength = "6.3mm",
            focalLength35mm = "23mm",
            aperture = "f/1.7",
            shutterSpeed = "1/120s",
            iso = "ISO 50",
            capturedAt = "2026.11.29",
        )
        val xiaomiExif = PhotoExifData(
            make = "Xiaomi",
            model = "Xiaomi 14 Ultra",
            focalLength = "8.7mm",
            focalLength35mm = "23mm",
            aperture = "f/1.6",
            shutterSpeed = "1/500s",
            iso = "ISO 50",
            capturedAt = "2026.11.29",
        )

        val samples = listOf(
            renderer.render(photo, lumixExif, WatermarkConfig(style = FrameStyle.Classic, palette = FramePalette.Porcelain)),
            renderer.render(photo, lumixExif, WatermarkConfig(style = FrameStyle.Gallery, palette = FramePalette.Ink)),
            renderer.render(photo, samsungExif, WatermarkConfig(style = FrameStyle.Classic, palette = FramePalette.Porcelain)),
            renderer.render(photo, samsungExif, WatermarkConfig(style = FrameStyle.Polaroid, palette = FramePalette.Ivory)),
            renderer.render(photo, xiaomiExif, WatermarkConfig(style = FrameStyle.Classic, palette = FramePalette.Porcelain)),
            renderer.render(photo, xiaomiExif, WatermarkConfig(style = FrameStyle.Gallery, palette = FramePalette.Ink)),
        )

        // Verify bottom band actually drew non-background pixels (logo + text)
        samples.forEachIndexed { idx, bmp ->
            val bg = bmp.getPixel(bmp.width - 2, bmp.height - 2)
            var nonBgCount = 0
            val startY = (bmp.height * 0.85f).toInt()
            for (y in startY until bmp.height step 2) {
                for (x in 0 until bmp.width step 2) {
                    if (bmp.getPixel(x, y) != bg) nonBgCount++
                }
            }
            assertTrue("Sample $idx bottom band should have drawn pixels", nonBgCount > 200)
        }

        // Verify manual override works even when EXIF has no make/model
        val manualOverride = renderer.render(
            photo,
            PhotoExifData.Empty,
            WatermarkConfig(
                style = FrameStyle.Classic,
                palette = FramePalette.Porcelain,
                showLogo = true,
                brandLogo = BrandLogoSelection.Lumix,
            ),
        )
        val bg = manualOverride.getPixel(2, manualOverride.height - 2)
        var soloPixels = 0
        for (y in 800 until manualOverride.height step 2) {
            for (x in 0 until manualOverride.width step 2) {
                if (manualOverride.getPixel(x, y) != bg) soloPixels++
            }
        }
        assertTrue("Solo LUMIX logo should render pixels", soloPixels > 100)

        manualOverride.recycle()
        samples.forEach { it.recycle() }
        photo.recycle()
    }

    private fun createSamplePhoto(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                Color.rgb(34, 48, 66), Color.rgb(186, 128, 92),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return bmp
    }
}
