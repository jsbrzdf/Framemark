package com.example.framemark.ui.editor.components

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.framemark.domain.model.FrameLayout
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import com.example.framemark.domain.usecase.BackdropBlur
import com.example.framemark.domain.usecase.WatermarkPainter

@Composable
fun WatermarkPreview(
    uri: Uri,
    imageWidth: Int,
    imageHeight: Int,
    exif: PhotoExifData,
    config: WatermarkConfig,
    backdropBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
) {
    val metrics = remember(imageWidth, imageHeight, config) {
        FrameLayout.measure(imageWidth, imageHeight, config)
    }
    val aspect = metrics.canvasWidth.toFloat() / metrics.canvasHeight.toFloat()
    val isAtmosphere = config.style == FrameStyle.Atmosphere
    Box(
        modifier = modifier
            .aspectRatio(aspect)
            .background(Color(config.palette.background)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (isAtmosphere && backdropBitmap != null && !backdropBitmap.isRecycled) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                ) {
                    val scale = size.width / metrics.canvasWidth.toFloat()
                    val native = drawContext.canvas.nativeCanvas
                    native.save()
                    native.scale(scale, scale)
                    BackdropBlur.drawBackdrop(
                        canvas = native,
                        blurred = backdropBitmap,
                        canvasWidth = metrics.canvasWidth,
                        canvasHeight = metrics.canvasHeight,
                        palette = config.palette,
                    )
                    native.restore()
                }
            }
            val photoWidth = maxWidth * (metrics.photoWidth.toFloat() / metrics.canvasWidth)
            val photoHeight = maxHeight * (metrics.photoHeight.toFloat() / metrics.canvasHeight)
            val photoX = maxWidth * (metrics.photoLeft.toFloat() / metrics.canvasWidth)
            val photoY = maxHeight * (metrics.photoTop.toFloat() / metrics.canvasHeight)
            val cornerDp = if (metrics.photoCornerRadius > 0f) {
                maxWidth * (metrics.photoCornerRadius / metrics.canvasWidth)
            } else {
                0.dp
            }
            val photoShape = if (isAtmosphere && cornerDp > 0.dp) {
                RoundedCornerShape(cornerDp)
            } else {
                RectangleShape
            }
            val photoModifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = photoX, y = photoY)
                .size(photoWidth, photoHeight)
                .then(
                    if (isAtmosphere) {
                        Modifier
                            .shadow(
                                elevation = 12.dp,
                                shape = photoShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.55f),
                                spotColor = Color.Black.copy(alpha = 0.65f),
                            )
                            .clip(photoShape)
                            .background(Color(0xFF1C1C1C))
                            .border(
                                width = 0.5.dp,
                                color = Color(BackdropBlur.photoRimColor(config.palette)),
                                shape = photoShape,
                            )
                    } else {
                        Modifier.background(Color(0xFF1C1C1C))
                    },
                )
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(uri.toPreviewModel())
                    .crossfade(180)
                    .build(),
                contentDescription = "照片预览",
                contentScale = ContentScale.Crop,
                modifier = photoModifier,
            )
            if (config.style.showsMetadata) {
                Canvas(Modifier.fillMaxSize()) {
                    val scale = size.width / metrics.canvasWidth.toFloat()
                    val native = drawContext.canvas.nativeCanvas
                    native.save()
                    native.scale(scale, scale)
                    WatermarkPainter.draw(native, metrics, exif, config)
                    native.restore()
                }
            }
        }
    }
}

private fun Uri.toPreviewModel(): Any {
    if (scheme == "file") {
        path?.let { return File(it) }
    }
    return this
}
