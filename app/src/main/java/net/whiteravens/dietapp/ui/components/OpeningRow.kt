// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import net.whiteravens.dietapp.R
import kotlin.math.roundToInt

/** The room a card of rows that open leaves at their sides, kept by the rows themselves: a press covers the whole width. */
val ROW_SIDE = 12.dp

/** How much of its width a row is drawn by before letting go takes it away, and the most that is in a wide window. */
private const val SWIPED_PART = 0.4f
private val SWIPED_MOST = 160.dp

/** How far in a second a finger goes that takes the row back: one that goes slower only trembled as it was lifted. */
private val ON_ITS_WAY_BACK = 50.dp

/** How long after it was swiped away a row that is still here is taken for one that stays. */
private const val STAYS_AFTER_MILLIS = 500L

/**
 * A row of a card that a press opens, over the whole width of the card, whose own room at the sides is then left out
 * ([AppCard]'s padding). What the press does is [opens], and the row is [called] so where the screen cuts it, said to who
 * hears the screen.
 */
@Composable
fun OpeningRow(called: String, opens: String, onOpen: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = opens, onClick = onOpen)
            .calledWhereCut(called)
            .heightIn(min = 48.dp)
            .padding(horizontal = ROW_SIDE, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
        content = content,
    )
}

/** The sign that a row opens, at the end of its line. Where it is pressed apart from the row, it says what it opens. */
@Composable
fun OpensSign(description: String? = null) {
    Icon(
        AppIcons.KeyboardArrowRight,
        contentDescription = description,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        // The drawing keeps room of its own at its sides: moved over by it, its tip ends where the lines of the card end.
        modifier = Modifier.padding(start = 4.dp).size(20.dp).offset(x = 6.dp),
    )
}

/**
 * A row that a swipe towards its start takes away, over a ground that says so; let go of sooner, it goes back. It is
 * taken away by [onAway], and a row that is still here a moment later comes back to its place.
 *
 * How far the row was drawn decides, and not how fast ([ByHowFar]). That it was swiped away is not kept with the
 * screen: the only row of a card, taken back, would be shown as swiped away still, and be taken away again by itself.
 * Everything a swipe does has to be there without it as well: it cannot be made by everybody, and nothing on the row
 * shows it.
 */
@Composable
fun SwipedAway(onAway: () -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val most = with(density) { SWIPED_MOST.toPx() }
    val back = with(density) { ON_ITS_WAY_BACK.toPx() }
    // Whether the row is away: then it lies as far to its start as it is wide.
    val state = remember { AnchoredDraggableState(false) }
    val settling = AnchoredDraggableDefaults.flingBehavior(state, positionalThreshold = { width -> minOf(width * SWIPED_PART, most) })
    val away by rememberUpdatedState(onAway)
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.filter { it }.collect {
            away()
            delay(STAYS_AFTER_MILLIS)
            state.animateTo(false)
        }
    }
    // Under a row in its place there is no ground: its words would be read out with every row, and nobody sees them.
    val uncovered by remember(state) { derivedStateOf { state.drawnBy() != 0 } }
    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                state.updateAnchors(
                    DraggableAnchors {
                        false at 0f
                        true at -size.width.toFloat()
                    },
                )
            }
            .anchoredDraggable(state, Orientation.Horizontal, enabled = !state.settledValue, flingBehavior = remember(settling, back) { ByHowFar(settling, back) }),
    ) {
        if (uncovered) {
            Row(
                Modifier.matchParentSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.common_delete), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        // In the card's own colour: the ground under the row shows only where the row was.
        Box(Modifier.offset { IntOffset(state.drawnBy(), 0) }.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) { content() }
    }
}

/** How far the row is from its place now, in whole pixels; none before it is laid out. */
private fun AnchoredDraggableState<Boolean>.drawnBy(): Int = offset.takeUnless { it.isNaN() }?.roundToInt() ?: 0

/**
 * Settles a row where how far it was drawn says. The library goes by the finger's speed first, and a quick short stroke,
 * as of a gesture back that began beside the screen's edge, would take the row away. Here a finger on its way back, at
 * [back] pixels a second at least, keeps its speed, and every other one is let go of as if slowly towards the start.
 */
private class ByHowFar(private val settling: FlingBehavior, private val back: Float) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
        with(settling) { performFling(if (initialVelocity >= back) initialVelocity else SLOWLY_AWAY) }
}

/** The way of the finger towards the row's start, in pixels a second, and next to no speed. */
private const val SLOWLY_AWAY = -1f
