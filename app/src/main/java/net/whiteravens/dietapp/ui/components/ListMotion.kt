// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.whiteravens.dietapp.ui.theme.Motion

/**
 * A row of a list as it comes, goes and moves: it fades in where it is added, fades out where it is taken away, and
 * the rows around it move to their places, each in the motion of a row, rather than jumping.
 */
@Composable
fun LazyItemScope.RowMotion(content: @Composable () -> Unit) {
    Box(Modifier.animateItem(fadeInSpec = Motion.row(), placementSpec = Motion.row(), fadeOutSpec = Motion.row())) { content() }
}
