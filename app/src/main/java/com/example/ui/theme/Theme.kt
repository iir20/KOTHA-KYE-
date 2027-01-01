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

private val DarkColorScheme = darkColorScheme(
    primary = RiverTealDarkPrimary,
    onPrimary = Color(0xFF032D29),
    primaryContainer = RiverTealDarkContainer,
    onPrimaryContainer = Color(0xFFB3F0E7),
    secondary = JamdaniCrimsonDark,
    onSecondary = Color(0xFF3A0708),
    secondaryContainer = JamdaniCrimsonDarkContainer,
    onSecondaryContainer = Color(0xFFFFD8D6),
    tertiary = TerracottaGoldDark,
    onTertiary = Color(0xFF3D2400),
    tertiaryContainer = TerracottaGoldDarkContainer,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = ObsidianBackground,
    onBackground = ObsidianInk,
    surface = ObsidianSurface,
    onSurface = ObsidianInk,
    surfaceVariant = ObsidianSurfaceWell,
    onSurfaceVariant = ObsidianInkMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceCard,
    surfaceContainerHigh = ObsidianSurfaceWell,
    surfaceContainerHighest = Color(0xFF2B3737),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF253130),
    error = JamdaniCrimsonDark,
    onError = Color(0xFF3A0708)
)

private val LightColorScheme = lightColorScheme(
    primary = RiverTealPrimary,
    onPrimary = Color.White,
    primaryContainer = RiverTealContainer,
    onPrimaryContainer = RiverTealDeep,
    secondary = JamdaniCrimson,
    onSecondary = Color.White,
    secondaryContainer = JamdaniCrimsonContainer,
    onSecondaryContainer = Color(0xFF410004),
    tertiary = TerracottaGold,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaGoldContainer,
    onTertiaryContainer = Color(0xFF351D00),
    background = ChalkBackground,
    onBackground = ChalkInk,
    surface = ChalkSurface,
    onSurface = ChalkInk,
    surfaceVariant = ChalkSurfaceWell,
    onSurfaceVariant = ChalkInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ChalkSurface,
    surfaceContainer = ChalkSurfaceCard,
    surfaceContainerHigh = ChalkSurfaceWell,
    surfaceContainerHighest = Color(0xFFE3DFD6),
    outline = ChalkOutline,
    outlineVariant = Color(0xFFE2DDD3),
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val keyboardPalette = if (darkTheme) DarkKeyboardPalette else LightKeyboardPalette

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
