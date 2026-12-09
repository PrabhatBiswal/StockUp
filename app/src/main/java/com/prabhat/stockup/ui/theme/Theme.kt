package com.prabhat.stockup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// A fixed palette instead of wallpaper-based dynamic colour: on a price screen green and red
// carry meaning, so nothing else is allowed to be colourful.
//
// Three slots double as market colours:
//   primary  = price went up, feed is live
//   error    = price went down
//   tertiary = feed is not connected
private val LightColors = lightColorScheme(
    primary = Color(0xFF0A6B3B),
    error = Color(0xFFD32F2F),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0E1116),
    onSurface = Color(0xFF0E1116),
    onSurfaceVariant = Color(0xFF5B6470),
    outlineVariant = Color(0xFFE6E8EB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF46C37B),
    error = Color(0xFFFF6B6B),
    tertiary = Color(0xFFF5A524),
    background = Color(0xFF0E1116),
    surface = Color(0xFF0E1116),
    onBackground = Color(0xFFE8EAED),
    onSurface = Color(0xFFE8EAED),
    onSurfaceVariant = Color(0xFF9AA3AE),
    outlineVariant = Color(0xFF1E242B),
)

@Composable
fun StockUpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
