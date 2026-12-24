// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What scrolls goes along with a fold that a press opens in it: by as much as the fold needs to be seen, and no further
 * than until its line stands at the top. A fold that fits, one that closes and one the screen opens by itself move
 * nothing. In a list and in a column that scrolls alike, also where the fold is the last thing on it, holds another one, or
 * is still being read.
 */
@RunWith(AndroidJUnit4::class)
class GoingAlongTest {
    @get:Rule
    val compose = createComposeRule()

    private var open by mutableStateOf(false)
    private var body by mutableStateOf(0.dp)

    /**
     * Shows a fold whose line stands [BEFORE] from the top of [SEEN]. It holds [first] and, after that, something [tall];
     * [under] it is what the screen goes on for, a long way where nothing else is said.
     */
    private fun show(tall: Dp, inAList: Boolean, under: Dp = SEEN * 2, first: @Composable () -> Unit = {}) {
        open = false
        body = tall
        val fold: @Composable () -> Unit = {
            Column {
                Box(Modifier.testTag("line").fillMaxWidth().height(LINE).folds(open) { open = it })
                FoldBody(open) {
                    first()
                    Box(Modifier.testTag("body").fillMaxWidth().height(body))
                }
            }
        }
        compose.setContent {
            DietAppTheme {
                Box(Modifier.testTag("seen").fillMaxWidth().height(SEEN)) {
                    if (inAList) {
                        val list = rememberLazyListState()
                        LazyColumn(Modifier.fillMaxSize().goesAlong(list), state = list) {
                            item { Box(Modifier.height(BEFORE)) }
                            item { fold() }
                            item { Box(Modifier.height(under)) }
                        }
                    } else {
                        val scroll = rememberScrollState()
                        Column(Modifier.fillMaxSize().goesAlong(scroll).verticalScroll(scroll)) {
                            Box(Modifier.height(BEFORE))
                            fold()
                            Box(Modifier.height(under))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        assertEquals("the line stands where it was put", px(BEFORE), line(), 1f)
    }

    private fun px(size: Dp): Float = with(compose.density) { size.toPx() }

    private fun top(tag: String): Float = compose.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

    /** How far the fold's line stands from the top of what is seen. */
    private fun line(): Float = top("line") - top("seen")

    private fun press() {
        compose.onNodeWithTag("line").performClick()
        compose.waitForIdle()
    }

    /** What the fold holds comes to be [height] tall, as once something of it has been read. */
    private fun comesToHold(height: Dp) {
        compose.runOnUiThread { body = height }
        compose.waitForIdle()
    }

    /** Where the line stands once the screen went along with a fold that holds [height], less than the screen has room for. */
    private fun lineOver(height: Dp): Float = px(SEEN - height - LINE - UNDER)

    private fun aFoldTallerThanTheScreenBringsItsLineToTheTop(inAList: Boolean) {
        show(tall = SEEN * 2, inAList)

        press()

        assertEquals(0f, line(), 1f)
    }

    private fun aFoldThatNeedsLessMovesTheScreenByThatMuch(inAList: Boolean) {
        val tall = SEEN / 2
        show(tall, inAList)

        press()

        assertEquals("what it holds is seen to its end", lineOver(tall), line(), 1f)
        // Closed again, it leaves the screen where it is.
        press()
        assertEquals(lineOver(tall), line(), 1f)
    }

    @Test
    fun aFoldTallerThanTheScreenBringsItsLineToTheTopOfAList() = aFoldTallerThanTheScreenBringsItsLineToTheTop(inAList = true)

    @Test
    fun aFoldTallerThanTheScreenBringsItsLineToTheTopOfAColumn() = aFoldTallerThanTheScreenBringsItsLineToTheTop(inAList = false)

    @Test
    fun aFoldThatNeedsLessMovesAListByThatMuch() = aFoldThatNeedsLessMovesTheScreenByThatMuch(inAList = true)

    @Test
    fun aFoldThatNeedsLessMovesAColumnByThatMuch() = aFoldThatNeedsLessMovesTheScreenByThatMuch(inAList = false)

    @Test
    fun aFoldThatIsTheLastThingOfAListBringsItsLineToTheTopAsTheListGrowsWithIt() {
        show(tall = SEEN * 2, inAList = true, under = 0.dp)

        press()

        assertEquals(0f, line(), 1f)
    }

    @Test
    fun aFoldThatHoldsOneStandingOpenGoesByItsOwnLine() {
        show(tall = SEEN * 2, inAList = true) { FoldBody(open = true) { Box(Modifier.height(LINE)) } }

        press()

        assertEquals(0f, line(), 1f)
    }

    @Test
    fun theScreenGoesOnAlongWithWhatIsReadForTheFoldAsItOpensAndNotWithWhatComesLater() {
        show(tall = SEEN / 4, inAList = true)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithTag("line").performClick()
        compose.mainClock.advanceTimeBy(450)
        assertEquals(lineOver(SEEN / 4), line(), 1f)

        comesToHold(SEEN / 2)
        compose.mainClock.advanceTimeBy(450)
        assertEquals(lineOver(SEEN / 2), line(), 1f)

        compose.mainClock.advanceTimeBy(1_000)
        comesToHold(SEEN * 2)
        compose.mainClock.advanceTimeBy(450)
        assertEquals("someone may be reading by then", lineOver(SEEN / 2), line(), 1f)
    }

    @Test
    fun aFingerThatScrollsHasTheScreenToItself() {
        show(tall = SEEN / 4, inAList = true)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("line").performClick()
        compose.mainClock.advanceTimeBy(450)

        // It draws the screen on and is held before it lets go, so that nothing of the scroll goes on after it.
        compose.onNodeWithTag("seen").performTouchInput {
            swipeWithVelocity(Offset(centerX, (LINE * 3).toPx()), Offset(centerX, LINE.toPx()), endVelocity = 0f, durationMillis = 200)
        }
        compose.mainClock.advanceTimeBy(50)
        val left = line()
        assertTrue("the finger moved it: $left", left < lineOver(SEEN / 4) - 1f)

        comesToHold(SEEN * 2)
        compose.mainClock.advanceTimeBy(450)
        assertEquals(left, line(), 1f)
    }

    @Test
    fun aFoldThatFitsWhereItIsMovesNothing() {
        show(tall = SEEN - BEFORE - LINE - 4.dp, inAList = true)

        press()

        assertEquals(px(BEFORE), line(), 1f)
    }

    @Test
    fun aFoldTheScreenOpensByItselfMovesNothing() {
        show(tall = SEEN * 2, inAList = true)

        compose.runOnUiThread { open = true }
        compose.waitForIdle()

        compose.onNodeWithTag("body").assertExists()
        assertEquals(px(BEFORE), line(), 1f)
    }

    @Test
    fun theScreenMovesSmoothlyWhileTheFoldOpens() {
        show(tall = SEEN * 2, inAList = true)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithTag("line").performClick()
        val lines = List(40) {
            compose.mainClock.advanceTimeByFrame()
            line()
        }

        assertEquals("$lines", 0f, lines.last(), 1f)
        assertTrue("never back: $lines", lines.zipWithNext().all { (before, after) -> after <= before + 1f })
        val onItsWay = lines.distinct().count { it > 1f && it < px(BEFORE) - 1f }
        assertTrue("through $onItsWay places on its way: $lines", onItsWay >= 8)
        // Three tenths of a second, and a few frames for the press and the last of the way.
        assertEquals("$lines", 0f, lines[24], 1f)
    }

    private companion object {
        /** The height of what is seen, of what stands before the fold, and of the fold's line. */
        val SEEN = 400.dp
        val BEFORE = 300.dp
        val LINE = 48.dp

        /** What is seen under the end of a fold the screen went along with. */
        val UNDER = 16.dp
    }
}
