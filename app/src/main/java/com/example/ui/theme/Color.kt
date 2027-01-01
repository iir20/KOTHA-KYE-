package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand: Deep River Teal + Jamdani Crimson Voice Accent + Warm Terracotta Gold
val RiverTealPrimary = Color(0xFF0B6B62)
val RiverTealDarkPrimary = Color(0xFF5AD5C7)
val RiverTealContainer = Color(0xFFCDEEE9)
val RiverTealDarkContainer = Color(0xFF0E4A44)
val RiverTealDeep = Color(0xFF063A35)

val JamdaniCrimson = Color(0xFFD9383A)
val JamdaniCrimsonDark = Color(0xFFFF6E6E)
val JamdaniCrimsonContainer = Color(0xFFFFDAD8)
val JamdaniCrimsonDarkContainer = Color(0xFF5C191A)

val TerracottaGold = Color(0xFFB87018)
val TerracottaGoldDark = Color(0xFFF0BA66)
val TerracottaGoldContainer = Color(0xFFFFE7C4)
val TerracottaGoldDarkContainer = Color(0xFF4F3208)

// Light surfaces — Warm Chalk Paper
val ChalkBackground = Color(0xFFF6F4EE)
val ChalkSurface = Color(0xFFFBF9F5)
val ChalkSurfaceCard = Color(0xFFFFFFFF)
val ChalkSurfaceWell = Color(0xFFEBE8E0)
val ChalkOutline = Color(0xFFD4CFC2)
val ChalkInk = Color(0xFF17201F)
val ChalkInkMuted = Color(0xFF556361)

// Dark surfaces — Obsidian Slate (Nothing Phone 3a AMOLED-friendly)
val ObsidianBackground = Color(0xFF0F1414)
val ObsidianSurface = Color(0xFF151C1C)
val ObsidianSurfaceCard = Color(0xFF1B2323)
val ObsidianSurfaceWell = Color(0xFF232D2D)
val ObsidianOutline = Color(0xFF334140)
val ObsidianInk = Color(0xFFEDF3F2)
val ObsidianInkMuted = Color(0xFF9EB0AE)

// Semantic status colors
val StatusReadyGreen = Color(0xFF1E7E4C)
val StatusReadyGreenDark = Color(0xFF63D095)
val StatusWarningAmber = Color(0xFFA66308)
val StatusWarningAmberDark = Color(0xFFF5BF60)

// Keyboard-specific tactile palette tokens
data class KeyboardPalette(
    val trayBackground: Color,
    val stripBackground: Color,
    val keyBackground: Color,
    val keyPressedBackground: Color,
    val specialKeyBackground: Color,
    val keyLabel: Color,
    val keySubLabel: Color,
    val keyBorder: Color,
    val micIdleBackground: Color,
    val micIdleContent: Color,
    val micRecordingBackground: Color,
    val micRecordingContent: Color,
    val suggestionChipBg: Color,
    val suggestionChipText: Color,
    val primaryActionBg: Color,
    val primaryActionContent: Color
)

val LightKeyboardPalette = KeyboardPalette(
    trayBackground = Color(0xFFE8E4DB),
    stripBackground = Color(0xFFF3F0E8),
    keyBackground = Color(0xFFFFFFFF),
    keyPressedBackground = Color(0xFFDCEBE8),
    specialKeyBackground = Color(0xFFD9D4C8),
    keyLabel = Color(0xFF141D1C),
    keySubLabel = Color(0xFF61706E),
    keyBorder = Color(0xFFCFCAC0),
    micIdleBackground = RiverTealPrimary,
    micIdleContent = Color(0xFFFFFFFF),
    micRecordingBackground = JamdaniCrimson,
    micRecordingContent = Color(0xFFFFFFFF),
    suggestionChipBg = Color(0xFFFFFFFF),
    suggestionChipText = Color(0xFF17201F),
    primaryActionBg = RiverTealPrimary,
    primaryActionContent = Color(0xFFFFFFFF)
)

val DarkKeyboardPalette = KeyboardPalette(
    trayBackground = Color(0xFF0E1313),
    stripBackground = Color(0xFF161E1E),
    keyBackground = Color(0xFF212B2B),
    keyPressedBackground = Color(0xFF1B4F4A),
    specialKeyBackground = Color(0xFF182020),
    keyLabel = Color(0xFFF2F7F6),
    keySubLabel = Color(0xFF91A6A4),
    keyBorder = Color(0xFF303D3D),
    micIdleBackground = RiverTealDarkPrimary,
    micIdleContent = Color(0xFF052B28),
    micRecordingBackground = JamdaniCrimsonDark,
    micRecordingContent = Color(0xFF2D0607),
    suggestionChipBg = Color(0xFF222D2D),
    suggestionChipText = Color(0xFFEDF3F2),
    primaryActionBg = RiverTealDarkPrimary,
    primaryActionContent = Color(0xFF052B28)
)
