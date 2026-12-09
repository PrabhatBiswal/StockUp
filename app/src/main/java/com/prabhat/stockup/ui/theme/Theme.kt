package com.prabhat.stockup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// One fixed dark palette, the way exchange apps ship: no light variant and no wallpaper-based
// dynamic colour. On a price screen green and red carry meaning, so nothing else is colourful.
//
// Material slots double as market colours:
//   primary / error                   = last tick went up / down (flash and price text)
//   primaryContainer / errorContainer = 24h change is up / down (the pill behind white text)
//   tertiary                          = feed is not connected
//   surfaceVariant                    = neutral chips: the monogram, a pill with no data
private val MarketColors = darkColorScheme(
    primary = Color(0xFF3CCB8E),
    error = Color(0xFFFF6B7A),
    primaryContainer = Color(0xFF157F54),
    onPrimaryContainer = Color.White,
    errorContainer = Color(0xFFC7354A),
    onErrorContainer = Color.White,
    tertiary = Color(0xFFF5A524),
    background = Color(0xFF101418),
    surface = Color(0xFF101418),
    onBackground = Color(0xFFEDEFF2),
    onSurface = Color(0xFFEDEFF2),
    surfaceVariant = Color(0xFF1A2028),
    onSurfaceVariant = Color(0xFF8B94A1),
    outlineVariant = Color(0xFF1C222A),
)

@Composable
fun StockUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MarketColors, typography = Typography, content = content)
}
