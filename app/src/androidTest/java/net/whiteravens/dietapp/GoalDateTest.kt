// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Account
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.openProfileSection
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.testing.waitForTheDay
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.weightIn
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The day a profile wants to weigh its target weight by, as an account holder meets it: in the profile's form under the
 * target weight, what a week has to lose and the slowest pace that gets there, chosen and kept at a press of its button;
 * the day taken away; a day too near, with the fastest safe pace; and on the dashboard, how many weeks before or after
 * that day the weights get there.
 */
@RunWith(AndroidJUnit4::class)
class GoalDateTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun kg(amount: Double) = weightIn(context.resources.configuration.locales[0], amount, WeightUnit.KG)

    private fun press(label: String) {
        screen.putKeyboardAway()
        screen.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    /** What [sought] matches in the profile's form, once the form has it (the paces come a moment after it opens), brought into view. */
    private fun see(sought: SemanticsMatcher) {
        screen.waitUntil(20_000) { screen.onAllNodes(sought).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(sought).performScrollTo()
    }

    /** An account weighing in kilograms with Ala, 80 kg, wanting 74 kg by [by] at the pace [pace]. */
    private fun ala(by: LocalDate, pace: String): Pair<Account, String> {
        val account = Instance.newAccount()
        Instance.chooseWeightUnit(account, "kg")
        val profileId = Instance.newProfile(account, name = "Ala", targetWeightKg = 74.0)
        Instance.changeProfile(account, profileId, JSONObject().put("targetWeightBy", by.toString()).put("weeklyLossTarget", pace))
        return account to profileId
    }

    /** The form of Ala, open on its goal. */
    private fun openTheGoal(account: Account) {
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))
        screen.openProfileSection(R.string.profile_section_goal)
    }

    @Test
    fun theDayNamesTheSlowestPaceThatGetsThereItsButtonKeepsThatPaceAndTheDayIsTakenAway() {
        // 6 kg in twelve weeks is half a kilogram a week, which the kilogram chosen does too, faster.
        val (account, profileId) = ala(LocalDate.now().plusWeeks(12), pace = "1.0")
        openTheGoal(account)

        see(hasText(text(R.string.profile_goal_needs, kg(0.5))))
        see(hasText(text(R.string.profile_goal_pace, kg(0.5))))
        see(hasText(text(R.string.profile_goal_set_pace)) and hasClickAction())
        screen.keepScreenshot("goal-date-pace")

        press(text(R.string.profile_goal_set_pace))
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optString("weeklyLossTarget") == "0.5" }
        see(hasText(text(R.string.profile_goal_pace_chosen)))
        assertEquals(0, screen.onAllNodesWithText(text(R.string.profile_goal_set_pace)).fetchSemanticsNodes().size)
        screen.keepScreenshot("goal-date-chosen")

        press(text(R.string.common_clear))
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).isNull("targetWeightBy") }
        assertEquals(0, screen.onAllNodesWithText(text(R.string.profile_goal_pace_chosen)).fetchSemanticsNodes().size)
    }

    @Test
    fun aDayTooNearSaysWhenTheFastestSafePaceGetsThereAndOffersNoFasterOne() {
        // 6 kg in three weeks is two kilograms a week: more than any pace a plan keeps.
        val (account, _) = ala(LocalDate.now().plusWeeks(3), pace = "0.25")
        openTheGoal(account)

        see(hasText(text(R.string.profile_goal_needs, kg(2.0))))
        val sentence = text(R.string.profile_goal_too_near, "", "").substringBefore(",")
        see(hasText(sentence, substring = true))
        see(hasText(text(R.string.profile_goal_set_pace)) and hasClickAction())
        screen.keepScreenshot("goal-date-too-near")
    }

    @Test
    fun theWeekOnTheDashboardSaysHowManyWeeksBeforeOrAfterTheDayTheWeightsGetThere() {
        val (account, profileId) = ala(LocalDate.now().plusWeeks(12), pace = "0.5")
        // Half a kilogram a week down over three weeks: 74 kg some thirteen weeks on.
        listOf(20 to 82.0, 15 to 81.6, 10 to 81.3, 5 to 80.9, 1 to 80.6).forEach { (days, weight) ->
            Instance.logWeight(account, profileId, weight, LocalDate.now().minusDays(days.toLong()))
        }
        val trend = Instance.weekSummary(account, profileId).getJSONObject("weight")
        val weeks = trend.getInt("weeksBeforeTargetBy")
        val day = formatDate(trend.getString("targetBy"))
        val said = when {
            weeks > 0 -> context.resources.getQuantityString(R.plurals.week_goal_ahead, weeks, day, weeks)
            weeks < 0 -> context.resources.getQuantityString(R.plurals.week_goal_behind, -weeks, day, -weeks)
            else -> text(R.string.week_goal_on_time, day)
        }

        screen.startSignedIn(account)
        screen.waitForTheDay()
        screen.openTheDashboardsMore()
        screen.scrollTo(hasText(said, substring = true))
        screen.keepScreenshot("goal-date-week")
    }
}
