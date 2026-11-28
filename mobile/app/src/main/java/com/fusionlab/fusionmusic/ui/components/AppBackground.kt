package com.fusionlab.fusionmusic.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 背景图只负责氛围。模糊在 IO 线程做一次并缓存成小位图，界面层不再对
 * 全屏图片使用 Modifier.blur —— 后者会在列表滚动时每帧参与合成，低端机
 * 容易掉帧。
 */
@Composable
fun AppBackground(
    imagePath: String,
    opacity: Int,
    blurRadius: Int,
    scrim: Int
) {
    val hasImage = imagePath.isNotBlank() && File(imagePath).exists()
    val imageStamp = if (hasImage) File(imagePath).lastModified() else 0L
    val blurPx = with(LocalDensity.current) {
        blurRadius.coerceIn(0, 40).dp.toPx()
    }
    val backdrop by produceState<Bitmap?>(initialValue = null, imagePath, imageStamp, blurPx) {
        value = if (!hasImage) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { loadBlurred(imagePath, blurPx) }.getOrNull()
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (backdrop != null) {
            Image(
                bitmap = backdrop!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha((opacity.coerceIn(0, 100) / 100f))
            )
            if (scrim > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            MaterialTheme.colorScheme.scrim.copy(
                                alpha = (scrim.coerceIn(0, 100) / 100f) * 0.52f
                            )
                        )
                )
            }
        }
    }
}

private const val TARGET_MAX_EDGE = 420
private const val MAX_BLUR_RADIUS = 36

private fun loadBlurred(path: String, blurPx: Float): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > TARGET_MAX_EDGE) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val raw = BitmapFactory.decodeFile(path, options) ?: return null
    val decoded = applyExifOrientation(raw, path)
    val scale = minOf(1f, TARGET_MAX_EDGE.toFloat() / max(decoded.width, decoded.height))
    val targetWidth = (decoded.width * scale).roundToInt().coerceAtLeast(1)
    val targetHeight = (decoded.height * scale).roundToInt().coerceAtLeast(1)
    val scaled = if (decoded.width == targetWidth && decoded.height == targetHeight) {
        decoded
    } else {
        Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    val radius = (blurPx * scale / 2f).roundToInt().coerceIn(0, MAX_BLUR_RADIUS)
    if (radius <= 0) return scaled

    var current = scaled
    repeat(2) {
        current = boxBlur(current, radius)
    }
    return current
}

private fun applyExifOrientation(source: Bitmap, path: String): Bitmap {
    val orientation = try {
        ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return source
    }
    return try {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).also {
            if (it !== source) source.recycle()
        }
    } catch (_: Exception) {
        source
    }
}

private fun boxBlur(source: Bitmap, radius: Int): Bitmap {
    if (radius <= 0) return source
    val width = source.width
    val height = source.height
    if (width <= 1 || height <= 1) return source

    val input = IntArray(width * height)
    source.getPixels(input, 0, width, 0, 0, width, height)
    val horizontal = IntArray(input.size)
    val output = IntArray(input.size)

    blurHorizontal(input, horizontal, width, height, radius)
    blurVertical(horizontal, output, width, height, radius)

    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    result.setPixels(output, 0, width, 0, 0, width, height)
    source.recycle()
    return result
}

private fun blurHorizontal(input: IntArray, output: IntArray, width: Int, height: Int, radius: Int) {
    val diameter = radius * 2 + 1
    for (y in 0 until height) {
        val row = y * width
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = input[row + offset.coerceIn(0, width - 1)]
            alpha += color ushr 24 and 0xFF
            red += color ushr 16 and 0xFF
            green += color ushr 8 and 0xFF
            blue += color and 0xFF
        }
        for (x in 0 until width) {
            output[row + x] = (alpha / diameter shl 24) or
                (red / diameter shl 16) or
                (green / diameter shl 8) or
                (blue / diameter)
            val remove = input[row + (x - radius).coerceIn(0, width - 1)]
            val add = input[row + (x + radius + 1).coerceIn(0, width - 1)]
            alpha += (add ushr 24 and 0xFF) - (remove ushr 24 and 0xFF)
            red += (add ushr 16 and 0xFF) - (remove ushr 16 and 0xFF)
            green += (add ushr 8 and 0xFF) - (remove ushr 8 and 0xFF)
            blue += (add and 0xFF) - (remove and 0xFF)
        }
    }
}

private fun blurVertical(input: IntArray, output: IntArray, width: Int, height: Int, radius: Int) {
    val diameter = radius * 2 + 1
    for (x in 0 until width) {
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = input[offset.coerceIn(0, height - 1) * width + x]
            alpha += color ushr 24 and 0xFF
            red += color ushr 16 and 0xFF
            green += color ushr 8 and 0xFF
            blue += color and 0xFF
        }
        for (y in 0 until height) {
            output[y * width + x] = (alpha / diameter shl 24) or
                (red / diameter shl 16) or
                (green / diameter shl 8) or
                (blue / diameter)
            val remove = input[(y - radius).coerceIn(0, height - 1) * width + x]
            val add = input[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            alpha += (add ushr 24 and 0xFF) - (remove ushr 24 and 0xFF)
            red += (add ushr 16 and 0xFF) - (remove ushr 16 and 0xFF)
            green += (add ushr 8 and 0xFF) - (remove ushr 8 and 0xFF)
            blue += (add and 0xFF) - (remove and 0xFF)
        }
    }
}
