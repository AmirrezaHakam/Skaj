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
    primaryContainer = LightSecondary,
    onPrimaryContainer = LightForeground,
    secondary = LightMutedForeground,
    onSecondary = LightCard,
    secondaryContainer = LightSecondary,
    onSecondaryContainer = LightForeground,
    tertiary = LightMutedForeground,
    onTertiary = LightCard,
    tertiaryContainer = LightMuted,
    onTertiaryContainer = LightForeground,
    background = LightBackground,
    onBackground = LightForeground,
    surface = LightCard,
    onSurface = LightForeground,
    surfaceVariant = LightMuted,
    onSurfaceVariant = LightMutedForeground,
    surfaceDim = LightSecondary,
    surfaceBright = LightCard,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightMuted,
    surfaceContainerHigh = LightSecondary,
    surfaceContainerHighest = LightSecondary,
    outline = LightMutedForeground,
    outlineVariant = LightBorder,
    inverseSurface = DarkCard,
    inverseOnSurface = DarkForeground,
    inversePrimary = DarkPrimary,
    error = LightDestructive,
    onError = LightCard,
    errorContainer = LightDestructive,
    onErrorContainer = LightCard,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkPrimaryForeground,
    primaryContainer = DarkAccent,
    onPrimaryContainer = DarkForeground,
    secondary = DarkMutedForeground,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSecondary,
    onSecondaryContainer = DarkForeground,
    tertiary = DarkMutedForeground,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkMuted,
    onTertiaryContainer = DarkForeground,
    background = DarkBackground,
    onBackground = DarkForeground,
    surface = DarkCard,
    onSurface = DarkForeground,
    surfaceVariant = DarkMuted,
    onSurfaceVariant = DarkMutedForeground,
    surfaceDim = DarkBackground,
    surfaceBright = DarkSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkSecondary,
    surfaceContainerHighest = DarkSecondary,
    outline = DarkMutedForeground,
    outlineVariant = DarkBorder,
    inverseSurface = LightCard,
    inverseOnSurface = LightForeground,
    inversePrimary = LightPrimary,
    error = DarkDestructive,
    onError = DarkPrimaryForeground,
    errorContainer = DarkDestructive,
    onErrorContainer = DarkPrimaryForeground,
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
