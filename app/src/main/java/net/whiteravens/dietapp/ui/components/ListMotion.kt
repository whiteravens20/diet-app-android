// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import net.whiteravens.dietapp.ui.theme.Motion

/** How many heights on the screen are changing right now: a fold's as it opens or closes, a row's as it goes or comes back. */
private var heightsChanging by mutableIntStateOf(0)

/**
 * A row of a list as it comes, goes and moves: it fades in where it is added, fades out where it is taken away, and
 * the rows around it move to their places, each in the motion of a row, rather than jumping. While a height above it
 * changes, it goes along right under it: a motion of its own would begin again at every frame, and the row would trail
 * behind.
 */
@Composable
fun LazyItemScope.RowMotion(content: @Composable () -> Unit) {
    Box(
        Modifier.animateItem(
            fadeInSpec = Motion.row(),
            placementSpec = if (heightsChanging == 0) Motion.row() else null,
            fadeOutSpec = Motion.row(),
        ),
    ) { content() }
}

/**
 * A row inside a card as it goes and as it is taken back ([here]): the gap it leaves closes behind it, and opens again,
 * in the same motion.
 */
@Composable
fun GoingRow(here: Boolean, content: @Composable () -> Unit) = ChangingHeight(here, Motion.row(), Motion.row()) { Column { content() } }

/**
 * [content] while it is [here]: its height opens and closes in the motion [size], and it fades in and out in the motion
 * [fade]. The rows of a list go along with the height ([RowMotion]).
 */
@Composable
internal fun ChangingHeight(
    here: Boolean,
    size: FiniteAnimationSpec<IntSize>,
    fade: FiniteAnimationSpec<Float>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = here,
        modifier = modifier,
        enter = expandVertically(size) + fadeIn(fade),
        exit = shrinkVertically(size) + fadeOut(fade),
    ) {
        CountedWhileItChanges()
        content()
    }
}

/** Counts a height among those that change, for as long as it does. */
@Composable
private fun AnimatedVisibilityScope.CountedWhileItChanges() {
    if (transition.isRunning) {
        DisposableEffect(Unit) {
            heightsChanging++
            onDispose { heightsChanging-- }
        }
    }
}
