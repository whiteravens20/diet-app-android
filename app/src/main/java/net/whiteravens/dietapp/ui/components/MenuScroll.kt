// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * The scroll of a menu, at its top each time the menu opens. Material's menu keeps its scroll between openings: a long
 * one, as a large font makes a menu of a meal's changes, opened again showed the end it was last scrolled to and hid its
 * first items.
 */
@Composable
fun menuScroll(expanded: Boolean): ScrollState {
    val scroll = rememberScrollState()
    LaunchedEffect(expanded) { if (expanded) scroll.scrollTo(0) }
    return scroll
}
