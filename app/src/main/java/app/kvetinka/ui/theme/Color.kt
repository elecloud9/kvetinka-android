package app.kvetinka.ui.theme

import androidx.compose.ui.graphics.Color

// Palette from the Slovak flag (white, blue #0B4EA2, red #EE1C25), as used in the Figma wireframes.
object KvetinkaColors {
    val SlovakBlue = Color(0xFF0B4EA2)
    val SlovakRed = Color(0xFFEE1C25)
    val White = Color(0xFFFFFFFF)

    // Light
    val LightBackground = White
    val LightSurface = Color(0xFFF4F6FA)
    val LightChip = Color(0xFFEDF3FC)
    val LightOutline = Color(0xFFD8E1EE)
    val LightText = Color(0xFF111827)
    val LightMuted = Color(0xFF5B6473)
    val LightTweakBg = Color(0xFFFFF1F2)

    // Dark
    val DarkBackground = Color(0xFF0D131F)
    val DarkSurface = Color(0xFF162033)
    val DarkOutline = Color(0xFF2C3B52)
    // Lightened for reading on navy: 8.5:1 on the background (WCAG AAA for body text).
    val DarkPrimary = Color(0xFF7FB0FF)
    val DarkButton = Color(0xFF3A78D6)
    val DarkText = Color(0xFFF3F5F9)
    val DarkMuted = Color(0xFFB4BDCB)
    // Softer red for tweaks on navy: 8.2:1 contrast.
    val DarkRed = Color(0xFFFF8A8F)
    val DarkTweakBg = Color(0xFF2D1A28)
}
