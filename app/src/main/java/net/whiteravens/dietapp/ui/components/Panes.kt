// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How wide a list stands beside what is open of it, in a wide window: Material's width of a pane. */
val LIST_PANE = 360.dp

/**
 * [start] with [end] beside it, a line between them, each scrolling on its own: [start] as wide as [startWidth], or as
 * wide as [end] where none is given, and [end] in the rest. Without [end], [start] has the whole width, in the same
 * place: what it keeps of itself, such as how far it is scrolled, stays when [end] comes or goes with the window's
 * width.
 */
@Composable
fun Panes(start: @Composable () -> Unit, end: (@Composable () -> Unit)?, startWidth: Dp? = null) {
    Row(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .then(if (end != null && startWidth != null) Modifier.width(startWidth) else Modifier.weight(1f))
                .fillMaxHeight(),
        ) { start() }
        if (end != null) {
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.weight(1f).fillMaxHeight()) { end() }
        }
    }
}

/** What an empty pane beside a list says: [text], on what opens there. */
@Composable
fun NothingOpen(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
