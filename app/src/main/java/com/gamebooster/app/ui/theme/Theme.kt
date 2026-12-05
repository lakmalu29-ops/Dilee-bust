package com.gamebooster.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B0F19)
val CardDark = Color(0xFF141B2D)
val CardBorder = Color(0xFF232E47)
val NeonCyan = Color(0xFF00E5FF)
val NeonEmerald = Color(0xFF10B981)
val NeonAmber = Color(0xFFF59E0B)
val NeonRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val GamingColorScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonEmerald,
    tertiary = NeonAmber,
    background = BgDark,
    surface = CardDark,
    onPrimary = BgDark,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun GameBoosterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GamingColorScheme,
        content = content
    )
}
