package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ZhiLvExtendedColors(
    val hairline: Color,
    val surfaceSubtle: Color,
    val accent: Color,
    val accentContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val slate: Color,
    val slateContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val isDark: Boolean
)

val LocalZhiLvColors = staticCompositionLocalOf {
    ZhiLvExtendedColors(
        hairline = LightHairline,
        surfaceSubtle = LightSurfaceSubtle,
        accent = LightAccent,
        accentContainer = LightAccentContainer,
        amber = LightWarning,
        amberContainer = LightWarningContainer,
        slate = LightSecondary,
        slateContainer = LightSecondaryContainer,
        danger = LightDanger,
        dangerContainer = LightDangerContainer,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightAccent,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightSecondary,
    tertiary = LightWarning,
    onTertiary = Color.White,
    tertiaryContainer = LightWarningContainer,
    onTertiaryContainer = LightWarning,
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    outline = LightHairline,
    outlineVariant = LightSurfaceSubtle,
    error = LightDanger,
    onError = Color.White,
    errorContainer = LightDangerContainer,
    onErrorContainer = LightDanger
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color.White,
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = DarkAccent,
    secondary = DarkSecondary,
    onSecondary = Color.Black,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkSecondary,
    tertiary = DarkWarning,
    onTertiary = Color.Black,
    tertiaryContainer = DarkWarningContainer,
    onTertiaryContainer = DarkWarning,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkHairline,
    outlineVariant = DarkSurfaceSubtle,
    error = DarkDanger,
    onError = Color.Black,
    errorContainer = DarkDangerContainer,
    onErrorContainer = DarkDanger
)

private val LightExtended = ZhiLvExtendedColors(
    hairline = LightHairline,
    surfaceSubtle = LightSurfaceSubtle,
    accent = LightAccent,
    accentContainer = LightAccentContainer,
    amber = LightWarning,
    amberContainer = LightWarningContainer,
    slate = LightSecondary,
    slateContainer = LightSecondaryContainer,
    danger = LightDanger,
    dangerContainer = LightDangerContainer,
    isDark = false
)

private val DarkExtended = ZhiLvExtendedColors(
    hairline = DarkHairline,
    surfaceSubtle = DarkSurfaceSubtle,
    accent = DarkAccent,
    accentContainer = DarkAccentContainer,
    amber = DarkWarning,
    amberContainer = DarkWarningContainer,
    slate = DarkSecondary,
    slateContainer = DarkSecondaryContainer,
    danger = DarkDanger,
    dangerContainer = DarkDangerContainer,
    isDark = true
)

@Composable
fun ZhiLvTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalZhiLvColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZhiLvTypography,
            shapes = ZhiLvShapes,
            content = content
        )
    }
}

object ZhiLvThemeTokens {
    val colors: ZhiLvExtendedColors
        @Composable get() = LocalZhiLvColors.current
}
