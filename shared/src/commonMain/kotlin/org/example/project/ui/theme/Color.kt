package org.example.project.ui.theme


import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Palette (converted from your oklch tokens)
val LightBackground = Color(0xFFF4F6F4)
val LightForeground = Color(0xFF1A1C1A)
val LightCard = Color(0xFFFFFFFF)
val LightPrimary = Color(0xFF4A634E)
val LightPrimaryForeground = Color(0xFFF4F6F4)
val LightSecondary = Color(0xFFE2E8E2)
val LightMuted = Color(0xFFF1F3F1)
val LightMutedForeground = Color(0xFF5C625C)
val LightDestructive = Color(0xFF991B1B)
val LightWarning = Color(0xFFFBEBCB)
val LightWarningForeground = Color(0xFF6B4400)
val LightBorder = Color(0xFFD1D5D1)

// Dark Palette (converted from your oklch tokens)
val DarkBackground = Color(0xFF161616)
val DarkForeground = Color(0xFFD1D5DB)
val DarkCard = Color(0xFF1E1E1E)
val DarkPrimary = Color(0xFF4F6C56)
val DarkPrimaryForeground = Color(0xFFFFFFFF)
val DarkSecondary = Color(0xFF262626)
val DarkMuted = Color(0xFF262626)
val DarkMutedForeground = Color(0xFF8C8C8C)
val DarkAccent = Color(0xFF3A453D)
val DarkDestructive = Color(0xFF7F1D1D)
val DarkWarning = Color(0xFF402C0C)
val DarkWarningForeground = Color(0xFFF1D08B)
val DarkBorder = Color(0xFF2A2A2A)

@Immutable
data class CafeExtendedColors(
    val card: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val warning: Color,
    val warningForeground: Color,
)

val LightExtendedColors = CafeExtendedColors(
    card = LightCard,
    muted = LightMuted,
    mutedForeground = LightMutedForeground,
    border = LightBorder,
    warning = LightWarning,
    warningForeground = LightWarningForeground,
)

val DarkExtendedColors = CafeExtendedColors(
    card = DarkCard,
    muted = DarkMuted,
    mutedForeground = DarkMutedForeground,
    border = DarkBorder,
    warning = DarkWarning,
    warningForeground = DarkWarningForeground,
)

val LocalCafeColors = staticCompositionLocalOf { LightExtendedColors }