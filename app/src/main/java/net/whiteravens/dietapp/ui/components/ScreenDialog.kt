// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.whiteravens.dietapp.ui.common.hearsPresses

/**
 * A window over the whole screen, for work with more to it than a question. It keeps clear of the
 * system's bars and of an open keyboard, which shortens it rather than pushing it up under the
 * status bar. While it [holds], a change it asked for on its way, it is not put away: what comes of the
 * change is the window's to hand on to the screen under it.
 */
@Composable
fun ScreenDialog(onDismiss: () -> Unit, holds: Boolean = false, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = { if (!holds) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(
            Modifier.fillMaxSize().hearsPresses().windowInsetsPadding(WindowInsets.safeDrawing),
            color = MaterialTheme.colorScheme.background,
        ) {
            // A window lies on no card, whatever composed it: its small fills take the tone off a card (fillApart).
            CompositionLocalProvider(LocalOnCard provides false, content = content)
        }
    }
}
