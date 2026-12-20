package com.fusionlab.fusionmusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

@Composable
fun FusionTheme(
    accent: Color = FusionPurple,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = remember(accent, darkTheme) { fusionColorScheme(accent, darkTheme) }
    CompositionLocalProvider(LocalFusionAccent provides accent) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = FusionTypography,
            shapes = FusionShapes,
            content = content
        )
    }
}
