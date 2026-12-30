// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.Palette

/**
 * The colours of a time of day: the [ground] of a meal's card, the [ink] of the small words on it, and the two colours
 * of the dish drawn on it, that of what the dish holds ([fill]) and that of its [line].
 */
data class MealColors(val ground: Color, val ink: Color, val fill: Color, val line: Color) {
    /** The ground of what the diary holds at that time of day beside the plan's meals: the same colour, laid thinner on a [card]'s own. */
    fun pale(card: Color): Color = ground.copy(alpha = 0.45f).compositeOver(card)

    /** The edge of such a card, which its pale ground needs to stand off the screen's: a line's width of the drawing's colour, as on the web. */
    val edge: Color get() = line.copy(alpha = 0.25f)
}

/**
 * The times of a day, each in its colours: amber in the morning, green at noon, coral in the afternoon, violet in the
 * evening. The colour is never the only sign of the time: its name stands beside it.
 */
data class DayColors(val morning: MealColors, val noon: MealColors, val afternoon: MealColors, val evening: MealColors) {
    /** The colours of the time a meal is eaten at ([slot]). */
    fun of(slot: String): MealColors = when (slot) {
        "breakfast", "second_breakfast" -> morning
        "lunch" -> noon
        "snack" -> afternoon
        else -> evening
    }
}

private fun colors(ground: Oklch, ink: Oklch, fill: Oklch, line: Oklch) = MealColors(ground.color, ink.color, fill.color, line.color)

private val lightDay = DayColors(
    morning = colors(Oklch(0.935, 0.06, 86.0), Oklch(0.43, 0.09, 65.0), Oklch(0.86, 0.115, 80.0), Oklch(0.5, 0.11, 65.0)),
    noon = colors(Oklch(0.925, 0.055, 130.0), Oklch(0.41, 0.09, 138.0), Oklch(0.83, 0.105, 132.0), Oklch(0.45, 0.1, 140.0)),
    afternoon = colors(Oklch(0.925, 0.043, 42.0), Oklch(0.43, 0.11, 38.0), Oklch(0.82, 0.09, 42.0), Oklch(0.5, 0.125, 36.0)),
    evening = colors(Oklch(0.92, 0.038, 300.0), Oklch(0.41, 0.13, 300.0), Oklch(0.81, 0.08, 300.0), Oklch(0.45, 0.13, 300.0)),
)

private val darkDay = DayColors(
    morning = colors(Oklch(0.305, 0.045, 75.0), Oklch(0.88, 0.09, 82.0), Oklch(0.47, 0.075, 75.0), Oklch(0.83, 0.11, 80.0)),
    noon = colors(Oklch(0.305, 0.045, 140.0), Oklch(0.88, 0.09, 135.0), Oklch(0.46, 0.08, 138.0), Oklch(0.81, 0.11, 135.0)),
    afternoon = colors(Oklch(0.305, 0.05, 38.0), Oklch(0.88, 0.065, 45.0), Oklch(0.48, 0.09, 40.0), Oklch(0.8, 0.1, 42.0)),
    evening = colors(Oklch(0.305, 0.05, 300.0), Oklch(0.88, 0.06, 300.0), Oklch(0.47, 0.09, 300.0), Oklch(0.8, 0.09, 300.0)),
)

/** The scheme without a hue keeps its day without one: every time of it is the one grey. */
private val greyLight = colors(Oklch(0.92, 0.0, 0.0), Oklch(0.35, 0.0, 0.0), Oklch(0.82, 0.0, 0.0), Oklch(0.42, 0.0, 0.0)).let { DayColors(it, it, it, it) }
private val greyDark = colors(Oklch(0.3, 0.0, 0.0), Oklch(0.88, 0.0, 0.0), Oklch(0.46, 0.0, 0.0), Oklch(0.8, 0.0, 0.0)).let { DayColors(it, it, it, it) }

/** The colours of the times of day in [palette], light or [dark]: the same in every scheme, but for the one without a hue. */
fun dayColorsOf(palette: Palette, dark: Boolean): DayColors = when {
    palette == Palette.MONO -> if (dark) greyDark else greyLight
    dark -> darkDay
    else -> lightDay
}

/** The colours of the times of day in the theme's palette and mode ([dayColorsOf]). */
val LocalDayColors = staticCompositionLocalOf { dayColorsOf(Palette.DEFAULT, dark = false) }

/**
 * [content] with its grey words in [ink], on the ground of a time of day: grey falls under the 4.5 to 1 there that small words need. A note that
 * asks for no colour of its own needs nothing for it.
 */
@Composable
fun InInk(ink: Color, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(onSurfaceVariant = ink), content = content)
}

/** The colours of a recipe: those of the first meal of the day it is for ([mealTypes]). */
@Composable
fun mealColorsOf(mealTypes: List<String>): MealColors =
    LocalDayColors.current.of(MEAL_TYPES.firstOrNull { it in mealTypes } ?: MEAL_TYPES.last())
