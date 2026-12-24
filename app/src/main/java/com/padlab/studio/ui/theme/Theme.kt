package com.padlab.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PadColors {
    val BgDeep = Color(0xFF070A10)
    val BgSurface = Color(0xFF0E131E)
    val Card = Color(0xFF141B29)
    val CardElevated = Color(0xFF1B2436)
    val Border = Color(0xFF263248)
    val Cyan = Color(0xFF00D4FF)
    val Violet = Color(0xFF7C4DFF)
    val Emerald = Color(0xFF00E676)
    val Amber = Color(0xFFFFB300)
    val Red = Color(0xFFFF4057)
    val Pink = Color(0xFFFF4081)
    val TextPrimary = Color(0xFFF0F4FC)
    val TextSecondary = Color(0xFF8C9BB5)
    val TextMuted = Color(0xFF56637A)
}

private val DarkPalette = darkColorScheme(
    primary = PadColors.Cyan,
    secondary = PadColors.Violet,
    tertiary = PadColors.Emerald,
    background = PadColors.BgDeep,
    surface = PadColors.BgSurface,
    surfaceVariant = PadColors.Card,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = PadColors.TextPrimary,
    onSurface = PadColors.TextPrimary,
    onSurfaceVariant = PadColors.TextSecondary,
    error = PadColors.Red
)

@Composable
fun PadLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
