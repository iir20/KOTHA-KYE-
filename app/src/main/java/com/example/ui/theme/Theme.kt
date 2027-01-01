package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AccentTheme

private fun primaryFor(accent: AccentTheme, dark: Boolean): Color = when (accent) {
    AccentTheme.TEAL -> if (dark) RiverTealDarkPrimary else RiverTealPrimary
    AccentTheme.CRIMSON -> if (dark) JamdaniCrimsonDark else JamdaniCrimson
    AccentTheme.AMBER -> if (dark) TerracottaGoldDark else TerracottaGold
}

private fun onPrimaryFor(accent: AccentTheme, dark: Boolean): Color = when {
    !dark -> Color.White
    accent == AccentTheme.TEAL -> Color(0xFF032D29)
    accent == AccentTheme.CRIMSON -> Color(0xFF3A0708)
    else -> Color(0xFF3D2400)
}

private fun buildDarkColors(accent: AccentTheme, highContrast: Boolean) = darkColorScheme(
    primary = primaryFor(accent, dark = true),
    onPrimary = onPrimaryFor(accent, dark = true),
    primaryContainer = when (accent) {
        AccentTheme.TEAL -> RiverTealDarkContainer
        AccentTheme.CRIMSON -> JamdaniCrimsonDarkContainer
        AccentTheme.AMBER -> TerracottaGoldDarkContainer
    },
    onPrimaryContainer = Color(0xFFEAF7F5),
    secondary = JamdaniCrimsonDark,
    onSecondary = Color(0xFF3A0708),
    secondaryContainer = JamdaniCrimsonDarkContainer,
    onSecondaryContainer = Color(0xFFFFD8D6),
    tertiary = TerracottaGoldDark,
    onTertiary = Color(0xFF3D2400),
    tertiaryContainer = TerracottaGoldDarkContainer,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = if (highContrast) Color(0xFF000000) else ObsidianBackground,
    onBackground = if (highContrast) Color.White else ObsidianInk,
    surface = if (highContrast) Color(0xFF050505) else ObsidianSurface,
    onSurface = if (highContrast) Color.White else ObsidianInk,
    surfaceVariant = ObsidianSurfaceWell,
    onSurfaceVariant = if (highContrast) Color(0xFFD6E2E0) else ObsidianInkMuted,
    surfaceContainerLowest = if (highContrast) Color.Black else ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceCard,
    surfaceContainerHigh = ObsidianSurfaceWell,
    surfaceContainerHighest = Color(0xFF2B3737),
    outline = if (highContrast) Color(0xFF7D9391) else ObsidianOutline,
    outlineVariant = if (highContrast) Color(0xFF495A59) else Color(0xFF253130),
    error = JamdaniCrimsonDark,
    onError = Color(0xFF3A0708)
)

private fun buildLightColors(accent: AccentTheme, highContrast: Boolean) = lightColorScheme(
    primary = primaryFor(accent, dark = false),
    onPrimary = Color.White,
    primaryContainer = when (accent) {
        AccentTheme.TEAL -> RiverTealContainer
        AccentTheme.CRIMSON -> JamdaniCrimsonContainer
        AccentTheme.AMBER -> TerracottaGoldContainer
    },
    onPrimaryContainer = Color(0xFF102421),
    secondary = JamdaniCrimson,
    onSecondary = Color.White,
    secondaryContainer = JamdaniCrimsonContainer,
    onSecondaryContainer = Color(0xFF410004),
    tertiary = TerracottaGold,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaGoldContainer,
    onTertiaryContainer = Color(0xFF351D00),
    background = if (highContrast) Color.White else ChalkBackground,
    onBackground = if (highContrast) Color.Black else ChalkInk,
    surface = if (highContrast) Color.White else ChalkSurface,
    onSurface = if (highContrast) Color.Black else ChalkInk,
    surfaceVariant = ChalkSurfaceWell,
    onSurfaceVariant = if (highContrast) Color(0xFF2A3634) else ChalkInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ChalkSurface,
    surfaceContainer = ChalkSurfaceCard,
    surfaceContainerHigh = ChalkSurfaceWell,
    surfaceContainerHighest = Color(0xFFE3DFD6),
    outline = if (highContrast) Color(0xFF4A5452) else ChalkOutline,
    outlineVariant = if (highContrast) Color(0xFF8C9491) else Color(0xFFE2DDD3),
    error = JamdaniCrimson,
    onError = Color.White
)

private val KothaKeyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalKeyboardPalette = staticCompositionLocalOf { LightKeyboardPalette }

@Composable
fun KothaKeyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: AccentTheme = AccentTheme.TEAL,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val accentColor = primaryFor(accentTheme, darkTheme)
    val accentOn = onPrimaryFor(accentTheme, darkTheme)
    val colorScheme = if (darkTheme) buildDarkColors(accentTheme, highContrast) else buildLightColors(accentTheme, highContrast)
    val baseKb = if (darkTheme) DarkKeyboardPalette else LightKeyboardPalette
    val keyboardPalette = baseKb.copy(
        trayBackground = when {
            highContrast && darkTheme -> Color(0xFF000000)
            highContrast && !darkTheme -> Color(0xFFE0DDD5)
            else -> baseKb.trayBackground
        },
        keyBorder = when {
            highContrast && darkTheme -> Color(0xFF7B8E8C)
            highContrast && !darkTheme -> Color(0xFF6B706E)
            else -> baseKb.keyBorder
        },
        micIdleBackground = accentColor,
        micIdleContent = accentOn,
        primaryActionBg = accentColor,
        primaryActionContent = accentOn
    )

    CompositionLocalProvider(LocalKeyboardPalette provides keyboardPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KothaKeyTypography,
            shapes = KothaKeyShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    KothaKeyTheme(darkTheme = darkTheme, content = content)
}
