// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import net.whiteravens.dietapp.ui.common.hearsPresses
import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu

/**
 * A window over the screen with a question, a form or a list in it: Material's, which says when it is pressed
 * ([hearsPresses]). A window hears of its own touches alone, and what is read while it is open would move its buttons
 * away under a finger. Every screen opens its windows through these, and a test of the sources sees that none opens one
 * that says nothing of a press.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    MaterialAlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.hearsPresses(),
        dismissButton = dismissButton,
        title = title,
        text = text,
        properties = properties,
    )
}

/** A menu at what opens it: Material's, at its top each time it opens ([menuScroll]), which says when it is pressed as a window does. */
@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    MaterialDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.hearsPresses(),
        scrollState = menuScroll(expanded),
        content = content,
    )
}
