package app.kvetinka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.kvetinka.ui.theme.KvetinkaColors as K

private val LightScheme = lightColorScheme(
    primary = K.SlovakBlue,
    onPrimary = K.White,
    primaryContainer = K.SlovakBlue,
    onPrimaryContainer = K.White,
    secondary = K.SlovakRed,
    onSecondary = K.White,
    background = K.LightBackground,
    onBackground = K.LightText,
    surface = K.LightBackground,
    onSurface = K.LightText,
    surfaceVariant = K.LightSurface,
    onSurfaceVariant = K.LightMuted,
    secondaryContainer = K.LightChip,
    onSecondaryContainer = K.SlovakBlue,
    outline = K.LightOutline,
    error = K.SlovakRed,
)

private val DarkScheme = darkColorScheme(
    primary = K.DarkPrimary,
    onPrimary = K.DarkBackground,
    primaryContainer = K.DarkButton,
    onPrimaryContainer = K.White,
    secondary = K.DarkRed,
    onSecondary = K.DarkBackground,
    background = K.DarkBackground,
    onBackground = K.DarkText,
    surface = K.DarkBackground,
    onSurface = K.DarkText,
    surfaceVariant = K.DarkSurface,
    onSurfaceVariant = K.DarkMuted,
    secondaryContainer = K.DarkSurface,
    onSecondaryContainer = K.DarkPrimary,
    outline = K.DarkOutline,
    error = K.DarkRed,
)

/** Colours for "My tweak" content, so personal changes always stand out from the original recipe. */
@Immutable
data class TweakColors(val text: Color, val background: Color, val border: Color)

val LocalTweakColors = staticCompositionLocalOf {
    TweakColors(K.SlovakRed, K.LightTweakBg, K.SlovakRed)
}

/** True when the app is currently drawn dark (follows the in-app setting, not only the phone). */
val LocalIsDark = staticCompositionLocalOf { false }

@Composable
fun KvetinkaTheme(
    darkTheme: Boolean = when (ThemePrefs.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit,
) {
    val tweak = if (darkTheme) TweakColors(K.DarkRed, K.DarkTweakBg, K.DarkRed)
    else TweakColors(K.SlovakRed, K.LightTweakBg, K.SlovakRed)
    androidx.compose.runtime.CompositionLocalProvider(LocalTweakColors provides tweak, LocalIsDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = KvetinkaTypography,
            content = content,
        )
    }
}
