package com.prabhat.stockup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Two fixed palettes instead of wallpaper-based dynamic colour: on a price screen green and
// red carry meaning, so nothing else is allowed to be colourful.
//
// Material slots double as market colours:
//   primary / error                   = last tick went up / down (flash and price text)
//   primaryContainer / errorContainer = 24h change is up / down (a soft tint behind text in
//                                       the matching colour, lighter than a solid block)
//   tertiary                          = feed is not connected
//   surfaceVariant                    = neutral chips: the monogram, a pill with no data
private val DarkColors = darkColorScheme(
    primary = Color(0xFF3CCB8E),
    error = Color(0xFFFF6B7A),
    primaryContainer = Color(0xFF17312B),
    onPrimaryContainer = Color(0xFF3CCB8E),
    errorContainer = Color(0xFF362228),
    onErrorContainer = Color(0xFFFF6B7A),
    tertiary = Color(0xFFF5A524),
    background = Color(0xFF101418),
    surface = Color(0xFF101418),
    onBackground = Color(0xFFEDEFF2),
    onSurface = Color(0xFFEDEFF2),
    surfaceVariant = Color(0xFF1A2028),
    onSurfaceVariant = Color(0xFF8B94A1),
    outlineVariant = Color(0xFF1C222A),
)

// The tick colours are darker here so that a price is still readable on white while it is
// tinted.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A4B),
    error = Color(0xFFC62B3A),
    primaryContainer = Color(0xFFE2EFE9),
    onPrimaryContainer = Color(0xFF0B7A4B),
    errorContainer = Color(0xFFF8E6E7),
    onErrorContainer = Color(0xFFC62B3A),
    tertiary = Color(0xFFB45309),
    background = Color.White,
    surface = Color.White,
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F4),
    onSurfaceVariant = Color(0xFF5F6B7A),
    outlineVariant = Color(0xFFE6E9ED),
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
