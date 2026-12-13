package org.example.project.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LightBackground = Color(0xFFFEFAE0)
val LightForeground = Color(0xFF283618)
val LightCard = Color(0xFFF4EED2)
val LightBorder = Color(0xFFDFD8B8)
val LightTile = Color(0xFFFAF6E3)
val LightTileBorder = Color(0xFFDFD8B8)
val LightSelectedTile = Color(0xFF606C38)
val LightSelectedTileBorder = Color(0xFF606C38)
val LightPrimary = Color(0xFF606C38)
val LightPrimaryForeground = Color(0xFFFEFAE0)
val LightSecondary = LightTile
val LightMuted = Color(0xFFFFFDF0)
val LightMutedForeground = Color(0xFF494835)
val LightDestructive = Color(0xFFBA1A1A)
val LightWarning = Color(0xFFFFEEDF)
val LightWarningAccent = Color(0xFFDDA15E)
val LightWarningForeground = Color(0xFF482900)
val LightSwitchInactiveTrack = Color(0xFFDFD8B8)
val LightSwitchInactiveThumb = Color(0xFFFFFDF0)
val LightSwitchInactiveThumbBorder = Color(0xFF94917B)
val LightSwitchActiveTrack = Color(0xFFBC6C25)
val LightSwitchActiveThumb = Color(0xFFFEFAE0)

val DarkBackground = Color(0xFF161911)
val DarkForeground = Color(0xFFF4EED2)
val DarkCard = Color(0xFF1F2418)
val DarkBorder = Color(0xFF3A422E)
val DarkTile = Color(0xFF292F20)
val DarkTileBorder = Color(0xFF3A422E)
val DarkSelectedTile = Color(0xFF8A965E)
val DarkSelectedTileBorder = Color(0xFF8A965E)
val DarkPrimary = Color(0xFF8A965E)
val DarkPrimaryForeground = Color(0xFF171E00)
val DarkSecondary = DarkTile
val DarkMuted = Color(0xFF1A1E14)
val DarkMutedForeground = Color(0xFFC7C1A6)
val DarkDestructive = Color(0xFFFFB4AB)
val DarkWarning = Color(0xFF482900)
val DarkWarningAccent = Color(0xFFDDA15E)
val DarkWarningForeground = Color(0xFFFFDCBB)
val DarkSwitchInactiveTrack = Color(0xFF343B29)
val DarkSwitchInactiveThumb = Color(0xFFEAE4C8)
val DarkSwitchInactiveThumbBorder = Color(0xFF3A422E)
val DarkSwitchActiveTrack = Color(0xFFD4B292)
val DarkSwitchActiveThumb = Color(0xFF2B1700)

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