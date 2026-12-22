package dev.noloquideus.nothingplayer.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun NothingPlayerTheme(content: @Composable () -> Unit) {
    DesignProvider {
        val design = LocalDesignState.current.active
        val colors = remember(design.accentArgb, design.backgroundArgb, design.surfaceArgb, design.elevatedArgb, design.textArgb, design.mutedArgb, design.borderArgb) {
            val base = if (design.isLight) lightColorScheme() else darkColorScheme()
            base.copy(
                primary = design.accent, onPrimary = design.accentText,
                primaryContainer = design.elevated, onPrimaryContainer = design.text,
                secondary = design.accent, onSecondary = design.accentText,
                secondaryContainer = design.elevated, onSecondaryContainer = design.text,
                tertiary = design.accent, onTertiary = design.accentText,
                tertiaryContainer = design.elevated, onTertiaryContainer = design.text,
                background = design.background, onBackground = design.text,
                surface = design.surface, onSurface = design.text,
                surfaceVariant = design.elevated, onSurfaceVariant = design.muted,
                surfaceContainerLowest = design.background, surfaceContainerLow = design.surface,
                surfaceContainer = design.surface, surfaceContainerHigh = design.elevated,
                surfaceContainerHighest = design.elevated, surfaceBright = design.elevated,
                surfaceDim = design.background, outline = design.border, outlineVariant = design.border,
                surfaceTint = design.accent,
                inverseSurface = design.text, inverseOnSurface = design.background, inversePrimary = design.accent,
            )
        }
        val typography = remember(design.headingFont, design.headingScale, design.bodyScale) { designTypography(design) }
        val shapes = remember(design.tileRadius) {
            if (design.tileRadius == 18f) Shapes() else Shapes(
                extraSmall = RoundedCornerShape((design.tileRadius * .25f).dp),
                small = RoundedCornerShape((design.tileRadius * .5f).dp),
                medium = RoundedCornerShape(design.tileRadius.dp),
                large = RoundedCornerShape(design.tileRadius.dp),
                extraLarge = RoundedCornerShape(design.tileRadius.dp),
            )
        }
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
            Box(Modifier.fillMaxSize().background(design.background)) { content() }
        }
    }
}
