// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.PantryRow
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.boxOf
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.keyboardOpen
import net.whiteravens.dietapp.testing.opening
import net.whiteravens.dietapp.testing.swipeToItsStart
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.screens.pantry.PantryRowSheet
import net.whiteravens.dietapp.ui.screens.pantry.RowItem
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemRow
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemSheet
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The rows of the pantry and of a shopping list, which carry no buttons: a row of the pantry opens what can be done with
 * it on a press and is taken out by a swipe, which who hears the screen has as an action of the row; a row of a list is
 * ticked by a press, and the sign at its end opens its amounts.
 */
@RunWith(AndroidJUnit4::class)
class OpeningRowsTest {
    @get:Rule
    val compose = createComposeRule()

    private val oats = PantryRow("oats", "oats", "Rolled oats", "grains", 420.0, "g", null)

    private val oatsRow = opening(text(R.string.pantry_change_of, "Rolled oats"))

    private val milk = ShoppingItem(
        id = "milk",
        name = "Whole milk",
        totalQuantity = 1000.0,
        toBuyQuantity = 700.0,
        unit = "ml",
        displayUnit = "ml",
        atHome = 300.0,
        purchasedQuantity = null,
        pantryBestBefore = null,
        estimatedCalories = 610.0,
        packs = null,
        checked = false,
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { DietAppTheme { Column(Modifier.padding(16.dp)) { content() } } }
        compose.waitForIdle()
    }

    /** Where the pantry's row begins, from the left of the screen. */
    private fun rowsStart(): Float = compose.onNode(oatsRow).fetchSemanticsNode().boundsInRoot.left

    @Test
    fun aRowOfThePantryOpensOnAPressAndIsTakenOutByASwipeOverHalfOfItAndNotByAShortOne() {
        var opened = 0
        var removed = 0
        show { RowItem(oats, number = null, waiting = false, added = false, enabled = true, onOpen = { opened++ }, onRemove = { removed++ }) }
        val start = rowsStart()

        compose.onNode(oatsRow).performClick()
        assertEquals(1, opened)

        // Let go of after a seventh of its width: it goes back, and nothing is taken out or opened.
        compose.onNode(oatsRow).swipeToItsStart(0.15f)
        compose.waitForIdle()
        assertEquals(start, rowsStart(), 1f)
        assertEquals(0, removed)
        assertEquals(1, opened)

        compose.onNode(oatsRow).swipeToItsStart(0.7f)
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertEquals("taken out once, however long it is still there", 1, removed)
        assertEquals(1, opened)
    }

    @Test
    fun howFarARowWasDrawnTakesItOutAndNotHowFast() {
        var removed = 0
        show { RowItem(oats, number = null, waiting = false, added = false, enabled = true, onOpen = {}, onRemove = { removed++ }) }
        val start = rowsStart()
        fun drawn(vararg steps: Float, rest: Long = 0, trembles: Int = 0) {
            compose.onNode(oatsRow).performTouchInput {
                down(Offset(width * 0.95f, centerY))
                for (step in steps) moveBy(Offset(-width * step, 0f), 16)
                advanceEventTime(rest)
                repeat(trembles) { moveBy(Offset(1f, 0f), 16) }
                up()
            }
            compose.waitForIdle()
        }

        // A quick short stroke, as of a gesture back that began beside the edge of the screen.
        compose.onNode(oatsRow).swipeToItsStart(0.3f, millis = 60)
        compose.waitForIdle()
        assertEquals("a quick short stroke", 0, removed)
        assertEquals(start, rowsStart(), 1f)

        // Drawn past the mark, and let go of on the way back.
        drawn(0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.05f, -0.03f, -0.03f, -0.03f)
        assertEquals("a finger on its way back", 0, removed)
        assertEquals(start, rowsStart(), 1f)

        // Held past the mark, and let go of at rest.
        drawn(0.1f, 0.1f, 0.1f, 0.1f, 0.07f, rest = 400)
        assertEquals("a finger at rest past the mark", 1, removed)

        // The same, the finger trembling a little towards the row's place as it is lifted.
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertEquals(start, rowsStart(), 1f)
        drawn(0.1f, 0.1f, 0.1f, 0.1f, 0.07f, rest = 400, trembles = 6)
        assertEquals("a finger that trembled past the mark", 2, removed)
    }

