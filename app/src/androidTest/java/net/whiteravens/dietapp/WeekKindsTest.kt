// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openProfileSection
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.ui.common.formatDate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

/**
 * The kinds of the days of a profile's week, as an account holder meets them: chosen day by day in the profile's form
 * and kept the moment one changes; a day of the diary no plan holds saying its weekday's kind and taking a kind of its
 * own for that date alone ("Ustawienia dnia"); the dashboard saying its deficit is the week's average; and a running plan
 * made before the week was set saying so and taking it from today.
 */
@RunWith(AndroidJUnit4::class)
class WeekKindsTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    private fun press(label: String) {
        screen.putKeyboardAway()
        screen.onNodeWithText(label).performScrollTo().performClick()
    }

    /** The name of a day of the week as the form says it: in the app's language, its first letter a capital. */
    private fun weekday(day: DayOfWeek): String {
        val locale = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0]
        return day.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
    }

    /** The beginning of a text of the app's that holds figures, up to its first one, read as it is written. */
    private fun startOf(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id).substringBefore("%")

    /** A week whose day [training] (0 Monday) is a training day and whose others are usual. */
    private fun weekTraining(training: Int) = JSONArray(List(7) { if (it == training) "training" else "normal" })

    @Test
    fun theWeekIsChosenDayByDayAndKeptTheMomentADayChanges() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))

        // Where the instance names the week, each day has its list under the goal, a usual day to begin with.
        screen.openProfileSection(R.string.profile_section_goal)
        press(weekday(DayOfWeek.MONDAY))
        screen.onNode(hasText(text(R.string.plans_day_kind_training)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optJSONArray("weekKinds")?.optString(0) == "training" }
        press(weekday(DayOfWeek.SUNDAY))
        screen.onNode(hasText(text(R.string.plans_day_kind_rest)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optJSONArray("weekKinds")?.optString(6) == "rest" }
        screen.onNodeWithText(text(R.string.profile_week_hint)).performScrollTo()
        screen.keepScreenshot("week-profile")
    }

    @Test
    fun aDayOfTheDiaryNoPlanHoldsSaysItsKindAndTakesOneOfItsOwnForThatDayAlone() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val today = LocalDate.now()
        // Today is a training day of the profile's week.
        Instance.changeProfile(account, profileId, JSONObject().put("weekKinds", weekTraining(today.dayOfWeek.value - 1)))
        screen.startSignedIn(account)

        // Under "Więcej" the dashboard says the deficit is the week's average: the day's figure follows its kind.
        screen.openTheDashboardsMore()
        screen.scrollToText(startOf(R.string.dashboard_figures_deficit_average), substring = true)
        screen.keepScreenshot("week-dashboard")

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        screen.scrollToText(text(R.string.plans_settings_line_training))
        val open = hasText(text(R.string.diary_day_setting_open)) and hasClickAction()
        screen.scrollTo(open)
        screen.keepScreenshot("week-diary-day")

        screen.onNode(open).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_day_setting_note))
        screen.onNode(hasText(text(R.string.plans_day_kind_rest)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.keepScreenshot("week-diary-window")
        screen.onNode(hasText(text(R.string.common_save)) and hasClickAction() and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.diaryDay(account, profileId, today).optJSONObject("setting")?.optString("dayType") == "rest" }
        screen.scrollToText(text(R.string.plans_settings_line_rest))
        screen.keepScreenshot("week-diary-rest")
    }

    @Test
    fun aRunningPlanSaysThatTheWeekMovedAndTakesItFromToday() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 3)
        // Tomorrow a training day: a day of the plan still to come takes another kind.
        Instance.changeProfile(account, profileId, JSONObject().put("weekKinds", weekTraining(LocalDate.now().plusDays(1).dayOfWeek.value - 1)))
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(text(R.string.plans_moved_week))
        val take = hasText(text(R.string.plans_retarget)) and hasClickAction()
        screen.scrollTo(take)
        screen.waitForText(text(R.string.plans_retarget_week_note))
        screen.keepScreenshot("week-plan-note")
        screen.onNode(take).performScrollTo().performClick()
        screen.waitForTheApi(60_000) { !Instance.weekMoved(account, planId) }
    }
}
