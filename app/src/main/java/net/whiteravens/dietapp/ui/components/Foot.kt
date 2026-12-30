// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R

/**
 * What stands over the foot of a screen, one card above another, so that none lies over the next: what a change came to
 * is seen from wherever it was pressed, and nothing of the screen moves to make room for it. [onHeight] is told how
 * high the cards stand: the list under them ends that much higher, and nothing of it stays covered.
 */
@Composable
fun BoxScope.Foot(onHeight: (Int) -> Unit = {}, cards: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.align(Alignment.BottomCenter).padding(16.dp).onSizeChanged { onHeight(it.height) },
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = cards,
    )
}

/**
 * What a change came to ([ok]) or why it was not made, at the foot of the screen, until it is put away or the next one is
 * asked for; [way] is what can be done about it.
 */
@Composable
fun OutcomeCard(text: String, onClose: () -> Unit, ok: Boolean = false, way: @Composable (() -> Unit)? = null) {
    val ink = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (ok) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.errorContainer,
        contentColor = ink,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp).saidByItself(text)) {
            // The button goes under the words where they need the line, as with a large font.
            NameAndTrail(name = { Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp)) }) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.common_close), color = ink) }
            }
            way?.invoke()
        }
    }
}
