// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.GoingRow
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The rows of a list under a height that changes: a fold that opens in the card above them, a row of that card that
 * goes. In every frame they stand right under the card, and once its height has settled they move to their places in a
 * motion of their own again.
 */
@RunWith(AndroidJUnit4::class)
class ListMotionTest {
    @get:Rule
    val compose = createComposeRule()

    /** Whether the card shows what opens and closes in it. */
    private var here by mutableStateOf(false)

    /** The rows under the card. */
    private var rows by mutableStateOf(listOf("first", "second", "third"))

    /** Shows a card with a heading and [part] under it, and the rows, every one of them moving as a list's row. */
    private fun show(part: @Composable (here: Boolean, content: @Composable () -> Unit) -> Unit) {
        compose.setContent {
            DietAppTheme {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(APART)) {
                    item(key = "card") {
                        RowMotion {
                            Column(Modifier.testTag("card").fillMaxWidth()) {
                                Box(Modifier.height(40.dp))
                                part(here) { Box(Modifier.height(120.dp)) }
                            }
                        }
                    }
                    items(rows, key = { it }) { row -> RowMotion { Box(Modifier.testTag(row).fillMaxWidth().height(50.dp)) } }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun place(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** What [seen] says in each frame of the half a second after [change], which is longer than any motion of a list. */
    private fun <T> frameByFrame(change: () -> Unit, seen: () -> T): List<T> {
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread(change)
        return List(32) {
            compose.mainClock.advanceTimeByFrame()
            seen()
        }
    }

    /** The first row stands [APART] from the card in every frame in which the card's height changes, one way and back. */
    private fun goesAlong(part: @Composable (here: Boolean, content: @Composable () -> Unit) -> Unit) {
        show(part)
        val apart = with(compose.density) { APART.toPx() }
        for (shown in listOf(true, false)) {
            val frames = frameByFrame({ here = shown }) { place("card") to place("first") }
            val heights = frames.map { (card, _) -> card.height }
            assertTrue("the height changes frame by frame: $heights", heights.distinct().size > 5)
            frames.forEachIndexed { frame, (card, first) ->
                assertEquals("frame $frame of ${if (shown) "opening" else "closing"}, $card over $first", apart, first.top - card.bottom, 1f)
            }
        }
    }

    @Test
    fun whatStandsUnderAFoldGoesAlongWithItAsItOpensAndCloses() = goesAlong { here, content -> FoldBody(here, content = content) }

    @Test
    fun whatStandsUnderARowThatGoesClosesUpWithTheGapAndMakesWayAsTheRowComesBack() = goesAlong { here, content -> GoingRow(here, content) }

    @Test
    fun onceTheHeightHasSettledARowMovesToItsPlaceInAMotionOfItsOwn() {
        show { here, content -> FoldBody(here, content = content) }
        here = true
        compose.waitForIdle()
        val from = place("second").top

        val tops = frameByFrame({ rows = rows - "first" }) { place("second").top }

        val to = tops.last()
        assertEquals("it stands where the row above it stood", from - with(compose.density) { (50.dp + APART).toPx() }, to, 2f)
        assertTrue("on its way through the places between $from and $to: $tops", tops.distinct().count { it > to + 1 && it < from - 1 } > 5)
    }

    private companion object {
        /** How far apart the list sets what stands in it. */
        val APART = 12.dp
    }
}
