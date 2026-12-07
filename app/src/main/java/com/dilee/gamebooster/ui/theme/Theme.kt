package com.dilee.gamebooster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF070B14)
val CardDark = Color(0xFF111827)
val CardBorder = Color(0xFF1F2937)
val NeonCyan = Color(0xFF00E5FF)
val NeonEmerald = Color(0xFF10B981)
val NeonAmber = Color(0xFFF59E0B)
val NeonRed = Color(0xFFEF4444)
val NeonPurple = Color(0xFFA855F7)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val CyberScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonEmerald,
    tertiary = NeonPurple,
    background = BgDark,
    surface = CardDark,
    onPrimary = BgDark,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun DileeBoosterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CyberScheme, content = content)
}
