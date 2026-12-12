package org.example.project.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightPrimaryForeground,
    primaryContainer = LightSelectedTile,
    onPrimaryContainer = LightForeground,
    secondary = LightMutedForeground,
    onSecondary = LightCard,
    secondaryContainer = LightTile,
    onSecondaryContainer = LightForeground,
    tertiary = LightMutedForeground,
    onTertiary = LightCard,
    tertiaryContainer = LightMuted,
    onTertiaryContainer = LightForeground,
    background = LightBackground,
    onBackground = LightForeground,
    surface = LightCard,
    onSurface = LightForeground,
    surfaceVariant = LightTile,
    onSurfaceVariant = LightMutedForeground,
    surfaceDim = LightBackground,
    surfaceBright = LightCard,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightTile,
    surfaceContainerHigh = LightTile,
    surfaceContainerHighest = LightSelectedTile,
    outline = LightTileBorder,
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
    tertiary = DarkMutedForeground,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkMuted,
    onTertiaryContainer = DarkForeground,
    background = DarkBackground,
    onBackground = DarkForeground,
    surface = DarkCard,
    onSurface = DarkForeground,
    surfaceVariant = DarkTile,
    onSurfaceVariant = DarkMutedForeground,
    surfaceDim = DarkBackground,
    surfaceBright = DarkTile,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkTile,
    surfaceContainerHighest = DarkSelectedTile,
    outline = DarkTileBorder,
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
