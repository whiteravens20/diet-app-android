// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/** The lines of a recipe's name every card of a list has room for. Next to no name takes more at the size of text a phone comes with. */
private const val NAME_LINES = 3

/** Between the name of a recipe on a card of a list and the words over and under it. */
val BESIDE_THE_NAME = 2.dp

/** A recipe's name on a card of a list: smaller than the title it is on the recipe's own screen, so that all of it is read in few lines. */
val recipeNameStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, lineHeight = 19.sp)

/**
 * How high the words of a recipe's card stand with a name of [NAME_LINES] lines and a line in each of the [others]' styles:
 * the least every card of a list is high, so that one is as high as another, whatever its name takes.
 *
 * A line is as high for its letters as its style says, whatever the size of text. Android makes a large text grow less than
 * a small one, and a line drawn grows with its letters, not as a text of its own height would. A line drawn takes whole
 * pixels, rounded up, and is counted so; the hundredth taken off keeps one that comes to a whole pixel from taking another.
 */
@Composable
fun heightWithTheName(vararg others: TextStyle): Dp = with(LocalDensity.current) {
    fun lineOf(style: TextStyle) = ceil(style.fontSize.toPx() * (style.lineHeight.value / style.fontSize.value) - 0.01f).toInt()
    (lineOf(recipeNameStyle) * NAME_LINES + others.sumOf { lineOf(it) + BESIDE_THE_NAME.roundToPx() }).toDp()
}
