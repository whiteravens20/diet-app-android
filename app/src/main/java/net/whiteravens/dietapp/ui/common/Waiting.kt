// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.saidByItself

/** How long a wait lasts before it is said: an answer sooner than that changes nothing on the screen. As the web says it. */
const val WAIT_SAID_AFTER_MS = 300L

/** Whether [active] has held for [millis]: a wait said only once it lasts long enough to notice. False again at once. */
@Composable
fun rememberShownAfter(active: Boolean, millis: Long = WAIT_SAID_AFTER_MS): Boolean {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        shown = false
        if (active) {
            delay(millis)
            shown = true
        }
    }
    return active && shown
}

/** What a choice says under it while what it asked for lasts: a turning ring, and the word, which a screen reader reads out. */
@Composable
fun Waiting(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Turning()
        Text(label, modifier = Modifier.saidByItself(label))
    }
}

/**
 * What a button says while what it asked for lasts, once [waiting]: the ring in place of its [words], which keep their
 * room, so that neither the button nor those beside it move; a screen reader reads out [label].
 */
@Composable
fun WaitingIn(waiting: Boolean, label: String, words: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        Box(if (waiting) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier) { words() }
        if (waiting) {
            // In the colour of the app, not the faded one of a button that waits: the ring alone says the wait.
            Turning(
                Modifier.saidByItself(label).semantics { contentDescription = label },
                MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** The ring in the place of a button's [words] while what it asked for lasts; a screen reader still calls the button by them. */
@Composable
fun RingFor(words: String, color: Color) =
    CircularProgressIndicator(Modifier.size(18.dp).semantics { contentDescription = words }, color = color, strokeWidth = 2.dp)

/** A ring that turns while something lasts, over the faint whole of it, in [color]. */
@Composable
private fun Turning(modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    CircularProgressIndicator(modifier.size(16.dp), color = color, strokeWidth = 2.dp, trackColor = color.copy(alpha = 0.24f))
}
