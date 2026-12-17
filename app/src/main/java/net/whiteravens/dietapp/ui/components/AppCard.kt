// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.ui.theme.LocalEatenColors

/**
 * The card all screen content sits on: the card's surface (surfaceContainerLow), large radius, parted from the ground
 * by its tone alone, with no edge and no shadow (the web keeps its bordered cards; the app parts by tone, as Material
 * does). An [eaten] card says what the day has eaten: tinted apart from the plan's, as the web's `bg-eaten-soft`.
 * Beside what is open of its list, in a wide window, [chosen] says whether the card is the one open, which is marked
 * with an edge in the primary colour; null elsewhere.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    eaten: Boolean = false,
    chosen: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val tint = LocalEatenColors.current
    val color = when {
        chosen == true -> MaterialTheme.colorScheme.secondaryContainer
        eaten -> tint.soft
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (chosen == true) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
    val marked = if (chosen != null) modifier.semantics { selected = chosen } else modifier
    val inner: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(12.dp), content = content)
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
