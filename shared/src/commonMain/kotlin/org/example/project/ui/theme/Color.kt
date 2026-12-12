package org.example.project.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LightBackground = Color(0xFFE6EAE2)
val LightForeground = Color(0xFF1C2418)
val LightCard = Color(0xFFF6F7F4)
val LightBorder = Color(0xFFC8D0C2)
val LightTile = Color(0xFFEBF0E7)
val LightTileBorder = Color(0xFFB5C0AD)
val LightSelectedTile = Color(0xFFD7E3CA)
val LightSelectedTileBorder = Color(0xFF4B6332)
val LightPrimary = Color(0xFF4B6332)
val LightPrimaryForeground = Color(0xFFFFFFFF)
val LightSecondary = LightTile
val LightMuted = Color(0xFFEDF1EA)
val LightMutedForeground = Color(0xFF4A5844)
val LightDestructive = Color(0xFFB42318)
val LightWarning = Color(0xFFFDF0DC)
val LightWarningAccent = Color(0xFFDDA15E)
val LightWarningForeground = Color(0xFF9E5316)
val LightSwitchInactiveTrack = Color(0xFFB8C2B1)
val LightSwitchInactiveThumb = Color(0xFFFFFFFF)
val LightSwitchInactiveThumbBorder = Color(0xFF9AA692)
val LightSwitchActiveTrack = Color(0xFFB85C3A)
val LightSwitchActiveThumb = Color(0xFFFFFFFF)

val DarkBackground = Color(0xFF1B2019)
val DarkForeground = Color(0xFFEFF3EB)
val DarkCard = Color(0xFF252C22)
val DarkBorder = Color(0xFF3C4737)
val DarkTile = Color(0xFF30392C)
val DarkTileBorder = Color(0xFF4C5B46)
val DarkSelectedTile = Color(0xFF394B2B)
val DarkSelectedTileBorder = Color(0xFF9BB66A)
val DarkPrimary = Color(0xFF9BB66A)
val DarkPrimaryForeground = Color(0xFF151D10)
val DarkSecondary = DarkTile
val DarkMuted = Color(0xFF21281E)
val DarkMutedForeground = Color(0xFFB5C2AD)
val DarkDestructive = Color(0xFFEF6B60)
val DarkWarning = Color(0xFF3D2A14)
val DarkWarningAccent = Color(0xFFDDA15E)
val DarkWarningForeground = Color(0xFFF2C88E)
val DarkSwitchInactiveTrack = Color(0xFF495643)
val DarkSwitchInactiveThumb = Color(0xFFE6ECE2)
val DarkSwitchInactiveThumbBorder = Color.Transparent
val DarkSwitchActiveTrack = Color(0xFFD97C59)
val DarkSwitchActiveThumb = Color(0xFF1B2019)

@Immutable
data class CafeExtendedColors(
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