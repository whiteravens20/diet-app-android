// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.assertAboveTheNavigationBar
import net.whiteravens.dietapp.testing.dayChange
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

/**
 * A plan's day and its history: portions held say so on their meals, on the day made again and on the day off its
 * target; a portion let go sizes the day, and the card after that change says that the shopping list stopped matching
 * the plan, with the way to it; the day's history tells what holds the day and its changes, lets every hold go, and is
 * opened from the card, from the day's link beside its diary and from the diary.
 */
@RunWith(AndroidJUnit4::class)
class DayHistoryTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    /** What is clickable in the window in front: the same words may stand on the screen under it. */
    private fun inTheWindow(words: String): SemanticsMatcher = hasText(words) and hasClickAction() and hasAnyAncestor(isDialog())

    private fun waitForTheHistory() {
        screen.waitUntil(20_000) {
            screen.onAllNodes(hasText(text(R.string.history_changes_title)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun aDayHeldAsChosenIsLetGoMealByMealAndItsHistoryTellsIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val planId = Instance.newPlan(account, profileId, days = 3)
        // Today over its target as the user chose it: the portions a sizing moved came back, held; the list made then
        // matches the plan until one of them moves.
        assumeTrue("the entry sized no meal of the day", Instance.todayOverAsChosen(account, profileId, planId) > 0)
        val held = Instance.heldMeals(account, planId)
        assertTrue("a portion put back is held", held.isNotEmpty())
        Instance.newShoppingList(account, planId, LocalDate.now(), LocalDate.now().plusDays(2))
        screen.startSignedIn(account)

        // The plan: each meal held says so beside its name.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.onNode(hasText(text(R.string.overview_open)) and hasClickAction()).performScrollTo().performClick()
        screen.scrollTo(hasText(text(R.string.plans_held_chip)))
        screen.keepScreenshot("history-portions-held")

        // The day made again says first that its held meals go too.
        screen.dayChange(text(R.string.plans_change_day))
        screen.waitForText(text(R.string.plans_reroll_held_day))
        screen.onNode(hasText(shown(text(R.string.plans_reroll_held_day))) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("history-a-held-day-made-again")
        screen.onNode(inTheWindow(text(R.string.common_cancel))).pressInSight()

        // Its mark asks what to do: sizing the day stays there, off, and says a hold has to come off first.
        val over = hasText(text(R.string.plans_day_over)) and hasClickAction()
        screen.scrollTo(over)
        screen.onNode(over).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.plans_resize_day)) and hasAnyAncestor(isDialog())).assertIsNotEnabled()
        screen.onNode(hasText(shown(text(R.string.history_held_off))) and hasAnyAncestor(isDialog())).assertExists()
        screen.keepScreenshot("history-a-held-day-off-its-target")
        screen.onNode(inTheWindow(text(R.string.common_close))).pressInSight()

        // A meal's portion let go from its changes: the day is sized with it, and the card says that the list no longer
        // matches the plan, with the way to it.
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), held.first()))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.waitForText(text(R.string.plans_release_portion))
        screen.keepScreenshot("history-a-meal-menu-with-its-lock")
        screen.onNodeWithText(text(R.string.plans_release_portion)).performClick()
        val list = text(R.string.plans_effect_open_list)
        // The way to it is a link at the end of the list's sentence.
        screen.waitUntil(30_000) { screen.onAllNodes(hasText(list, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("history-the-card-after-a-change")
        // The card stands above the system's navigation bar, its edge with it: the plan's screen has no tabs under it.
        screen.assertAboveTheNavigationBar(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and
                hasAnyDescendant(hasText(text(R.string.plans_rebalance_dismiss))),
        )

        // The history from the card: the hold taken off is its latest change, and the holds left are named.
        clickTheCardsHistory()
        waitForTheHistory()
        screen.waitForText(text(R.string.history_cause_released))
        screen.keepScreenshot("history-the-window-from-the-card")
        screen.onNode(inTheWindow(text(R.string.history_release))).performScrollTo()
        screen.keepScreenshot("history-the-window-its-ways")
        screen.onNode(hasText(text(R.string.history_cause_undo)) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("history-the-window-its-changes")

        // Every hold left taken off from it: the day is sized again, and its portions can be held as they are once more.
        screen.onNode(inTheWindow(text(R.string.history_release))).pressInSight()
        screen.waitForTheApi(30_000) { Instance.heldMeals(account, planId).isEmpty() }
        screen.waitUntil(30_000) { screen.onAllNodes(inTheWindow(text(R.string.history_keep))).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(inTheWindow(text(R.string.common_close))).pressInSight()

        // The day's links in sight: its diary and its history. A change made from the history put the card away.
        val history = hasText(text(R.string.plans_history_link)) and hasClickAction()
        screen.scrollTo(history)
        screen.onNode(history).performScrollTo()
        screen.keepScreenshot("history-the-days-links")

        // From the diary of today, beside the way to its plan.
        screen.onNode(hasText(text(R.string.plans_open_diary)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForScreen(text(R.string.diary_title))
        val fromTheDiary = hasText(text(R.string.plans_history_link)) and hasClickAction()
        screen.scrollTo(fromTheDiary)
        screen.keepScreenshot("history-the-diarys-link")
        screen.onNode(fromTheDiary).performScrollTo().performClick()
        waitForTheHistory()
        screen.waitForText(text(R.string.history_open_in_plan))
        screen.keepScreenshot("history-the-window-from-the-diary")
    }

    /** The card's own "Historia dnia": the day's link under the card has the same words. */
    private fun clickTheCardsHistory() {
        val dismiss = screen.onNode(hasText(text(R.string.plans_rebalance_dismiss)) and hasClickAction()).fetchSemanticsNode()
        val links = screen.onAllNodes(hasText(text(R.string.plans_history_link)) and hasClickAction()).fetchSemanticsNodes()
        // The card's link stands on the card's last row, beside "Zamknij", the lowest of them on the screen.
        val card = links.minBy { kotlin.math.abs(it.boundsInRoot.top - dismiss.boundsInRoot.top) }
        screen.onAllNodes(hasText(text(R.string.plans_history_link)) and hasClickAction())[links.indexOf(card)].performClick()
    }
}
