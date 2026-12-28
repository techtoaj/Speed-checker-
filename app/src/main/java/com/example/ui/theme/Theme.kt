package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

@Immutable
data class PulseSemanticColors(
    val download: Color,
    val upload: Color,
    val ping: Color,
    val excellent: Color,
    val good: Color,
    val fair: Color,
    val weak: Color,
    val indigo: Color,
    val cardBorder: Color,
    val gaugeTrack: Color,
    val bgTopGlow: Color,
    val bgBottomGlow: Color,
)

private val DarkPulseColors = PulseSemanticColors(
    download = CyanPulse,
    upload = MintSignal,
    ping = AmberVolt,
    excellent = MintSignal,
    good = CyanPulse,
    fair = AmberVolt,
    weak = CoralAlert,
    indigo = IndigoAccent,
    cardBorder = ObsidianOutline,
    gaugeTrack = Color(0xFF1A2538),
    bgTopGlow = Color(0xFF0E2538),
    bgBottomGlow = Color(0xFF0A1F1D),
)

private val LightPulseColors = PulseSemanticColors(
    download = CyanDeep,
    upload = MintDeep,
    ping = AmberDeep,
    excellent = MintDeep,
    good = CyanDeep,
    fair = AmberDeep,
    weak = CoralDeep,
    indigo = IndigoDeep,
    cardBorder = AlabasterOutline,
    gaugeTrack = Color(0xFFDBE4EF),
    bgTopGlow = Color(0xFFD9EEFC),
    bgBottomGlow = Color(0xFFD8F3E8),
)

val LocalPulseColors = staticCompositionLocalOf { DarkPulseColors }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = Color(0xFF052028),
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFFA5F3FC),
    secondary = MintSignal,
    onSecondary = Color(0xFF05291E),
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AmberVolt,
    onTertiary = Color(0xFF2B1C04),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = CoralAlert,
    onError = Color(0xFF380814),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFECDD3),
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF263348),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF075985),
    secondary = MintDeep,
    onSecondary = Color.White,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = AmberDeep,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF92400E),
    error = CoralDeep,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF9F1239),
    background = AlabasterBg,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterSurfaceContainer,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AlabasterBg,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceHigh,
    surfaceContainerHighest = Color(0xFFCFDBE9),
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
)

val PulseShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun PulseNetTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val pulseColors = if (darkTheme) DarkPulseColors else LightPulseColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalPulseColors provides pulseColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseTypography,
            shapes = PulseShapes,
            content = content,
        )
    }
}
