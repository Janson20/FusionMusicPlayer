package com.fusionlab.fusionmusic.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 外壳层参数：是否启用背景图，以及用户设置里的顶栏 / 底栏不透明度。
 * 页面通过它决定半透明表面的叠加强度，避免把背景图当成可读性兜底。
 */
@Immutable
data class FusionChrome(
    val hasBackgroundImage: Boolean = false,
    val topBarAlpha: Float = 0.35f,
    val bottomBarAlpha: Float = 0.40f
)

val LocalFusionChrome = staticCompositionLocalOf { FusionChrome() }
val LocalFusionAccent = staticCompositionLocalOf { FusionPurple }

internal fun Color.withAlphaSafely(alpha: Float): Color {
    return copy(alpha = alpha.coerceIn(0f, 1f))
}
