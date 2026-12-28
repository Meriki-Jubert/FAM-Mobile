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
import com.example.data.preferences.ThemeMode

@Immutable
data class FamsSemanticColors(
    val isDark: Boolean,
    val appBackground: Color,
    val surface: Color,
    val frostedBar: Color,
    val subSurface: Color,
    val tabTrack: Color,
    val activePill: Color,
    val inputBackground: Color,
    val border: Color,
    val borderSubtle: Color,
    val inputBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val activeNavText: Color,
    val brandWordmark: Color,
    val successBg: Color,
    val successBorder: Color,
    val successText: Color,
    val successDot: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val warningText: Color,
    val warningDot: Color,
    val errorBg: Color,
    val errorBorder: Color,
    val errorText: Color,
    val unreadHighlight: Color,
)

private val LightSemanticColors = FamsSemanticColors(
    isDark = false,
    appBackground = Slate50,
    surface = Color.White,
    frostedBar = Color.White.copy(alpha = 0.94f),
    subSurface = Slate100,
    tabTrack = Slate100,
    activePill = Color.White,
    inputBackground = Color.White,
    border = Slate200,
    borderSubtle = Slate100,
    inputBorder = Slate300,
    textPrimary = Slate900,
    textSecondary = Slate600,
    textMuted = Slate500,
    activeNavText = FamsNavy,
    brandWordmark = FamsNavy,
    successBg = Emerald50,
    successBorder = Emerald200,
    successText = Emerald700,
    successDot = Emerald500,
    warningBg = Amber50,
    warningBorder = Amber200,
    warningText = Amber700,
    warningDot = Amber500,
    errorBg = Red50,
    errorBorder = Red200,
    errorText = Red700,
    unreadHighlight = Blue50.copy(alpha = 0.6f),
)

private val DarkSemanticColors = FamsSemanticColors(
    isDark = true,
    appBackground = DarkBg,
    surface = Slate900,
    frostedBar = Slate900.copy(alpha = 0.92f),
    subSurface = Slate800,
    tabTrack = Slate900,
    activePill = Slate800,
    inputBackground = Slate950,
    border = Slate800,
    borderSubtle = Slate800.copy(alpha = 0.6f),
    inputBorder = Slate700,
    textPrimary = Slate100,
    textSecondary = Slate400,
    textMuted = Slate400,
    activeNavText = FamsBlue400,
    brandWordmark = Slate100,
    successBg = Emerald950.copy(alpha = 0.55f),
    successBorder = Emerald900,
    successText = Emerald300,
    successDot = Emerald400,
    warningBg = Amber950.copy(alpha = 0.5f),
    warningBorder = Amber900,
    warningText = Amber200,
    warningDot = Amber400,
    errorBg = Red950.copy(alpha = 0.5f),
    errorBorder = Red900,
    errorText = Red300,
    unreadHighlight = Blue950.copy(alpha = 0.25f),
)

val LocalFamsColors = staticCompositionLocalOf { LightSemanticColors }

private val FamsLightColorScheme = lightColorScheme(
    primary = FamsNavy,
    onPrimary = Color.White,
    primaryContainer = Slate100,
    onPrimaryContainer = FamsNavy,
    secondary = Slate700,
    onSecondary = Color.White,
    secondaryContainer = Slate100,
    onSecondaryContainer = Slate900,
    background = Slate50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate200,
    outlineVariant = Slate100,
    error = Red600,
    onError = Color.White,
    errorContainer = Red50,
    onErrorContainer = Red800,
)

private val FamsDarkColorScheme = darkColorScheme(
    primary = FamsBlue500,
    onPrimary = Slate950,
    primaryContainer = Slate800,
    onPrimaryContainer = FamsBlue400,
    secondary = Slate300,
    onSecondary = Slate950,
    secondaryContainer = Slate800,
    onSecondaryContainer = Slate100,
    background = DarkBg,
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Slate800,
    outlineVariant = Slate700,
    error = Red600,
    onError = Color.White,
    errorContainer = Red950.copy(alpha = 0.5f),
    onErrorContainer = Red200,
)

object FamsTheme {
    val colors: FamsSemanticColors
        @Composable get() = LocalFamsColors.current
}

@Composable
fun FamsTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) FamsDarkColorScheme else FamsLightColorScheme
    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalFamsColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FamsTypography,
            shapes = FamsShapes,
            content = content,
        )
    }
}
