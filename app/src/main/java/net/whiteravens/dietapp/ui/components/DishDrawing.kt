// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.theme.Motion

/**
 * A kind of dish and its drawing, the web's: the drawing's [line] and the tint of what the dish holds ([fill]), each a
 * mask that takes the palette's colour.
 */
enum class Dish(@param:DrawableRes val line: Int, @param:DrawableRes val fill: Int) {
    PLATE(R.drawable.dish_plate_line, R.drawable.dish_plate_fill),
    SOUP(R.drawable.dish_soup_line, R.drawable.dish_soup_fill),
    SALAD(R.drawable.dish_salad_line, R.drawable.dish_salad_fill),
    SANDWICH(R.drawable.dish_sandwich_line, R.drawable.dish_sandwich_fill),
    PORRIDGE_OR_DESSERT(R.drawable.dish_porridge_line, R.drawable.dish_porridge_fill),
}

/** The dish of a recipe's [form] as the server gives it (`plate`, `soup`, `salad`, `sandwich`, `porridge_dessert`): a plate where it gives none, as the web has it. */
fun dishOf(form: String?): Dish = when (form) {
    "soup" -> Dish.SOUP
    "salad" -> Dish.SALAD
    "sandwich" -> Dish.SANDWICH
    "porridge_dessert" -> Dish.PORRIDGE_OR_DESSERT
    else -> Dish.PLATE
}

/**
 * Where the web's window of a recipe has the drawing of its kind of dish: a field of the card's colour with the drawing
 * in it, its line in the primary colour and what the dish holds in a light tint of it. It says what kind of dish the
 * recipe is and does not pass for a photograph of this one. While the recipe is read and its kind is not known ([dish]
 * null), the field stands empty, and the drawing fades in once it is. Decorative: a screen reader passes it by.
 */
@Composable
fun DishDrawing(dish: Dish?, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val drawn by animateFloatAsState(if (dish == null) 0f else 1f, Motion.fold(), label = "dish")
    Box(
        modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp)
            .graphicsLayer { alpha = drawn },
    ) {
        if (dish == null) return@Box
        Image(
            painterResource(dish.fill),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(primary.copy(alpha = 0.15f)),
            modifier = Modifier.matchParentSize(),
        )
        Image(
            painterResource(dish.line),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(primary.copy(alpha = 0.7f)),
            modifier = Modifier.matchParentSize(),
        )
    }
}
