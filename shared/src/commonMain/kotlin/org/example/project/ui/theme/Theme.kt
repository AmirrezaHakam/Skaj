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
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightCard,
    outline = LightOutline,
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
    onTertiary = DarkOnTertiary,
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
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkCard,
    outline = DarkOutline,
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
