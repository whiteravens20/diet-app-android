// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.Palette

/** Web radii: --radius 0.85rem (lg), −0.25rem (md), −0.4rem (sm). */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(7.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/**
 * Geist, the web's typeface, shipped in the app as its one variable file (`res/font/geist.ttf`: Geist 1.800 of
 * google/fonts at `0d11d80d`, OFL-1.1, in the legal notices), so that no font is fetched. Each weight the type scale
 * uses is named on the file's weight axis.
 */
private val Geist = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.geist, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

/** A style in Geist with tabular figures, so that the figures of a column, a list or a day stand under each other. */
private fun TextStyle.inGeist() = copy(fontFamily = Geist, fontFeatureSettings = "tnum")

/** Every style in Geist ([inGeist]), with the web's tighter, semibold headings; a screen's title a size under Material's headline. */
private val AppTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.inGeist(),
        displayMedium = t.displayMedium.inGeist(),
        displaySmall = t.displaySmall.inGeist(),
        headlineLarge = t.headlineLarge.inGeist(),
        headlineMedium = t.headlineMedium.inGeist(),
        headlineSmall = t.headlineSmall.inGeist(),
        titleLarge = t.titleLarge.inGeist(),
        titleMedium = t.titleMedium.inGeist(),
        titleSmall = t.titleSmall.inGeist(),
        bodyLarge = t.bodyLarge.inGeist(),
        bodyMedium = t.bodyMedium.inGeist(),
        bodySmall = t.bodySmall.inGeist(),
        labelLarge = t.labelLarge.inGeist(),
        labelMedium = t.labelMedium.inGeist(),
        labelSmall = t.labelSmall.inGeist(),
        displayLargeEmphasized = t.displayLargeEmphasized.inGeist(),
        displayMediumEmphasized = t.displayMediumEmphasized.inGeist(),
        displaySmallEmphasized = t.displaySmallEmphasized.inGeist(),
        headlineLargeEmphasized = t.headlineLargeEmphasized.inGeist(),
        headlineMediumEmphasized = t.headlineMediumEmphasized.inGeist(),
        headlineSmallEmphasized = t.headlineSmallEmphasized.inGeist(),
        titleLargeEmphasized = t.titleLargeEmphasized.inGeist(),
        titleMediumEmphasized = t.titleMediumEmphasized.inGeist(),
        titleSmallEmphasized = t.titleSmallEmphasized.inGeist(),
        bodyLargeEmphasized = t.bodyLargeEmphasized.inGeist(),
        bodyMediumEmphasized = t.bodyMediumEmphasized.inGeist(),
        bodySmallEmphasized = t.bodySmallEmphasized.inGeist(),
        labelLargeEmphasized = t.labelLargeEmphasized.inGeist(),
        labelMediumEmphasized = t.labelMediumEmphasized.inGeist(),
        labelSmallEmphasized = t.labelSmallEmphasized.inGeist(),
    )
}.let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** What the day has eaten, in the colours of the theme's palette and mode ([eatenColorsOf]). */
val LocalEatenColors = staticCompositionLocalOf { eatenColorsOf(Palette.DEFAULT, dark = false) }

/** App-wide Material 3 theme: the colour scheme [palette], light or dark as the phone is set, with its eaten colours and those of the times of day. */
@Composable
fun DietAppTheme(
    palette: Palette = Palette.DEFAULT,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalEatenColors provides remember(palette, darkTheme) { eatenColorsOf(palette, darkTheme) },
        LocalDayColors provides dayColorsOf(palette, darkTheme),
    ) {
        MaterialTheme(
            colorScheme = remember(palette, darkTheme) { colorSchemeOf(palette, darkTheme) },
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}
