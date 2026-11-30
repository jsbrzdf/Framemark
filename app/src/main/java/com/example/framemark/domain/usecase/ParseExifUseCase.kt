package com.example.framemark.domain.usecase

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.framemark.domain.model.ExifFormatter
import com.example.framemark.domain.model.PhotoExifData
import java.io.IOException

class ParseExifUseCase(
    context: Context,
) {
    private val appContext = context.applicationContext

    operator fun invoke(uri: Uri): PhotoExifData {
        try {
            if (uri.scheme == "file") {
                val path = uri.path ?: error("无法打开照片")
                return read(ExifInterface(path))
            }
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: error("无法打开照片")
            return stream.use { input -> read(ExifInterface(input)) }
        } catch (error: IllegalStateException) {
            throw error
        } catch (error: SecurityException) {
            throw IllegalStateException("没有读取这张照片的权限", error)
        } catch (error: IOException) {
            throw IllegalStateException("无法读取 EXIF", error)
        }
    }

    private fun read(exif: ExifInterface): PhotoExifData {
        val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, Double.NaN)
        val focal35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
        val aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, Double.NaN)
        val shutter = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, Double.NaN)
        val iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0)
            .takeIf { it > 0 }
            ?: legacyIso(exif)
        val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        val latLong = exif.latLong?.takeIf { coords ->
            coords.size == 2 &&
                coords[0].isFinite() &&
                coords[1].isFinite() &&
                !(coords[0] == 0.0 && coords[1] == 0.0)
        }
        return PhotoExifData(
            make = exif.getAttribute(ExifInterface.TAG_MAKE).clean(),
            model = exif.getAttribute(ExifInterface.TAG_MODEL).clean(),
            lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL).clean()
                ?: exif.getAttribute(ExifInterface.TAG_LENS_MAKE).clean(),
            focalLength = ExifFormatter.focal(focal),
            focalLength35mm = if (focal35 > 0) ExifFormatter.focal(focal35.toDouble()) else null,
            aperture = ExifFormatter.aperture(aperture),
            shutterSpeed = ExifFormatter.shutter(shutter),
            iso = ExifFormatter.iso(iso),
            capturedAt = ExifFormatter.captureDate(rawDate),
            capturedAtRaw = rawDate.clean(),
            latitude = latLong?.get(0),
            longitude = latLong?.get(1),
        )
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    @Suppress("DEPRECATION")
    private fun legacyIso(exif: ExifInterface): Int {
        return exif.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, 0)
    }
}
