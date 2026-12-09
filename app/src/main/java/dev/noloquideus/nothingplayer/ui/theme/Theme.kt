package dev.noloquideus.nothingplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Colors = darkColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    primaryContainer = NothingSurfaceHigh,
    onPrimaryContainer = NothingWhite,
    secondary = NothingRed,
    onSecondary = NothingWhite,
    secondaryContainer = NothingSurfaceHigh,
    onSecondaryContainer = NothingWhite,
    tertiary = NothingRed,
    onTertiary = NothingWhite,
    background = NothingBlack,
    onBackground = NothingWhite,
    surface = NothingSurface,
    onSurface = NothingWhite,
    surfaceVariant = NothingSurfaceHigh,
    surfaceContainerLowest = NothingBlack,
    surfaceContainerLow = NothingSurface,
    surfaceContainer = NothingSurface,
    surfaceContainerHigh = NothingSurfaceHigh,
    surfaceContainerHighest = NothingSurfaceHigh,
    surfaceBright = NothingSurfaceHigh,
    surfaceDim = NothingBlack,
    onSurfaceVariant = NothingGray,
    outline = NothingDarkGray,
    outlineVariant = NothingDarkGray,
    surfaceTint = NothingRed,
)

@Composable
fun NothingPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = NothingTypography, content = content)
}
