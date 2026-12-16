package org.example.project.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightPrimaryForeground,
    primaryContainer = LightSelectedTile,
    onPrimaryContainer = LightPrimary,
    secondary = LightMutedForeground,
    onSecondary = LightCard,
    secondaryContainer = LightTile,
    onSecondaryContainer = LightForeground,
    tertiary = LightWarningForeground,
    onTertiary = LightBackground,
    tertiaryContainer = LightWarning,
    onTertiaryContainer = LightWarningForeground,
    background = LightBackground,
    onBackground = LightForeground,
    surface = LightBackground,
    onSurface = LightForeground,
    surfaceVariant = LightTile,
    onSurfaceVariant = LightMutedForeground,
    surfaceDim = LightBackground,
    surfaceBright = LightCard,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = LightMuted,
    surfaceContainer = LightTile,
    surfaceContainerHigh = Color(0xFFE7E3CA),
    surfaceContainerHighest = LightCard,
    outline = Color(0xFF94917B),
    outlineVariant = LightBorder,
    inverseSurface = DarkCard,
    inverseOnSurface = DarkForeground,
    inversePrimary = DarkPrimary,
    error = LightDestructive,
    onError = LightPrimaryForeground,
    errorContainer = LightDestructive,
    onErrorContainer = LightPrimaryForeground,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkPrimaryForeground,
    primaryContainer = DarkSelectedTile,
    onPrimaryContainer = DarkForeground,
    secondary = DarkMutedForeground,
    onSecondary = DarkBackground,
    secondaryContainer = DarkTile,
    onSecondaryContainer = DarkForeground,
    tertiary = DarkWarningForeground,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = DarkWarning,
    onTertiaryContainer = DarkWarningForeground,
    background = DarkBackground,
    onBackground = DarkForeground,
    surface = DarkBackground,
    onSurface = DarkForeground,
    surfaceVariant = DarkTile,
    onSurfaceVariant = DarkMutedForeground,
    surfaceDim = DarkBackground,
    surfaceBright = DarkTile,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkMuted,
    surfaceContainer = DarkTile,
    surfaceContainerHigh = Color(0xFF343B29),
    surfaceContainerHighest = DarkCard,
    outline = Color(0xFFC7C1A6),
    outlineVariant = DarkBorder,
    inverseSurface = LightCard,
    inverseOnSurface = LightForeground,
    inversePrimary = LightPrimary,
    error = DarkDestructive,
    onError = DarkBackground,
    errorContainer = DarkDestructive,
    onErrorContainer = DarkBackground,
)

@Composable
fun CafeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val cafeColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalCafeColors provides cafeColors,
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = cafeTypography(),
            content = content,
        )
    }
}
