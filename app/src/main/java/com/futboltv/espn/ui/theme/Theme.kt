package com.futboltv.espn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ESPNDarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E676),
    onPrimary = Color(0xFF0C1017),
    secondary = Color(0xFF242E44),
    onSecondary = Color.White,
    tertiary = Color(0xFF00C853),
    background = Color(0xFF0C1017),
    onBackground = Color.White,
    surface = Color(0xFF131B2A),
    onSurface = Color.White
)

@Composable
fun ESPNTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ESPNDarkColorScheme,
        typography = Typography,
        content = content
    )
}
