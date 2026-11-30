package com.example.framemark.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.usecase.BackdropBlur
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

private const val TAG = "FrameMark"

class ImageRepository(
    context: Context,
) {
    private val appContext = context.applicationContext

    /**
     * Copies a picker Uri into app cache. Xiaomi's gallery provider often
     * returns null from openInputStream, and the grant can be single-use.
     */
    fun cachePhoto(uri: Uri): Uri {
        if (uri.scheme == "file") return uri
        val directory = File(appContext.cacheDir, "edit").apply { mkdirs() }
        val destination = File(directory, "${UUID.randomUUID()}.photo")
        try {
            copyFromPicker(uri, destination)
        } catch (error: Throwable) {
            destination.delete()
            throw error
        }
        if (destination.length() <= 0L) {
            destination.delete()
            error("无法打开照片")
        }
        directory.listFiles()?.filter { it != destination }?.forEach { it.delete() }
        return Uri.fromFile(destination)
    }

    fun deleteIfCached(uri: Uri?) {
        if (uri?.scheme != "file") return
        val file = uri.path?.let(::File) ?: return
        val root = File(appContext.cacheDir, "edit").canonicalFile
        val target = runCatching { file.canonicalFile }.getOrNull() ?: return
        if (target.path.startsWith(root.path) && target.isFile) target.delete()
    }

    fun orientedSize(uri: Uri): Pair<Int, Int> = readImage(uri) { orientation, bounds ->
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("无法读取照片尺寸")
        if (swapsAxes(orientation)) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
    }

    fun createPreviewBackdrop(uri: Uri): Bitmap? = runCatching {
        readImage(uri) { orientation, bounds ->
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@readImage null
            val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxEdge / (sample * 2) >= 240) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return@readImage null
            val oriented = applyOrientation(decoded, orientation)
            try {
                BackdropBlur.createBlurredBackdrop(oriented)
            } finally {
                if (!oriented.isRecycled) oriented.recycle()
            }
        }
    }.getOrNull()

    fun decodeForExport(uri: Uri): Bitmap = readImage(uri) { orientation, bounds ->
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("无法读取照片尺寸")
        val sample = ExportSizing.sampleSize(
            width = bounds.outWidth,
            height = bounds.outHeight,
            maxPixels = ExportSizing.maxPixels(Runtime.getRuntime().maxMemory()),
        )
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: error("无法解码这张照片")
        applyOrientation(decoded, orientation)
    }

    fun saveJpeg(bitmap: Bitmap, exif: PhotoExifData): Uri {
        val resolver = appContext.contentResolver
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "FrameMark_$stamp.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FrameMark")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法写入相册")
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 96, stream)) {
                    error("无法编码照片")
                }
            } ?: error("无法写入相册")
            try {
                writeExif(uri, exif)
            } catch (_: Exception) {
                // Pixels are already in the gallery. Metadata is optional.
            }
            val published = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            if (resolver.update(uri, published, null, null) == 0) {
                error("无法写入相册")
            }
            return uri
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun writeExif(uri: Uri, data: PhotoExifData) {
        appContext.contentResolver.openFileDescriptor(uri, "rw")?.use { descriptor ->
            val exif = ExifInterface(descriptor.fileDescriptor)
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "FrameMark")
            exif.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString(),
            )
            data.make?.let { exif.setAttribute(ExifInterface.TAG_MAKE, it) }
            data.model?.let { exif.setAttribute(ExifInterface.TAG_MODEL, it) }
            data.lens?.let { exif.setAttribute(ExifInterface.TAG_LENS_MODEL, it) }
            data.capturedAtRaw?.let { raw ->
                exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, raw)
                exif.setAttribute(ExifInterface.TAG_DATETIME, raw)
            }
            exif.saveAttributes()
        }
    }

    private fun <T> readImage(uri: Uri, block: (orientation: Int, bounds: BitmapFactory.Options) -> T): T {
        try {
            val orientation = readOrientation(uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val stream = appContext.contentResolver.openInputStream(uri) ?: error("无法打开照片")
            // inJustDecodeBounds makes decodeStream return null after filling bounds.
            stream.use { BitmapFactory.decodeStream(it, null, bounds) }
            return block(orientation, bounds)
        } catch (error: IllegalStateException) {
            throw error
        } catch (error: SecurityException) {
            throw IllegalStateException("没有读取这张照片的权限", error)
        } catch (error: IOException) {
            throw IllegalStateException("无法读取照片", error)
        }
    }

    private fun readOrientation(uri: Uri): Int {
        return appContext.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented != bitmap) bitmap.recycle()
        return oriented
    }

    private fun copyFromPicker(uri: Uri, destination: File) {
        val failures = mutableListOf<Throwable>()
        val originalUri = resolveUnredactedMediaUri(uri)
        val attempts = buildList<() -> Boolean> {
            if (originalUri != null) {
                add { copyFileDescriptor(originalUri, destination) }
                add { copyInputStream(originalUri, destination) }
            }
            add { copyMiuiRawFile(uri, destination) }
            add { copyFileDescriptor(uri, destination) }
            add { copyInputStream(uri, destination) }
            add { copyTypedDescriptor(uri, destination) }
        }
        val copied = attempts.any { attempt ->
            try {
                destination.delete()
                attempt()
            } catch (error: Throwable) {
                destination.delete()
                failures += error
                false
            }
        }
        if (copied && destination.length() > 0L) return
        destination.delete()
        Log.e(TAG, "Unable to copy $uri", failures.firstOrNull())
        val denied = failures.filterIsInstance<SecurityException>().firstOrNull()
        if (denied != null) throw IllegalStateException("没有读取这张照片的权限", denied)
        error("无法打开照片")
    }

    /**
     * Android's Photo Picker (PickVisualMedia) zeroes out EXIF GPS tags by default.
     * When the user grants media + location metadata permissions, map the picked URI
     * back to its MediaStore entry and wrap with setRequireOriginal() to preserve GPS.
     */
    private fun resolveUnredactedMediaUri(uri: Uri): Uri? {
        if (!hasMediaLocationPermission()) return null
        val mediaUri = findMediaStoreUri(uri) ?: return null
        return runCatching { MediaStore.setRequireOriginal(mediaUri) }.getOrNull()
    }

    private fun hasMediaLocationPermission(): Boolean {
        val locationGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_MEDIA_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!locationGranted) return false
        val readPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(
            appContext,
            readPermission,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun findMediaStoreUri(uri: Uri): Uri? {
        if (uri.authority == MediaStore.AUTHORITY) {
            val segments = uri.pathSegments
            val mediaIndex = segments.indexOf("media")
            if (mediaIndex >= 0 && mediaIndex < segments.lastIndex) {
                val id = segments[mediaIndex + 1].toLongOrNull()
                if (id != null && verifyMediaIdExists(id)) {
                    return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                }
            }
        }
        runCatching { MediaStore.getMediaUri(appContext, uri) }.getOrNull()?.let { mapped ->
            if (mapped.authority == MediaStore.AUTHORITY && !mapped.path.orEmpty().contains("picker")) {
                return mapped
            }
        }
        val (displayName, size) = queryDisplayNameAndSize(uri) ?: return null
        return queryMediaStoreByNameAndSize(displayName, size)
    }

    private fun verifyMediaIdExists(id: Long): Boolean {
        val candidate = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
        return runCatching {
            appContext.contentResolver.query(
                candidate,
                arrayOf(MediaStore.Images.Media._ID),
                null,
                null,
                null,
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long>? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                if (name.isNullOrBlank()) null else name to size
            }
        }.getOrNull()
    }

    private fun queryMediaStoreByNameAndSize(displayName: String, size: Long): Uri? {
        val selection = if (size > 0L) {
            "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.SIZE} = ?"
        } else {
            "${MediaStore.Images.Media.DISPLAY_NAME} = ?"
        }
        val args = if (size > 0L) arrayOf(displayName, size.toString()) else arrayOf(displayName)
        return runCatching {
            appContext.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                selection,
                args,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val id = cursor.getLong(0)
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
        }.getOrNull()
    }

    private fun copyFileDescriptor(uri: Uri, destination: File): Boolean {
        val descriptor = appContext.contentResolver.openFileDescriptor(uri, "r") ?: return false
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input ->
            writeAll(input, destination, length = -1)
        }
        return destination.length() > 0L
    }

    private fun copyInputStream(uri: Uri, destination: File): Boolean {
        val input = appContext.contentResolver.openInputStream(uri) ?: return false
        input.use { writeAll(it, destination, length = -1) }
        return destination.length() > 0L
    }

    private fun copyTypedDescriptor(uri: Uri, destination: File): Boolean {
        val descriptor = appContext.contentResolver.openTypedAssetFileDescriptor(uri, "image/*", null)
            ?: return false
        descriptor.use { asset ->
            val input = FileInputStream(asset.fileDescriptor)
            if (asset.startOffset > 0) input.channel.position(asset.startOffset)
            writeAll(input, destination, asset.declaredLength)
        }
        return destination.length() > 0L
    }

    private fun copyMiuiRawFile(uri: Uri, destination: File): Boolean {
        if (uri.authority?.contains("miui.gallery") != true) return false
        val segments = uri.pathSegments
        val rawIndex = segments.indexOf("raw")
        if (rawIndex < 0 || rawIndex == segments.lastIndex) return false
        val path = segments.subList(rawIndex + 1, segments.size).joinToString("/")
        val normalized = if (path.startsWith("/")) path else "/$path"
        val source = File(normalized)
        if (!source.isFile) return false
        source.inputStream().use { writeAll(it, destination, length = -1) }
        return destination.length() > 0L
    }

    private fun writeAll(input: InputStream, destination: File, length: Long) {
        destination.outputStream().use { output ->
            val buffer = ByteArray(64 * 1024)
            var remaining = if (length >= 0) length else Long.MAX_VALUE
            while (remaining > 0L) {
                val read = input.read(buffer, 0, min(buffer.size.toLong(), remaining).toInt())
                if (read < 0) break
                output.write(buffer, 0, read)
                remaining -= read
            }
        }
    }

    private fun swapsAxes(orientation: Int): Boolean {
        return orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
    }
}
