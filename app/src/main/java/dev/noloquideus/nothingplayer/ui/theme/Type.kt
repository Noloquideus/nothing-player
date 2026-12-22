package dev.noloquideus.nothingplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NothingTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 34.sp, letterSpacing = (-1.2).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.8).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 17.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.6.sp),
)


fun designTypography(design: DesignTheme): Typography {
    val font = when (design.headingFont) {
        DesignFont.NOTHING -> null
        DesignFont.MONO -> FontFamily.Monospace
        DesignFont.SANS -> FontFamily.SansSerif
        DesignFont.SERIF -> FontFamily.Serif
    }
    fun TextStyle.heading() = copy(fontFamily = font ?: fontFamily, fontSize = fontSize * design.headingScale)
    fun TextStyle.body() = copy(fontSize = fontSize * design.bodyScale)
    return NothingTypography.copy(
        displayLarge = NothingTypography.displayLarge.heading(), displayMedium = NothingTypography.displayMedium.heading(), displaySmall = NothingTypography.displaySmall.heading(),
        headlineLarge = NothingTypography.headlineLarge.heading(), headlineMedium = NothingTypography.headlineMedium.heading(), headlineSmall = NothingTypography.headlineSmall.heading(),
        titleLarge = NothingTypography.titleLarge.heading(), titleMedium = NothingTypography.titleMedium.heading(), titleSmall = NothingTypography.titleSmall.heading(),
        bodyLarge = NothingTypography.bodyLarge.body(), bodyMedium = NothingTypography.bodyMedium.body(), bodySmall = NothingTypography.bodySmall.body(),
        labelLarge = NothingTypography.labelLarge.body(), labelMedium = NothingTypography.labelMedium.body(), labelSmall = NothingTypography.labelSmall.body(),
    )
}