    @Test
    fun aRowThatIsStillThereAfterItsSwipeComesBackToItsPlace() {
        // As where the pantry could not be told to take it out: the row stays, and must not stay out of sight.
        show { RowItem(oats, number = null, waiting = false, added = false, enabled = true, onOpen = {}, onRemove = {}) }
        val start = rowsStart()

        compose.onNode(oatsRow).swipeToItsStart(0.7f)
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()

        assertEquals(start, rowsStart(), 1f)
    }

    @Test
    fun whatASwipeDoesIsAnActionOfTheRowForWhoHearsTheScreenAndTheSwipesOwnWordsAreNotReadWithEveryRow() {
        var removed = 0
        show { RowItem(oats, number = null, waiting = false, added = false, enabled = true, onOpen = {}, onRemove = { removed++ }) }

        // Under a row in its place there is no "Delete" to be read out.
        compose.onNodeWithText(text(R.string.common_delete)).assertDoesNotExist()
        val actions = compose.onNode(oatsRow).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(listOf(text(R.string.pantry_remove_of, "Rolled oats")), actions.map { it.label })
        compose.runOnUiThread { assertTrue(actions.single().action()) }
        assertEquals(1, removed)
    }

    @Test
    fun whatWasPutInAndWaitsToBeSentCanOnlyBeTakenOutUntilTheServerHasIt() {
        var removed = 0
        var opened by mutableStateOf(true)
        show {
            if (opened) {
                PantryRowSheet(oats, number = null, added = true, enabled = true, onChange = {}, onRemove = { removed++ }, onFreeze = {}, onClosed = { opened = false })
            }
        }

        compose.onNode(hasShownText(text(R.string.pantry_changed_once_sent))).assertExists()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        for (button in listOf(R.string.common_save, R.string.pantry_freeze)) {
            compose.onNode(hasText(text(button)) and hasClickAction()).assertDoesNotExist()
        }

        compose.onNode(hasText(text(R.string.common_delete)) and hasClickAction()).performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, removed)
    }

    @Test
    fun whatIsTypedWaitsToBeSavedWhileSomethingElseOfThePantryIsBeingChanged() {
        var enabled by mutableStateOf(true)
        show {
            PantryRowSheet(oats, number = null, added = false, enabled = enabled, onChange = {}, onRemove = {}, onFreeze = {}, onClosed = {})
        }
        val amount = hasContentDescription(text(R.string.pantry_quantity_of, "Rolled oats"))
        val save = hasText(text(R.string.common_save)) and hasClickAction()
        // Nothing typed yet: nothing to save.
        compose.onNode(save).assertIsNotEnabled()
        compose.onNode(amount).performTextReplacement("300")
        compose.onNode(save).assertIsEnabled()

        enabled = false
        compose.waitForIdle()
        compose.onNode(save).assertIsNotEnabled()
        // The field is typed in all the same: one that stopped taking what is typed would close the keyboard.
        compose.onNode(amount).assertIsEnabled()
        compose.onNode(amount).performTextReplacement("350")

        enabled = true
        compose.waitForIdle()
        compose.onNode(save).assertIsEnabled()
        compose.onNode(amount).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("350")))
    }

    @Test
    fun theKeyboardGoesDownTogetherWithTheSheetThatWasSaved() {
        anAmountIsTyped()

        // The clock stands still a few frames on, so that the sheet has only begun to go.
        compose.mainClock.autoAdvance = false
        compose.onNode(hasText(text(R.string.common_save)) and hasClickAction()).performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        compose.waitUntil(10_000) { !keyboardOpen() }
        compose.onNode(isDialog()).assertExists()
    }

    @Test
    fun aSheetDrawnDownByItsHandleStaysUnderTheFingerAndGoesOnceItIsLetGoOf() = aSheetIsDrawnDownFrom(24.dp)

    @Test
    fun aSheetDrawnDownByItsTitleStaysUnderTheFingerAndGoesOnceItIsLetGoOf() = aSheetIsDrawnDownFrom(62.dp)

    /**
     * A sheet with the keyboard over it, drawn down more than half of its way by a finger that begins [below] its top and
     * rests there. The library moves a sheet drawn by its handle and one drawn by what it holds each in a way of its own.
     */
    private fun aSheetIsDrawnDownFrom(below: Dp) {
        val closed = anAmountIsTyped()
        val sheet = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        fun top() = sheet.fetchSemanticsNode().positionInRoot.y
        val opened = top()
        var drawn = 0f

        sheet.performTouchInput {
            drawn = height * 0.56f
            down(Offset(centerX, below.toPx()))
            // The first of a finger's way, its slop, moves nothing.
            repeat(20) { moveBy(Offset(0f, (viewConfiguration.touchSlop + drawn) / 20), 16) }
        }
        compose.waitForIdle()
        // Long enough for a keyboard to go, and for the sheet to grow shorter by the room it had for it.
        Thread.sleep(1_500)
        compose.waitForIdle()
        assertEquals("as far down as the finger that rests on it", drawn, top() - opened, 2f)
        sheet.performTouchInput {
            advanceEventTime(400)
            up()
        }

        compose.waitUntil(10_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, closed())
        compose.waitUntil(10_000) { !keyboardOpen() }
    }

    /** A sheet of the pantry with an amount typed in and the keyboard over it; says how often it was closed. */
    private fun anAmountIsTyped(): () -> Int {
        var closed = 0
        var opened by mutableStateOf(true)
        show {
            if (opened) {
                PantryRowSheet(oats, number = null, added = false, enabled = true, onChange = {}, onRemove = {}, onFreeze = {}, onClosed = { closed++; opened = false })
            }
        }
        val amount = hasContentDescription(text(R.string.pantry_quantity_of, "Rolled oats"))
        compose.onNode(amount).performClick()
        compose.awaitTheKeyboard()
        assertTrue("the keyboard came with the field", keyboardOpen())
        compose.onNode(amount).performTextReplacement("300")
        compose.waitForIdle()
        return { closed }
    }

    @Test
    fun aPressOfAListsRowOpensItsAmountsAndOfItsBoxAloneTicksIt() {
        val sent = mutableListOf<RowChange>()
        var opened = 0
        show { ShoppingItemRow(milk, busy = false, readOnly = false, waiting = false, onChange = { sent += it }, onOpen = { opened++ }) }

        // As a row of the pantry does: at its name, in its middle and at the sign at its end alike.
        val row = compose.onNode(hasText("Whole milk") and opening(text(R.string.shopping_amounts_of, "Whole milk")))
        for (at in listOf(0.02f, 0.5f, 0.98f)) row.performTouchInput { click(percentOffset(at, 0.5f)) }
        assertEquals(3, opened)
        assertEquals(emptyList<RowChange>(), sent)

        val box = compose.onNode(boxOf("Whole milk"))
        box.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        box.performClick()
        assertEquals("the tick is sent alone", listOf(RowChange(checked = true)), sent)
        assertEquals(3, opened)
    }

    @Test
    fun whatIsLeftToBuyFollowsTheAmountsAsTheyAreTyped() {
        show { ShoppingItemSheet(milk, busy = false, readOnly = false, onChange = {}, onClosed = {}) }
        fun line(left: Int) = hasShownText(text(R.string.shopping_needed_and_left, text(R.string.amount_ml, "1000"), text(R.string.amount_ml, left.toString())))
        compose.onNode(line(700)).assertExists()

        compose.onNode(hasText(text(R.string.shopping_at_home_field)) and hasSetTextAction()).performTextReplacement("400")
        compose.onNode(hasText(text(R.string.shopping_bought_field)) and hasSetTextAction()).performTextReplacement("500")
        compose.waitForIdle()

        compose.onNode(line(100)).assertExists()
    }

    @Test
    fun whatIsTypedOfAListsRowStaysWhenThePhoneIsTurnedUnlessTheServerChangedTheRowMeanwhile() {
        var turned = 0
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            DietAppTheme {
                // The second turn finds the row changed on another device: 250 ml at home, not 300.
                ShoppingItemSheet(if (turned < 2) milk else milk.copy(atHome = 250.0), busy = false, readOnly = false, onChange = {}, onClosed = {})
            }
        }
        val home = hasText(text(R.string.shopping_at_home_field)) and hasSetTextAction()
        fun holds(amount: String) = compose.onNode(home).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(amount)))
        holds("300")
        compose.onNode(home).performTextReplacement("400")

        turned = 1
        restoration.emulateSavedInstanceStateRestore()
        holds("400")

        turned = 2
        restoration.emulateSavedInstanceStateRestore()
        holds("250")
    }
}
