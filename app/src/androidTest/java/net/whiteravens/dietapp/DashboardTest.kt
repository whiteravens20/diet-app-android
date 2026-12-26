// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.airplaneMode
import net.whiteravens.dietapp.testing.asRead
import net.whiteravens.dietapp.testing.eatenToday
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.heldTogether
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.opensSignedInTheBrowser
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.pressInSight
import net.whiteravens.dietapp.testing.pressLink
import net.whiteravens.dietapp.testing.pullDown
import net.whiteravens.dietapp.testing.pullable
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.takingBack
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.unfoldOnTheDashboard
import net.whiteravens.dietapp.testing.waitForEnabled
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.testing.waitForTheDay
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.components.TIMES_TOLD
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class DashboardTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @After
    fun backOnline() = screen.airplaneMode(false)

    @Test
    fun aProfileIsShownWithTheDailyTargetTheServerComputedForIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val target = Instance.dailyTarget(account, profileId)

        screen.signIn(account)

        // The target in the day's figure.
        screen.waitForTheDay()
        screen.waitForText(heldTogether("$target ${text(R.string.unit_kcal)}"), substring = true)
        screen.keepScreenshot("dashboard-a-profile")

        // Under "Więcej", what the target comes from. A profile's favourite sets are made and changed in the web
        // application, whose dashboard opens in the browser: at the profile's end, scrolled to itself, not to the profile.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.dashboard_figures).substringBefore("%"), substring = true)
        screen.onNodeWithText(text(R.string.favorite_sets_in_the_browser)).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-favourite-sets-in-the-browser")
        opensSignedInTheBrowser("/dashboard") {
            screen.onNodeWithText(text(R.string.web_open)).performScrollTo().performClick()
        }

        // A profile with no plan is offered to make one, once, and the form for it opens.
        screen.scrollToText(text(R.string.today_no_plan))
        screen.onNodeWithText(text(R.string.overview_none_cta)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_start_date))
    }

    @Test
    fun aProfileMadeElsewhereShowsWhenTheDashboardIsPulledDown() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.waitForTheDay()

        Instance.newProfile(account, name = "Ola")
        screen.pullDown()

        // A second profile shows as a chip beside the first, whose dashboard stays shown until the chip is pressed.
        screen.scrollToText("Ola")
        screen.keepScreenshot("dashboard-pulled-down")
    }

    @Test
    fun aProfileMadeElsewhereShowsOnComingBackFromAnotherScreen() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.waitForTheDay()

        // The notifications open on the bell, which says no more than their name while none is unread.
        screen.onNode(hasContentDescription(text(R.string.notifications_title)) and hasClickAction()).performClick()
        screen.waitForText(text(R.string.notifications_title))
        Instance.newProfile(account, name = "Ola")
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()

        // A second profile shows as a chip beside the first, whose dashboard stays shown until the chip is pressed.
        screen.scrollToText("Ola")
    }

    @Test
    fun aScreenReaderReadsTheDashboardAnewByTheActionThePullOffers() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.waitForTheDay()

        Instance.newProfile(account, name = "Ola")
        val actions = screen.onNode(pullable).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        screen.runOnIdle { actions.first { it.label == text(R.string.pull_to_read) }.action() }

        // A second profile shows as a chip beside the first, whose dashboard stays shown until the chip is pressed.
        screen.scrollToText("Ola")
    }

    @Test
    fun theMealEatenNextIsMarkedOnTheDashboardAndTheOneAfterItTakesItsPlaceUntilAllAreEaten() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala", mealCount = 4)
        val planId = Instance.newPlan(account, profileId)
        // The day aims at what its plan does, which is the profile's target rounded.
        val target = number(Instance.diaryDay(account, profileId).getJSONObject("target").getDouble("calories").roundToInt())
        val meals = listOf("breakfast", "lunch", "snack", "dinner").map { Instance.mealAt(account, planId, 0, it) }
        screen.startSignedIn(account)
        fun eaten(dish: String) = hasContentDescription(text(R.string.diary_eaten_of, dish)) and hasClickAction()
        fun offered() = meals.filter { (_, dish) -> screen.onAllNodes(eaten(dish)).fetchSemanticsNodes().isNotEmpty() }

        // Nothing is eaten, and one meal is offered to be: the one of this time of the day, whichever it is now.
        screen.waitForText(eatenToday("0", target))
        screen.waitUntil(20_000) { offered().size == 1 }
        val (first, dish) = offered().single()
        screen.keepScreenshot("dashboard-the-meal-eaten-next")

        // Marked at a press, it is eaten on the server, the day counts it, and another meal takes its place.
        screen.onNode(eaten(dish)).performScrollTo().performClick()
        screen.waitForTheApi { Instance.mealEaten(account, planId, first) }
        val kcal = Instance.diaryDay(account, profileId).getJSONObject("eaten").getDouble("calories").roundToInt()
        screen.waitForText(eatenToday(number(kcal), target))
        screen.waitUntil(20_000) { offered().singleOrNull()?.let { it.first != first } == true }
        screen.keepScreenshot("dashboard-a-meal-marked-eaten")

        // A press on another of the day's meals opens it in the plan, and closing it comes back.
        val other = meals.first { it.first != first && it.first != offered().single().first }
        screen.onAllNodes(hasText(shown(other.second), substring = true) and hasClickAction())[0].performScrollTo().performClick()
        val inTheWindow = hasAnyAncestor(isDialog())
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(text(R.string.recipes_ingredients)) and inTheWindow).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(hasText(text(R.string.common_close)) and inTheWindow).performClick()
        screen.waitForTheDay()

        // The rest eaten elsewhere: read anew, the day says that all of it is, aloud too, for the card it took the place of is gone.
        meals.filter { it.first != first }.forEach { (meal, _) -> Instance.markEaten(account, planId, meal) }
        screen.pullDown()
        screen.waitForText(text(R.string.today_all_eaten))
        screen.onNode(hasText(text(R.string.today_all_eaten)) and SemanticsMatcher.keyIsDefined(TIMES_TOLD)).assertExists()
        assertEquals(0, offered().size)
        screen.keepScreenshot("dashboard-every-meal-eaten")
    }

    private fun number(value: Int) = NumberFormat.getNumberInstance(Locale.getDefault()).apply { isGroupingUsed = false }.format(value)

    @Test
    fun thePlanUnderWaySaysWhatItComesToAndOpens() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.newPlan(account, profileId)
        screen.signIn(account)

        // What the screen is for stands behind the bar's "How it works": it opens under the title and closes again.
        screen.waitForTheDay()
        val howItWorks = hasContentDescription(text(R.string.common_how_it_works)) and hasClickAction()
        val note = hasText(shown(plural(R.plurals.dashboard_subtitle, 1, 1)))
        screen.onNode(howItWorks).performClick()
        screen.onNode(note).assertIsDisplayed()
        screen.keepScreenshot("dashboard-what-it-is-for")
        screen.onNode(howItWorks).performClick()
        screen.onNode(note).assertDoesNotExist()
        // A plan from today is the one under way.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.keepScreenshot("dashboard-the-plan-under-way")
        screen.onNodeWithText(text(R.string.overview_open)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(text(R.string.plans_options))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aPlanWhoseDaysDifferDrawsThemDayByDayUnderItsMacronutrients() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val planId = Instance.newPlan(account, profileId, days = 3)
        // Tomorrow skipped: the plan's days differ, and the card draws them.
        Instance.skipDay(account, planId, 1)
        screen.signIn(account)

        // Under the macronutrients, set apart from them by a line.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.scrollToText(text(R.string.overview_macros))
        screen.scrollToText(text(R.string.overview_days))
        screen.keepScreenshot("dashboard-the-plans-days-under-a-line")
    }

    @Test
    fun aPlanThatEndedWithNoneAfterItIsFoldedToItsLineWithANewPlanOfferedFirst() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.newPlan(account, profileId, days = 3, start = LocalDate.now().minusDays(10))
        screen.signIn(account)

        // No plan holds today: the day offers a new one. The plan that ended last is folded to its line, with no second way
        // to one.
        screen.waitForText(text(R.string.today_no_plan))
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_past))
        screen.scrollToText(text(R.string.overview_details))
        assertEquals(0, screen.onAllNodesWithText(shown(text(R.string.overview_macros))).fetchSemanticsNodes().size)
        assertEquals(0, screen.onAllNodesWithText(shown(text(R.string.overview_new_plan))).fetchSemanticsNodes().size)
        screen.onNodeWithText(shown(text(R.string.overview_none_cta))).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-an-ended-plan-folded")

        // Unfolded, what it came to.
        screen.onNodeWithText(shown(text(R.string.overview_details))).performScrollTo().performClick()
        screen.scrollToText(text(R.string.overview_macros))
        screen.keepScreenshot("dashboard-an-ended-plan-unfolded")
    }

    @Test
    fun onKetoThePlanUnderWayTheWeekAndTheTargetSayTheCarbohydrateLessFibreTheInstanceCounts() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala", dietType = "keto")
        Instance.newPlan(account, profileId)
        // Yesterday written: a week to sum.
        Instance.writeInTheDiary(account, profileId, "Day's meals", 1900, LocalDate.now().minusDays(1))
        screen.signIn(account)

        // The plan under way: its carbohydrate less fibre, named so, against keto's ceiling.
        val lessFibre = text(R.string.carbs_less_fibre)
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.scrollTo(hasShownText(lessFibre))
        screen.onAllNodes(hasShownText(lessFibre))[0].performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-keto-the-plan-under-way")

        // The week in sum, said less its fibre against the band, and the target's split, its legend naming it so too.
        screen.scrollToText(text(R.string.week_title))
        val counted = text(R.string.macros_carbs_less_fibre_ceiling, "\u0000", "\u0000").substringBefore("\u0000")
        val week = SemanticsMatcher("the week's carbohydrate less fibre") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { asRead(counted) in asRead(it.text) }
        }
        screen.scrollTo(week)
        screen.onAllNodes(week)[0].performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-keto-the-week")
        screen.scrollToText(text(R.string.dashboard_macro_split))
        // The legend says each part by its name with its share of the energy under it, which nothing else on the screen has.
        screen.onNode(hasShownText(lessFibre) and hasText("%", substring = true)).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-keto-the-target")
    }

    @Test
    fun theWeekTheSplitAndTheFavouriteSetsStandOneUnderAnotherInTheFoldUnderTheDay() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.signIn(account)

        // Its week is read as it opens for the first time. Once it is there, the fold is closed, to be opened with all it
        // holds in it from the first.
        screen.openTheDashboardsMore()
        screen.waitForText(text(R.string.week_nothing))
        val opened = hasText(shown(text(R.string.dashboard_more_no_plan))) and SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse)
        screen.onNode(opened).performScrollTo().performClick()

        // The screen went along with the fold as it opened: all it holds is in sight, or its line stands at the top.
        screen.openTheDashboardsMore()
        screen.waitForIdle()
        fun SemanticsNode.end() = positionInRoot.y + size.height
        val seen = screen.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNode()
        val line = screen.onNode(opened).fetchSemanticsNode()
        val last = screen.onNode(hasShownText(text(R.string.web_open)) and hasClickAction()).fetchSemanticsNode()
        assertTrue(
            "the line at ${line.positionInRoot.y}, the last button's end at ${last.end()}, the list from ${seen.positionInRoot.y} to ${seen.end()}",
            last.end() <= seen.end() + 1f || abs(line.positionInRoot.y - seen.positionInRoot.y) <= 1f,
        )
        screen.keepScreenshot("dashboard-the-fold-just-opened")

        // The fold holds its three cards one under another, none drawn over another.
        screen.scrollToText(text(R.string.favorite_sets_title))
        val tops = listOf(R.string.week_title, R.string.dashboard_macro_split, R.string.favorite_sets_title).map { title ->
            screen.onAllNodes(hasShownText(text(title))).fetchSemanticsNodes().first().boundsInRoot
        }
        tops.zipWithNext().forEach { (above, below) -> assertTrue("$above stands over $below", above.bottom <= below.top) }
        screen.keepScreenshot("dashboard-the-fold-under-the-day")
    }

    @Test
    fun onLowCarbTheTargetsSplitSaysCarbohydrateAsTheDietsBand() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala", dietType = "low_carb")
        val macros = Instance.profileCalories(account, profileId).getJSONObject("targetMacros")
        val band = "${macros.getDouble("carbsFloor").roundToInt()}\u2013\u2060${macros.getDouble("carbs").roundToInt()}\u00A0g"
        screen.signIn(account)

        // The legend says carbohydrate as the diet's band, from its floor up to its ceiling.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.dashboard_macro_split))
        screen.onNode(hasText("$band\u00A0·\u00A0", substring = true)).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("dashboard-low-carb-the-target")
    }

    @Test
    fun aWeightIsLoggedOnItsProfilesCardDrawnAndTheLastOneTakenBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val threeDaysAgo = LocalDate.now().minusDays(3)
        Instance.logWeight(account, profileId, 80.6, threeDaysAgo)
        Instance.chooseWeightUnit(account, "kg")
        screen.signIn(account)

        // The weight is a line, and the rest unfolds under it. One weight is no trend: a line of words says from which day
        // one is drawn, and none is.
        screen.unfoldOnTheDashboard(text(R.string.weight_line_title))
        screen.scrollToText(text(R.string.weight_empty))

        // Today's weight, typed with a decimal comma, is logged and the field emptied.
        val field = hasText(text(R.string.weight_today, "kg"))
        screen.scrollTo(field)
        screen.onNode(field).performScrollTo().performTextInput("81,5")
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.weight_log)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.weights(account, profileId) == listOf(81.5, 80.6) }
        screen.waitUntil(20_000) {
            screen.onAllNodes(field and SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))).fetchSemanticsNodes().isNotEmpty()
        }
        // Two weights are drawn: the chart says each of its days in words, today's and the one of three days ago.
        screen.scrollTo(hasContentDescription(formatDate(LocalDate.now().toString()), substring = true))
        screen.onAllNodes(hasContentDescription(formatDate(threeDaysAgo.toString()), substring = true))[0].assertExists()
        screen.keepScreenshot("dashboard-a-weight-logged")

        // The last entry taken back once it is confirmed; the one before it stays, and is the one offered next.
        screen.onNode(takingBack(text(R.string.weight_remove_latest))).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.common_delete)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.weights(account, profileId) == listOf(80.6) }
        val before = NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 1 }.format(80.6)
        screen.waitForText("(${text(R.string.weight_remove_latest_label, heldTogether("$before kg"), formatDate(threeDaysAgo.toString()))})", substring = true)
        // One weight again: the line of words in the chart's place.
        screen.scrollToText(text(R.string.weight_empty))
    }

    @Test
    fun waterIsAddedOnItsProfilesCardAtAPressOrTypedAndTheLastEntryTakenBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val today = LocalDate.now()
        screen.startSignedIn(account)
        fun drunk(ml: Int) = hasText(text(R.string.water_drunk, liters(ml), liters(2000)))

        // A new profile drinks to 2 l a day, and nothing was drunk today: a line says it.
        screen.scrollToText(text(R.string.water_title))
        screen.scrollTo(drunk(0))

        // 200 ml at a press of the line's own button, on the card and on the server.
        val glass = hasText(text(R.string.water_add_ml, 200)) and hasClickAction()
        screen.scrollTo(glass)
        screen.waitForEnabled(text(R.string.water_add_ml, 200))
        screen.onNode(glass).performScrollTo().performClick()
        screen.waitForTheApi { Instance.water(account, profileId, today) == 200 }
        screen.scrollTo(drunk(200))

        // Unfolded, the other amounts: 120 ml typed, and the field emptied.
        screen.unfoldOnTheDashboard(text(R.string.water_title))
        val own = hasText(text(R.string.water_own)) and hasSetTextAction()
        screen.scrollTo(own)
        screen.onNode(own).performScrollTo().performTextInput("120")
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.water_add)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForTheApi { Instance.water(account, profileId, today) == 320 }
        screen.scrollTo(drunk(320))
        screen.onNode(takingBack(text(R.string.water_remove_last))).performScrollTo()
        screen.keepScreenshot("dashboard-water")

        // The last entry taken back: the 120 ml, and the 200 ml are left.
        screen.onNode(takingBack(text(R.string.water_remove_last))).performScrollTo().performClick()
        screen.waitForTheApi { Instance.water(account, profileId, today) == 200 }
        screen.scrollTo(drunk(200))

        // The note under the card, that it can be turned off in the profile, closed, says it no more.
        val note = text(R.string.water_note, text(R.string.water_note_link))
        screen.onNode(hasContentDescription(text(R.string.common_close)) and hasAnySibling(hasText(note))).performScrollTo().performClick()
        screen.waitUntil(5_000) { screen.onAllNodesWithText(note).fetchSemanticsNodes().isEmpty() }

        // The icon's shortcuts are the card's amounts, and one adds to the profile watered last without a screen.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            listOf("+200 ml", "+250 ml", "+330 ml"),
            ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }.map { it.shortLabel.toString().replace('\u00A0', ' ') },
        )
        context.startActivity(WaterShortcutActivity.adding(context, 330).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        screen.waitForTheApi { Instance.water(account, profileId, today) == 530 }
    }

    @Test
    fun theWaterCardSaysItCanBeTurnedOffInTheProfileWhereItsLinkLeadsAndTurnedOffThereTheCardIsGone() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        val link = text(R.string.water_note_link)
        val note = text(R.string.water_note, link)
        val tracking = text(R.string.profile_water_tracking)
        val target = hasText(text(R.string.profile_water_target)) and hasSetTextAction()

        // Under the card, unfolded, a note whose link opens the profile's form.
        screen.unfoldOnTheDashboard(text(R.string.water_title))
        screen.scrollToText(note)
        screen.keepScreenshot("dashboard-water-note")
        screen.pressLink(hasText(note), link)
        screen.waitForText(text(R.string.profiles_editing, "Ala"))

        // Turned off there, the target and the reminder to drink go out of sight. The form is one scrolled column, not a list.
        screen.waitUntil(20_000) { screen.onAllNodes(target).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(target).performScrollTo()
        screen.onNodeWithText(tracking).performScrollTo().performClick()
        screen.waitUntil(5_000) { screen.onAllNodes(target).fetchSemanticsNodes().isEmpty() }
        screen.onNodeWithText(tracking).performScrollTo()
        screen.keepScreenshot("profiles-water-not-tracked")
        // Kept the moment it is switched; "Gotowe" leaves the form.
        screen.waitForTheApi(20_000) { !Instance.profile(account, profileId).getBoolean("waterTracking") }
        screen.onNodeWithText(text(R.string.profile_autosave_done)).performScrollTo().performClick()

        // Back on the dashboard, the profile has no water card: the card would stand above its weights.
        screen.scrollToText(text(R.string.weight_line_title))
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.water_title)).fetchSemanticsNodes().isEmpty() }
        screen.onNodeWithText(text(R.string.weight_line_title)).assertIsDisplayed()
    }

    @Test
    fun aProfileBegunTodayIsProposedNothingOfItsRealExpenditureAndTheWeekSaysItsDaysInSum() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val today = LocalDate.now()
        // Twenty-one of the 28 days before today written, more than the formula says, and five weights over them
        // holding: a figure there would be, but the profile began today, and its first two weeks count for nothing.
        (1..28).filter { it % 4 != 0 }.forEach { back -> Instance.writeInTheDiary(account, profileId, "Day's meals", 3200, today.minusDays(back.toLong())) }
        listOf(27, 20, 13, 6, 1).forEach { back -> Instance.logWeight(account, profileId, 80.0, today.minusDays(back.toLong())) }
        screen.startSignedIn(account)

        // The week before today in sum: what was eaten against the target, the days counted and the weight's way,
        // its last line, brought into view.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.week_title))
        val (trend, _) = text(R.string.week_trend, "\u0000").split("\u0000")
        screen.waitForText(trend, substring = true)
        screen.onNodeWithText(trend, substring = true).performScrollTo()
        screen.keepScreenshot("dashboard-the-week-in-sum")

        // Worked out, with too little to go by: the dashboard shows no card of it.
        screen.waitForTheApi(20_000) { Instance.expenditure(account, profileId).getString("state") == "too_little" }
        assertTrue(screen.onAllNodesWithText(text(R.string.expenditure_title)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aProfileAtItsTargetWeightIsOfferedToKeepItAndMovesToKeepingIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala", targetWeightKg = 79.0)
        Instance.chooseWeightUnit(account, "kg")
        Instance.logWeight(account, profileId, 78.5, LocalDate.now())
        screen.startSignedIn(account)

        // The newest weight came down to the one worked towards: the dashboard offers to keep it.
        screen.scrollToText(text(R.string.keep_weight_title))
        screen.scrollToText(text(R.string.keep_weight_note))
        screen.keepScreenshot("dashboard-target-weight-reached")

        // Moved: the pace keeps the weight, and the offer goes.
        screen.onNode(hasText(text(R.string.keep_weight_keep)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).isNull("weeklyLossTarget") }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.keep_weight_title)).fetchSemanticsNodes().isEmpty() }
    }

    /** Millilitres as the card says them, in litres kept with their unit. */
    private fun liters(ml: Int): String =
        heldTogether("${NumberFormat.getNumberInstance(Locale.getDefault()).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(ml / 1000.0)} ${text(R.string.unit_liter)}")

    @Test
    fun aWeightLoggedWithoutANetworkWaitsAndIsLoggedOnTheServerOnceTheNetworkIsBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.logWeight(account, profileId, 80.6, LocalDate.now().minusDays(3))
        Instance.chooseWeightUnit(account, "kg")
        screen.signIn(account)
        screen.unfoldOnTheDashboard(text(R.string.weight_line_title))
        val field = hasText(text(R.string.weight_today, "kg"))
        screen.scrollTo(field)

        // Without a network the weight is logged all the same: it is the last one, and says that it
        // waits to be sent; the dashboard says it is offline, and how many changes wait.
        screen.airplaneMode(true)
        screen.onNode(field).performScrollTo().performTextInput("81,5")
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.weight_log)) and hasClickAction()).performScrollTo().performClick()
        val today = formatDate(LocalDate.now().toString())
        val kg = NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 1 }.format(81.5)
        val latest = "(${text(R.string.weight_remove_latest_label, heldTogether("$kg kg"), today)})"
        screen.waitForText(latest, substring = true)
        screen.waitForText(text(R.string.change_waiting))
        screen.onNodeWithText(text(R.string.change_waiting)).performScrollTo()
        screen.keepScreenshot("dashboard-a-weight-logged-offline")
        val waiting = hasText(plural(R.plurals.changes_waiting, 1, 1), substring = true)
        screen.scrollTo(waiting)

        // With the network back, the weight goes by itself, the dashboard is no longer offline, and
        // the chart's days are read again, today among them.
        screen.airplaneMode(false)
        screen.waitForTheApi(90_000) { Instance.weights(account, profileId) == listOf(81.5, 80.6) }
        screen.waitUntil(30_000) { screen.onAllNodes(waiting).fetchSemanticsNodes().isEmpty() }
        screen.scrollTo(hasText(latest, substring = true))
        screen.waitUntil(30_000) { screen.onAllNodesWithText(text(R.string.change_waiting)).fetchSemanticsNodes().isEmpty() }
        screen.scrollTo(hasContentDescription(today, substring = true))
        screen.keepScreenshot("dashboard-a-weight-logged-offline-sent")
    }
}
