package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

@Immutable
data class ExtendedColors(
    val cardSurface: Color,
    val cardBorder: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val primaryFixed: Color,
    val onPrimaryFixed: Color,
    val secondaryFixed: Color,
    val onSecondaryFixed: Color,
    val tertiaryFixed: Color,
    val onTertiaryFixed: Color,
    val cyanAccent: Color,
    val purpleAccent: Color,
    val heroGradientStart: Color,
    val heroGradientMid: Color,
    val heroGradientEnd: Color,
    val navBarBackground: Color,
    val isDark: Boolean,
    val isOled: Boolean
)

val LocalExtendedColors = staticCompositionLocalOf {
    LightExtendedColors
}

private val LightExtendedColors = ExtendedColors(
    cardSurface = LightSurfaceContainerLowest,
    cardBorder = Color(0x14004AC6),
    surfaceLow = LightSurfaceContainerLow,
    surfaceHigh = LightSurfaceContainerHigh,
    primaryFixed = LightPrimaryFixed,
    onPrimaryFixed = LightOnPrimaryFixed,
    secondaryFixed = LightSecondaryFixed,
    onSecondaryFixed = LightOnSecondaryFixed,
    tertiaryFixed = LightTertiaryFixed,
    onTertiaryFixed = LightOnTertiaryFixed,
    cyanAccent = LightPrimaryContainer,
    purpleAccent = Color(0xFF7C3AED),
    heroGradientStart = LightHeroGradientStart,
    heroGradientMid = LightHeroGradientMid,
    heroGradientEnd = LightHeroGradientEnd,
    navBarBackground = Color(0xF2FAF8FF),
    isDark = false,
    isOled = false
)

private val DarkSlateExtendedColors = ExtendedColors(
    cardSurface = DarkSurfaceCard,
    cardBorder = Color(0xCC334155),
    surfaceLow = Color(0xFF0F172A),
    surfaceHigh = DarkSurfaceCardHigh,
    primaryFixed = Color(0xFF172554),
    onPrimaryFixed = Color(0xFF93C5FD),
    secondaryFixed = Color(0xFF064E3B),
    onSecondaryFixed = Color(0xFF6EE7B7),
    tertiaryFixed = Color(0xFF451A03),
    onTertiaryFixed = Color(0xFFFCD34D),
    cyanAccent = DarkCyanAccent,
    purpleAccent = DarkPurpleAccent,
    heroGradientStart = DarkHeroGradientStart,
    heroGradientMid = DarkHeroGradientMid,
    heroGradientEnd = DarkHeroGradientEnd,
    navBarBackground = Color(0xF20F172A),
    isDark = true,
    isOled = false
)

private val OledExtendedColors = ExtendedColors(
    cardSurface = OledSurfaceCard,
    cardBorder = Color(0xCC1E293B),
    surfaceLow = OledSurfaceCardLow,
    surfaceHigh = OledSurfaceCardHigh,
    primaryFixed = Color(0xFF172554),
    onPrimaryFixed = Color(0xFF93C5FD),
    secondaryFixed = Color(0xFF052E16),
    onSecondaryFixed = Color(0xFF6EE7B7),
    tertiaryFixed = Color(0xFF451A03),
    onTertiaryFixed = Color(0xFFFCD34D),
    cyanAccent = DarkCyanAccent,
    purpleAccent = DarkPurpleAccent,
    heroGradientStart = DarkHeroGradientStart,
    heroGradientMid = DarkHeroGradientMid,
    heroGradientEnd = DarkHeroGradientEnd,
    navBarBackground = Color(0xFA000000),
    isDark = true,
    isOled = true
)

private val SpeakMateLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceTint = LightSurfaceTint
)

private val SpeakMateDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceCardHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = DarkSurfaceCard,
    surfaceContainerLow = Color(0xFF0F172A),
    surfaceContainer = DarkSurfaceCardHigh,
    surfaceContainerHigh = DarkSurfaceCardElevated,
    surfaceContainerHighest = Color(0xFF334155),
    surfaceTint = DarkPrimary
)

private val SpeakMateOledColorScheme = SpeakMateDarkColorScheme.copy(
    background = OledBackground,
    surface = OledBackground,
    surfaceContainerLowest = OledSurfaceCard,
    surfaceContainerLow = OledSurfaceCardLow,
    surfaceContainer = OledSurfaceCardHigh,
    surfaceContainerHigh = Color(0xFF1E293B),
    outlineVariant = OledOutlineVariant
)

object SpeakMateThemeExtras {
    val colors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}

@Composable
fun SpeakMateTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> SpeakMateLightColorScheme
        ThemeMode.DARK -> SpeakMateDarkColorScheme
        ThemeMode.OLED -> SpeakMateOledColorScheme
    }
    val extendedColors = when (themeMode) {
        ThemeMode.LIGHT -> LightExtendedColors
        ThemeMode.DARK -> DarkSlateExtendedColors
        ThemeMode.OLED -> OledExtendedColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(themeMode) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = themeMode == ThemeMode.LIGHT
                controller.isAppearanceLightNavigationBars = themeMode == ThemeMode.LIGHT
            }
        }
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SpeakMateTypography,
            content = content
        )
    }
}
