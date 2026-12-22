// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.airplaneMode
import net.whiteravens.dietapp.testing.clickFirst
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.ui.common.formatDate
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.pressInSight

/**
 * What the phone keeps of a plan is there to read when the network is not, and a meal is marked
 * eaten, a meal of one's own added and a meal taken off its day without it, each sent once the
 * network is back.
 */
@RunWith(AndroidJUnit4::class)
class OfflineTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @After
    fun backOnline() = screen.airplaneMode(false)

    private companion object {
        /** Stands in the read-only text where the time goes, to be split at. */
        const val TIME = "\u0000"
    }

    @Test
    fun aPlanOpenedOnceIsReadWithoutANetworkFromTheCopyOnThePhone() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId)
        val (startDate, _) = Instance.planStart(account, planId)
        val (title, _) = Instance.firstMeal(account, planId)
        screen.signIn(account)

        // Opened once with the network: the phone keeps a copy.
        screen.openTab(text(R.string.tab_meal_plans))
        // The plan's card names the day it begins on; the list is below the calendar.
        val card = formatDate(startDate)
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(shown(title))
        // The way back is at the top of the plan, which the meals may have scrolled out of view.
        screen.pressTheBackArrow()
        screen.scrollToText(card, substring = true)

        // Opened again without it: the copy, said to be one with the time it was read, and its meals.
        screen.airplaneMode(true)
        screen.onNodeWithText(card, substring = true).performClick()
        // One line: the text before the time, with the time itself told by the clock's form alone. What still works
        // without a network opens under it at a press.
        val asOf = text(R.string.offline_cached, TIME).substringBefore(TIME)
        screen.waitForText(asOf, substring = true, timeoutMillis = 40_000)
        val said = screen.onNodeWithText(asOf, substring = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("")
        assertTrue(said, said.matches(Regex(Regex.escape(asOf) + ".*\\d{2}:\\d{2}")))
        screen.onAllNodesWithText(text(R.string.offline_plan_works)).assertCountEquals(0)
        screen.onNodeWithText(asOf, substring = true).performClick()
        screen.waitForText(text(R.string.offline_plan_works))
        screen.scrollToText(shown(title))
        screen.keepScreenshot("offline-a-plan-from-the-copy")
    }

    @Test
    fun aRecipeOfAListReadBeforeIsOpenedWithoutANetworkWithWhatTheListHolds() {
        val account = Instance.newAccount()
        val (title, ingredient) = Instance.aRecipe(account, text(R.string.api_language))
        screen.signIn(account)
        screen.openTab(text(R.string.nav_recipes))
        screen.onNodeWithText(text(R.string.recipes_search_placeholder)).performTextInput(title)
        val card = hasText(shown(title)) and hasClickAction() and !hasSetTextAction()
        val list = screen.onNode(hasScrollToNodeAction())
        screen.waitUntil(30_000) { runCatching { list.performScrollToNode(card) }.isSuccess }
        screen.putKeyboardAway()

        // The list is on the phone, the network is gone: the recipe opens as the list holds it, and says over it that
        // the server is out of reach.
        screen.airplaneMode(true)
        screen.clickFirst(card)
        screen.waitForText(text(R.string.error_network), timeoutMillis = 40_000)
        screen.scrollToText(ingredient)
        screen.keepScreenshot("offline-a-recipe-as-its-list-holds-it")
    }

    @Test
    fun aMealMarkedEatenWithoutANetworkWaitsAndIsEatenOnTheServerOnceTheNetworkIsBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId)
        val (title, _) = Instance.firstMeal(account, planId)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        val eaten = text(R.string.plans_action_for, text(R.string.plans_mark_eaten), title)
        // Below the plan's facts and its day: at a large font the list has drawn no meal yet, and is scrolled to the box.
        screen.scrollTo(hasContentDescription(eaten))
        val list = screen.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

        // Without a network the meal is marked eaten all the same, and says that the mark waits to be
        // sent; the plan says it is offline, and how many changes wait.
        screen.airplaneMode(true)
        screen.onAllNodesWithContentDescription(eaten)[0].performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(eaten) and isOn()).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForText(text(R.string.change_waiting))
        screen.keepScreenshot("offline-a-meal-marked-eaten")
        val waiting = hasText(plural(R.plurals.changes_waiting, 1, 1), substring = true)
        screen.waitUntil(20_000) { runCatching { list.performScrollToNode(waiting) }.isSuccess }

        // Opened again from its copy, the plan shows the mark and what waits as it was left.
        screen.pressTheBackArrow()
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollTo(hasContentDescription(eaten))
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(eaten) and isOn()).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForText(text(R.string.change_waiting))
        screen.waitUntil(40_000) { runCatching { list.performScrollToNode(waiting) }.isSuccess }

        // With the network back, the mark goes by itself, the meal no longer waits, and the plan is no
        // longer offline.
        screen.airplaneMode(false)
        screen.waitForTheApi(90_000) { Instance.firstMealEaten(account, planId) }
        screen.waitUntil(30_000) { screen.onAllNodes(waiting).fetchSemanticsNodes().isEmpty() }
        screen.onAllNodesWithContentDescription(eaten)[0].performScrollTo()
        screen.waitUntil(30_000) { screen.onAllNodesWithText(text(R.string.change_waiting)).fetchSemanticsNodes().isEmpty() }
        screen.onAllNodes(hasContentDescription(eaten) and isOn())[0].performScrollTo()
        screen.keepScreenshot("offline-a-meal-marked-eaten-sent")
    }

    @Test
    fun aMealOfOnesOwnAddedAndAMealTakenOffWithoutANetworkWaitAndAreOnTheServerOnceTheNetworkIsBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId)
        val (title, _) = Instance.firstMeal(account, planId)
        val meals = Instance.firstDay(account, planId).second.size
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(shown(title))
        val list = screen.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

        // Without a network a meal of one's own is added all the same, and says that it waits to be sent.
        screen.airplaneMode(true)
        screen.scrollToText(text(R.string.plans_add_custom_meal))
        screen.onNodeWithText(text(R.string.plans_add_custom_meal)).performClick()
        screen.waitForText(text(R.string.plans_custom_modal_title))
        screen.onNodeWithText(text(R.string.plans_custom_name)).performTextInput("Grandma's soup")
        screen.onNodeWithText(text(R.string.plans_custom_calories)).performScrollTo().performTextInput("300")
        screen.onNodeWithText(text(R.string.plans_custom_protein)).performScrollTo().performTextInput("12")
        screen.onNodeWithText(text(R.string.plans_custom_fat)).performScrollTo().performTextInput("8")
        screen.onNodeWithText(text(R.string.plans_custom_carbs)).performScrollTo().performTextInput("40")
        screen.onNodeWithText(text(R.string.plans_custom_servings)).performScrollTo().performTextReplacement("2")
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.plans_custom_submit)).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_custom_modal_title)).fetchSemanticsNodes().isEmpty() }
        screen.scrollToText("Grandma's soup")
        screen.waitForText(text(R.string.change_waiting))

        // The first meal taken off its day behind it; the plan says it is offline, and how many changes wait.
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), title))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_remove)).performClick()
        screen.onNode(hasText(text(R.string.plans_remove_confirm)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodes(change).fetchSemanticsNodes().isEmpty() }
        screen.scrollToText("Grandma's soup")
        screen.keepScreenshot("offline-a-meal-of-ones-own-added")
        val waiting = hasText(plural(R.plurals.changes_waiting, 2, 2), substring = true)
        screen.waitUntil(20_000) { runCatching { list.performScrollToNode(waiting) }.isSuccess }

        // With the network back, both go by themselves in their turn, and the plan is no longer offline.
        screen.airplaneMode(false)
        screen.waitForTheApi(90_000) {
            Instance.ownMeals(account, planId) == listOf("Grandma's soup") && Instance.firstDay(account, planId).second.size == meals
        }
        screen.waitUntil(30_000) { screen.onAllNodes(waiting).fetchSemanticsNodes().isEmpty() }
        screen.scrollToText("Grandma's soup")
        screen.waitUntil(30_000) { screen.onAllNodesWithText(text(R.string.change_waiting)).fetchSemanticsNodes().isEmpty() }
        screen.keepScreenshot("offline-a-meal-of-ones-own-sent")
    }
}
