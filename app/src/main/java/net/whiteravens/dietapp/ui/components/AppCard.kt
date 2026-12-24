// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The card all screen content sits on: the card's surface (surfaceContainerLow), large radius, parted from the ground
 * by its tone alone, with no edge and no shadow (the web keeps its bordered cards; the app parts by tone, as Material
 * does). What the day has eaten is told by its colour on the bars and figures inside, not by a card's tint. Beside
 * what is open of its list, in a wide window, [chosen] says whether the card is the one open, which is marked with an
 * edge in the primary colour; null elsewhere. A card that grows into the screen it opens says which it is ([grows]). One
 * whose rows are pressed over its whole width leaves them its room at the sides ([padding]). A card that is pressed is
 * [called] so where the screen cuts it ([calledWhereCut]).
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    chosen: Boolean? = null,
    grows: GrowingCard? = null,
    called: String? = grows?.name,
    padding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val color = if (chosen == true) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val border = if (chosen == true) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
    val marked = (if (chosen != null) modifier.semantics { selected = chosen } else modifier).grows(grows, color)
    // A card may hold a box or a button pressed apart from it.
    val name = if (onClick != null && called != null) Modifier.calledWhereCut(called, alone = false) else Modifier
    val inner: @Composable () -> Unit = {
        CompositionLocalProvider(LocalOnCard provides true) { Column(Modifier.fillMaxWidth().then(name).padding(padding), content = content) }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = marked,
            shape = shape,
            color = color,
            border = border,
        ) { inner() }
    } else {
        Surface(
            modifier = marked,
            shape = shape,
            color = color,
            border = border,
        ) { inner() }
    }
}

/**
 * Whether what is drawn lies on a card: [AppCard] provides it, and so does every other surface in the card's colour. A
 * small fill of its own takes its tone by it ([fillApart]).
 */
val LocalOnCard = staticCompositionLocalOf { false }

/**
 * The fill of something small that has to stand apart from what it lies on, a label's chip, a placeholder, a bar's
 * track or a note: on a card the muted tone, under the card's colour; off a card, on the ground, in a window or a dialog,
 * the bright one (surfaceBright), which in light is the card's white. The muted tone is too near the light ground to
 * stand apart from it, and a fill dark enough to would take the primary colour's text under AA.
 */
@Composable
fun fillApart(): Color = if (LocalOnCard.current) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceBright
