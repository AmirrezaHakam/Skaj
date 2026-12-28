package org.example.project.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LightBackground = Color(0xFFFAF6EC)
val LightForeground = Color(0xFF283618)
val LightCard = Color(0xFFF0E8D8)
val LightBorder = Color(0xFFD7CBB7)
val LightTile = Color(0xFFFCF9F2)
val LightTileBorder = Color(0xFFD7CBB7)
val LightSelectedTile = Color(0xFFE6EAD9)
val LightSelectedTileBorder = Color(0xFF35422E)
val LightPrimary = Color(0xFF35422E)
val LightPrimaryForeground = Color(0xFFFAF6EC)
val LightSecondary = LightTile
val LightMuted = Color(0xFFFFFCF5)
val LightMutedForeground = Color(0xFF615D50)
val LightDestructive = Color(0xFF883F37)
val LightWarning = Color(0xFFF3E0D4)
val LightWarningAccent = Color(0xFF995C44)
val LightWarningForeground = Color(0xFF703D2D)
val LightSwitchInactiveTrack = Color(0xFFDFD8B8)
val LightSwitchInactiveThumb = Color(0xFFFFFDF0)
val LightSwitchInactiveThumbBorder = Color(0xFF94917B)
val LightSwitchActiveTrack = Color(0xFF35422E)
val LightSwitchActiveThumb = Color(0xFFFEFAE0)
val LightSurfaceContainerHigh = Color(0xFFE7E3CA)
val LightOutline = Color(0xFF94917B)

val DarkBackground = Color(0xFF191C17)
val DarkForeground = Color(0xFFF4EED2)
val DarkCard = Color(0xFF242920)
val DarkBorder = Color(0xFF494D40)
val DarkTile = Color(0xFF30352B)
val DarkTileBorder = Color(0xFF555A4A)
val DarkSelectedTile = Color(0xFF394535)
val DarkSelectedTileBorder = Color(0xFFB7C7A7)
val DarkPrimary = Color(0xFFBBCBAA)
val DarkPrimaryForeground = Color(0xFF202C1C)
val DarkSecondary = DarkTile
val DarkMuted = Color(0xFF1A1E14)
val DarkMutedForeground = Color(0xFFC7C1A6)
val DarkDestructive = Color(0xFFE5A697)
val DarkWarning = Color(0xFF49332B)
val DarkWarningAccent = Color(0xFFDEA789)
val DarkWarningForeground = Color(0xFFF4C8B2)
val DarkSwitchInactiveTrack = Color(0xFF343B29)
val DarkSwitchInactiveThumb = Color(0xFFEAE4C8)
val DarkSwitchInactiveThumbBorder = Color(0xFF3A422E)
val DarkSwitchActiveTrack = Color(0xFFBBCBAA)
val DarkSwitchActiveThumb = Color(0xFF2B1700)
val DarkSurfaceContainerHigh = Color(0xFF343B29)
val DarkOutline = DarkMutedForeground
val DarkOnTertiary = Color(0xFF2B1700)

val SkajLogoContainer = Color(0xFF303D32)
val SkajLogoCream = Color(0xFFF8EBD5)
val SkajLogoBean = Color(0xFFE6B197)

@Immutable
data class CafeExtendedColors(
    val cardShadow: Color,
    val controlShadow: Color,
    val dockShadow: Color,
    val card: Color,
    val secondary: Color,
    val tile: Color,
    val tileBorder: Color,
    val selectedTile: Color,
    val selectedTileBorder: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val warning: Color,
    val warningAccent: Color,
    val warningForeground: Color,
    val switchInactiveTrack: Color,
    val switchInactiveThumb: Color,
    val switchInactiveThumbBorder: Color,
    val switchActiveTrack: Color,
    val switchActiveThumb: Color,
)

val LightExtendedColors = CafeExtendedColors(
    cardShadow = LightForeground.copy(alpha = 0.045f),
    controlShadow = LightForeground.copy(alpha = 0.06f),
    dockShadow = LightForeground.copy(alpha = 0.07f),
    card = LightCard,
    secondary = LightSecondary,
    tile = LightTile,
    tileBorder = LightTileBorder,
    selectedTile = LightSelectedTile,
    selectedTileBorder = LightSelectedTileBorder,
    muted = LightMuted,
    mutedForeground = LightMutedForeground,
    border = LightBorder,
    warning = LightWarning,
    warningAccent = LightWarningAccent,
    warningForeground = LightWarningForeground,
    switchInactiveTrack = LightSwitchInactiveTrack,
    switchInactiveThumb = LightSwitchInactiveThumb,
    switchInactiveThumbBorder = LightSwitchInactiveThumbBorder,
    switchActiveTrack = LightSwitchActiveTrack,
    switchActiveThumb = LightSwitchActiveThumb,
)

val DarkExtendedColors = CafeExtendedColors(
    cardShadow = Color.Black.copy(alpha = 0.25f),
    controlShadow = Color.Black.copy(alpha = 0.32f),
    dockShadow = Color.Black.copy(alpha = 0.35f),
    card = DarkCard,
    secondary = DarkSecondary,
    tile = DarkTile,
    tileBorder = DarkTileBorder,
    selectedTile = DarkSelectedTile,
    selectedTileBorder = DarkSelectedTileBorder,
    muted = DarkMuted,
    mutedForeground = DarkMutedForeground,
    border = DarkBorder,
    warning = DarkWarning,
    warningAccent = DarkWarningAccent,
    warningForeground = DarkWarningForeground,
    switchInactiveTrack = DarkSwitchInactiveTrack,
    switchInactiveThumb = DarkSwitchInactiveThumb,
    switchInactiveThumbBorder = DarkSwitchInactiveThumbBorder,
    switchActiveTrack = DarkSwitchActiveTrack,
    switchActiveThumb = DarkSwitchActiveThumb,
)

val LocalCafeColors = staticCompositionLocalOf { LightExtendedColors }
