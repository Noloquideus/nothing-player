package dev.noloquideus.nothingplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Colors = darkColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    background = NothingBlack,
    onBackground = NothingWhite,
    surface = NothingSurface,
    onSurface = NothingWhite,
    surfaceVariant = NothingSurfaceHigh,
    onSurfaceVariant = NothingGray,
    outline = NothingDarkGray,
)

@Composable
fun NothingPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = NothingTypography, content = content)
}
