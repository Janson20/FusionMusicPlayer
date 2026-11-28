package com.fusionlab.fusionmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

/**
 * 背景图只负责氛围，内容可读性由 [FusionPageSurface] 和各层 surface 负责。
 * 不再用全屏黑色蒙版硬压一层，而是让主题的 background 参与叠色，
 * 浅色与深色主题都能保持同一套层级关系。
 */
@Composable
fun AppBackground(
    imagePath: String,
    opacity: Int,
    blurRadius: Int,
    scrim: Int
) {
    val hasImage = imagePath.isNotBlank() && File(imagePath).exists()
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (hasImage) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(blurRadius.coerceIn(0, 40).dp)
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