// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.theme.MealColors
import net.whiteravens.dietapp.ui.theme.Motion

/**
 * A kind of dish and its drawing, the web's: the drawing's [line] and the tint of what the dish holds ([fill]), each a
 * mask that takes the palette's colour.
 */
enum class Dish(@param:DrawableRes val line: Int, @param:DrawableRes val fill: Int) {
    SOUP(R.drawable.dish_soup_line, R.drawable.dish_soup_fill),
    SALAD(R.drawable.dish_salad_line, R.drawable.dish_salad_fill),
    SANDWICH(R.drawable.dish_sandwich_line, R.drawable.dish_sandwich_fill),
    PANCAKES(R.drawable.dish_pancakes_line, R.drawable.dish_pancakes_fill),
    STEW(R.drawable.dish_stew_line, R.drawable.dish_stew_fill),
    PASTA(R.drawable.dish_pasta_line, R.drawable.dish_pasta_fill),
    PORRIDGE(R.drawable.dish_porridge_line, R.drawable.dish_porridge_fill),
    YOGURT(R.drawable.dish_yogurt_line, R.drawable.dish_yogurt_fill),
    FISH(R.drawable.dish_fish_line, R.drawable.dish_fish_fill),
    MEAT(R.drawable.dish_meat_line, R.drawable.dish_meat_fill),
    EGGS(R.drawable.dish_eggs_line, R.drawable.dish_eggs_fill),
    PULSES(R.drawable.dish_pulses_line, R.drawable.dish_pulses_fill),
    GRAINS(R.drawable.dish_grains_line, R.drawable.dish_grains_fill),

    /** Of a meal of one's own, whose food nobody said: a plate laid for a meal with nothing on it. No server names it. */
    OWN(R.drawable.dish_own_line, R.drawable.dish_own_fill),
}

/**
 * The drawing for a kind of dish as the server names it (the contract's `DishKind`). One of no kind of its own (`plate`:
 * vegetables, cheese), one this version does not know and one an older instance does not name have the bowl of vegetables,
 * which passes for no food the dish may not hold.
 */
fun dishOf(kind: String?): Dish = Dish.entries.firstOrNull { it != Dish.OWN && it.name.equals(kind, ignoreCase = true) } ?: Dish.SALAD

/** The drawing for a meal: that of its recipe's [kind] of dish, or the laid plate where it is of no recipe ([recipeId] null). */
fun dishOf(recipeId: String?, kind: String?): Dish = if (recipeId == null) Dish.OWN else dishOf(kind)

/**
 * Where the web's window of a recipe has the drawing of its kind of dish: a field with the drawing in it, both in the
 * colours of the meal the recipe is for first ([colors]). It says what kind of dish the recipe is and does not pass for a
 * photograph of this one. While the recipe is read and its kind is not known ([dish] null), the field stands empty in the
 * card's colour, and the drawing fades in once it is. A field and a drawing that the recipe's card has too come out of it
 * ([from]). Decorative: a screen reader passes it by.
 */
@Composable
fun DishDrawing(dish: Dish?, colors: MealColors, from: GrowingCard?, modifier: Modifier = Modifier) {
    val drawn by animateFloatAsState(if (dish == null) 0f else 1f, Motion.fold(), label = "dish")
    val field by animateColorAsState(if (dish == null) MaterialTheme.colorScheme.surfaceContainerLow else colors.ground, Motion.fold(), label = "field")
    Box(modifier.fillMaxWidth().height(112.dp).fieldOf(from, field, MaterialTheme.shapes.large).padding(12.dp)) {
        if (dish != null) DishSketch(dish, colors.fill, colors.line, Modifier.matchParentSize().graphicsLayer { alpha = drawn }, of = from)
    }
}

/**
 * A [dish]'s drawing alone, on whatever it lies on: what the dish holds in [fill] and its line in [line], whole within
 * the size its [modifier] gives and in the middle of it. On a card that grows into a screen with the same drawing, and on
 * that screen, it is the drawing [of] that card. Decorative: a screen reader passes it by.
 */
@Composable
fun DishSketch(dish: Dish, fill: Color, line: Color, modifier: Modifier = Modifier, of: GrowingCard? = null) {
    val drawing = painterResource(dish.line)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(drawing.intrinsicSize.width / drawing.intrinsicSize.height).drawingOf(of)) {
            Image(painterResource(dish.fill), contentDescription = null, contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(fill), modifier = Modifier.matchParentSize())
            Image(drawing, contentDescription = null, contentScale = ContentScale.Fit, colorFilter = ColorFilter.tint(line), modifier = Modifier.matchParentSize())
        }
    }
}
