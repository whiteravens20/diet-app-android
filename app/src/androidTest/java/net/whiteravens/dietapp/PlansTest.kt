// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.asRead
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.heldTogether
import net.whiteravens.dietapp.testing.opening
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.assertLaidOutAs
import net.whiteravens.dietapp.ui.screens.plans.DATE_AND_LENGTH
import net.whiteravens.dietapp.ui.screens.plans.MACROS_SIDE_BY_SIDE
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.dayChange
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.opensSignedInTheBrowser
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.printedAs
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.sharedBy
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForEnabled
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.formatDayDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

@RunWith(AndroidJUnit4::class)
class PlansTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @Test
    fun aPlanIsMadeOpenedAndAMealSwappedForARecipeOffered() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        screen.waitForEnabled(text(R.string.plans_generate))
        // A profile without plans yet: the photograph of the web's page without them, in place of the icon.
        screen.scrollToText(text(R.string.plans_empty))
        screen.keepScreenshot("plans-none-yet")
        screen.onNode(hasText(text(R.string.plans_generate)) and hasClickAction()).performScrollTo().performClick()

        // The new plan's form: three days, cooked ahead, four meals a day instead of the profile's own. When it begins
        // and for how long stand side by side, or one under the other at a size of text they do not fit beside.
        screen.waitForText(text(R.string.plans_start_date))
        screen.assertLaidOutAs(DATE_AND_LENGTH, hasText(text(R.string.plans_start_date)), hasText(text(R.string.plans_duration_days)))
        screen.onNodeWithText(text(R.string.plans_duration_days)).performTextReplacement("3")
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.plans_meal_prep)).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.plans_meals_a_day)).performScrollTo().performClick()
        screen.onNode(hasText("4") and hasClickAction()).performClick()
        // A box to tick is a finger high, whatever its label's length.
        screen.onNode(hasText(text(R.string.plans_honour_avoid)) and isToggleable()).performScrollTo().assertHeightIsAtLeast(48.dp)
        screen.keepScreenshot("plans-a-new-plan")
        // Among the advanced options, what the breakfasts are held to as the profile has it, nothing, to change for this
        // plan alone.
        screen.onNodeWithText(text(R.string.plans_advanced_toggle)).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.meatless_label)) and isToggleable()).performScrollTo()
            .assertIsOff().assertIsEnabled().assert(hasText(text(R.string.meatless_plan_hint)))
        screen.keepScreenshot("plans-a-new-plan-meatless")
        // Ticked here, it goes with this plan alone; sweet ones, which have neither, hold it ticked while they are on.
        screen.onNode(hasText(text(R.string.meatless_label)) and isToggleable()).performClick()
        screen.onNode(hasText(text(R.string.sweet_label)) and isToggleable()).performScrollTo()
            .assertIsOff().assert(hasText(text(R.string.sweet_plan_hint))).performClick()
        screen.onNode(hasText(text(R.string.meatless_label)) and isToggleable()).performScrollTo()
            .assertIsOn().assertIsNotEnabled().assert(hasText(text(R.string.meatless_sweet_already)))
        screen.keepScreenshot("plans-a-new-plan-sweet")
        screen.onNode(hasText(text(R.string.plans_generate_button)) and hasClickAction()).performScrollTo().performClick()

        // The plan is made on the server with what the form chose, and opens in its place.
        screen.waitForTheApi(60_000) { Instance.planIds(account, profileId).isNotEmpty() }
        val planId = Instance.planIds(account, profileId).first()
        val options = Instance.planOptions(account, planId)
        assertEquals(4, options.getInt("mealCount"))
        assertTrue(options.getBoolean("mealPrepFriendly"))
        assertTrue(options.getBoolean("meatlessBreakfasts"))
        assertTrue(options.getBoolean("sweetBreakfasts"))
        val preferences = Instance.profile(account, profileId).getJSONObject("preferences")
        assertFalse(preferences.getBoolean("meatlessBreakfasts"))
        assertFalse(preferences.getBoolean("sweetBreakfasts"))
        assertEquals(3, Instance.planStart(account, planId).second)
        // The plan says what it is, on the profile's diet.
        screen.waitForText(plural(R.plurals.plans_plan_summary, 3, 3, text(R.string.diet_balanced)))
        screen.keepScreenshot("plans-a-plan-made")

        // The plan begins today: its day is marked so, and one press goes back to it from another day.
        val today = hasText(formatDayDate(LocalDate.now().toString())) and hasText(text(R.string.plans_today))
        screen.waitUntil(20_000) { screen.onAllNodes(today and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        chooseDay(LocalDate.now().plusDays(1))
        screen.waitUntil(20_000) { screen.onAllNodes(today and isSelected()).fetchSemanticsNodes().isEmpty() }
        screen.dayChange(text(R.string.plans_go_to_today))
        screen.waitUntil(20_000) { screen.onAllNodes(today and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("plans-today")

        // The plan is made again from its facts: what would change is said before it is asked for.
        val made = Instance.planRevision(account, planId)
        screen.scrollToText(text(R.string.plans_recalculate))
        screen.onNodeWithText(text(R.string.plans_recalculate)).performClick()
        screen.waitForText(text(R.string.plans_reroll_title))
        // The button waits for the API's answer to the choice on the screen.
        screen.waitForEnabled(text(R.string.plans_reroll_confirm))
        screen.keepScreenshot("plans-make-again")
        screen.onNodeWithText(text(R.string.plans_reroll_confirm)).performClick()
        screen.waitForTheApi(60_000) { Instance.planRevision(account, planId) > made }

        // The first day is filled another way, from the ways its window offers.
        val remade = Instance.planRevision(account, planId)
        screen.dayChange(text(R.string.plans_other_ways))
        screen.waitForText(text(R.string.plans_ways_take), timeoutMillis = 60_000)
        screen.keepScreenshot("plans-other-ways")
        screen.onAllNodesWithText(text(R.string.plans_ways_take))[0].performClick()
        screen.waitForTheApi(60_000) { Instance.planRevision(account, planId) > remade }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_ways_take)).fetchSemanticsNodes().isEmpty() }

        // Opened again on the day, the window offers ways anew and stays open: it does not hand back the way it took.
        screen.dayChange(text(R.string.plans_other_ways))
        screen.waitForText(text(R.string.plans_ways_take), timeoutMillis = 60_000)
        screen.waitForIdle()
        assertTrue(screen.onAllNodes(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty())
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_ways_take)).fetchSemanticsNodes().isEmpty() }

        // How a day is changed, from the day's options: and from that window, the day's other ways.
        screen.dayChange(text(R.string.plans_day_help_link))
        screen.waitForText(text(R.string.plans_day_help_title))
        screen.keepScreenshot("plans-how-to-change-a-day")
        screen.onNode(hasText(text(R.string.plans_other_ways)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForText(text(R.string.plans_ways_take), timeoutMillis = 60_000)
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_ways_take)).fetchSemanticsNodes().isEmpty() }

        // The first meal of the first day is swapped from the ways to change it, named by the meal:
        // one offer is put away for another, which is taken.
        val before = Instance.firstDayRecipes(account, planId)
        val change = text(R.string.plans_action_for, text(R.string.plans_change_meal), Instance.firstMeal(account, planId).first)
        // Under the day's card, below the screen's edge at a large font: scrolled to, not waited for where it is.
        screen.scrollTo(hasContentDescription(change))
        screen.onAllNodesWithContentDescription(change)[0].performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_tooltip_swap_by_fav))
        screen.keepScreenshot("plans-the-ways-to-change-a-meal")
        screen.onNodeWithText(text(R.string.plans_swap)).performClick()
        screen.waitForEnabled(text(R.string.plans_offer_take))
        screen.keepScreenshot("plans-a-swap-offered")
        screen.onNodeWithText(text(R.string.plans_offer_another)).performClick()
        screen.waitForEnabled(text(R.string.plans_offer_take))
        screen.onNodeWithText(text(R.string.plans_offer_take)).performClick()
        screen.waitUntil(20_000) {
            screen.onAllNodesWithText(text(R.string.plans_offer_title)).fetchSemanticsNodes().isEmpty()
        }

        assertNotEquals(before.first(), Instance.firstDayRecipes(account, planId).first())
        screen.keepScreenshot("plans-after-the-swap")
        // The meal that was changed stands where it stood.
        screen.onAllNodesWithText(shown(Instance.firstMeal(account, planId).first))[0].assertIsDisplayed()
        // A swap says what its day holds in a card over the meals, and can be taken back from there.
        val swappedAt = Instance.planRevision(account, planId)
        screen.waitForText(text(R.string.plans_undo_swap))
        screen.onNodeWithText(text(R.string.plans_undo_swap)).performClick()
        screen.waitForTheApi(20_000) { Instance.planRevision(account, planId) > swappedAt }
        assertEquals(before, Instance.firstDayRecipes(account, planId))
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_undo_swap)).fetchSemanticsNodes().isEmpty() }

        // The meal as planned opens on a tap, over the whole screen: its lines and its steps, and its recipe a tap further.
        val (title, lines) = Instance.firstMeal(account, planId)
        screen.scrollToText(shown(title))
        screen.onAllNodesWithText(shown(title))[0].performScrollTo().performClick()
        screen.waitForText(lines.first())
        screen.onNode(hasText(text(R.string.recipes_steps)) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("plans-a-meal-as-planned")
        screen.onNodeWithText(text(R.string.plans_open_recipe)).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_open_recipe)).fetchSemanticsNodes().isEmpty() }
        screen.waitForText(shown(title))
    }


    @Test
    fun aPlanThatWastesLessOrNothingCountsThePantryAndOnlyTheWholePlanMadeAgainChangesIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        screen.waitForEnabled(text(R.string.plans_generate))
        screen.onNode(hasText(text(R.string.plans_generate)) and hasClickAction()).performClick()
        screen.waitForText(text(R.string.plans_start_date))
        screen.onNodeWithText(text(R.string.plans_duration_days)).performTextReplacement("3")
        screen.putKeyboardAway()

        // The pantry left aside, then a plan that wastes less: it counts the pantry, and holds its box ticked.
        val pantry = hasText(text(R.string.plans_prefer_inventory)) and isToggleable()
        val usual = hasText(text(R.string.plans_waste_usual)) and isSelectable()
        val lessWaste = hasText(text(R.string.plans_less_waste)) and isSelectable()
        val noWaste = hasText(text(R.string.plans_no_waste)) and isSelectable()
        screen.onNode(pantry).performScrollTo().performClick()
        screen.onNode(pantry).assert(isOff())
        screen.onNode(usual).performScrollTo().assert(isSelected())
        screen.onNode(lessWaste).performScrollTo().performClick()
        screen.onNode(pantry).assert(isOn()).assert(isNotEnabled())
        // Each level says in a line what it does; the rest of the one chosen is under "How it works".
        screen.onNode(lessWaste and hasText(text(R.string.plans_less_waste_says), substring = true)).assertExists()
        val howItWorks = hasText(text(R.string.common_how_it_works)) and hasClickAction()
        screen.onNode(howItWorks).performScrollTo().performClick()
        // What it costs, in the instance's figures for the profile's diet, the balanced one.
        val less = Instance.wasteFigures("lessWaste", "balanced")
        screen.onNode(hasText(text(R.string.plans_less_waste_hint, *less.toTypedArray()), substring = true)).performScrollTo()
        // It freezes the meat and fish it does not eat fresh, as a plan that wastes nothing does.
        screen.onNode(hasText(text(R.string.plans_less_waste_freezer), substring = true)).assertExists()
        screen.keepScreenshot("plans-a-plan-that-wastes-less-asked-for")
        // A plan that wastes nothing: its figures, and what it loosens of a new profile's limits on repeats, 2 days and 3 times.
        screen.onNode(noWaste).performScrollTo().performClick()
        screen.onNode(pantry).assert(isOn()).assert(isNotEnabled())
        screen.onNode(howItWorks).performScrollTo().performClick()
        val nothing = Instance.wasteFigures("noWaste", "balanced")
        screen.onNode(hasText(text(R.string.plans_no_waste_hint, "3", "5", nothing[2], nothing[3], nothing[0], nothing[1], nothing[4]), substring = true))
            .performScrollTo()
        screen.onNode(hasText(text(R.string.plans_no_waste_loosened, plural(R.plurals.plans_no_waste_days, 3, "3"), "2"), substring = true))
            .assertExists()
        screen.keepScreenshot("plans-a-plan-that-wastes-nothing-asked-for")
        screen.onNode(hasText(text(R.string.plans_generate_button)) and hasClickAction()).performScrollTo().performClick()

        // Made so on the server, the pantry counted, and the plan says it.
        screen.waitForTheApi(60_000) { Instance.planIds(account, profileId).isNotEmpty() }
        val planId = Instance.planIds(account, profileId).first()
        val options = Instance.planOptions(account, planId)
        assertTrue(options.getBoolean("noWaste"))
        assertTrue(options.getBoolean("lessWaste"))
        assertTrue(options.getBoolean("respectInventory"))
        screen.onNode(hasText(text(R.string.plans_facts)) and hasClickAction()).performScrollTo().performClick()
        // Its day on average of fibre and saturated fat, under its macronutrients.
        val average = text(R.string.plans_plan_label_average, "\u0000", "\u0000").substringBefore("\u0000")
        screen.onNode(hasText(average, substring = true)).performScrollTo().assertExists()
        screen.keepScreenshot("plans-the-average-day-of-fibre-and-saturated-fat")
        screen.scrollToText(text(R.string.plans_no_waste_line))
        screen.keepScreenshot("plans-a-plan-that-wastes-nothing")

        // Made again: the whole plan begins as it is and may waste less instead; a day of it is made as the plan is.
        screen.scrollToText(text(R.string.plans_recalculate))
        screen.onNodeWithText(text(R.string.plans_recalculate)).performClick()
        screen.waitForText(text(R.string.plans_reroll_title))
        screen.waitForEnabled(text(R.string.plans_reroll_confirm))
        screen.onNode(noWaste).performScrollTo().assert(isSelected())
        screen.keepScreenshot("plans-made-again-wasting-nothing")
        screen.onNodeWithText(text(R.string.plans_reroll_day)).performScrollTo().performClick()
        screen.onNode(noWaste).assertDoesNotExist()
        screen.onNodeWithText(text(R.string.plans_reroll_whole)).performScrollTo().performClick()
        val made = Instance.planRevision(account, planId)
        screen.onNode(lessWaste).performScrollTo().performClick()
        screen.waitForEnabled(text(R.string.plans_reroll_confirm))
        screen.onNodeWithText(text(R.string.plans_reroll_confirm)).performClick()
        screen.waitForTheApi(60_000) { Instance.planRevision(account, planId) > made }
        val again = Instance.planOptions(account, planId)
        assertTrue(again.getBoolean("lessWaste"))
        assertFalse(again.getBoolean("noWaste"))
    }
    @Test
    fun aMealThatFinishesAPackSaysHowMuchOfItIsTheRestOfThePack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val (_, found) = Instance.planWithARest(account, profileId)
        val rest = checkNotNull(found) { "eight draws gave no meal that takes the rest of a pack" }
        screen.startSignedIn(account)

        // The meal's day, chosen in the calendar of plans, a month on where it lies there: the plan opens at it.
        screen.openTab(text(R.string.tab_meal_plans))
        screen.scrollToText(text(R.string.plans_calendar_title))
        val day = LocalDate.parse(rest.date)
        if (YearMonth.from(day) != YearMonth.now()) {
            screen.onNode(hasContentDescription(text(R.string.plans_calendar_next))).performScrollTo().performClick()
        }
        val free = text(R.string.plans_calendar_day_free, spoken(day))
        screen.waitUntil(20_000) {
            screen.onAllNodes(dayCell(day)).fetchSemanticsNodes().any { it.config[SemanticsProperties.ContentDescription].single() != free }
        }
        screen.onNode(dayCell(day)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(formatDayDate(rest.date)) and isSelected()).fetchSemanticsNodes().isNotEmpty() }

        // The meal opened says, under the food of the pack, how much of what it takes is the rest of that pack.
        screen.scrollToText(shown(rest.title))
        screen.onAllNodesWithText(shown(rest.title))[0].performScrollTo().performClick()
        screen.waitForText(rest.food)
        val (before, after) = text(R.string.plans_rest_of_pack, "\u0000").split("\u0000")
        val restLine = SemanticsMatcher("the line of the rest of a pack") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { asRead(it.text).startsWith(asRead(before)) && asRead(it.text).endsWith(asRead(after)) }
        }
        screen.waitUntil(20_000) { screen.onAllNodes(restLine and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        screen.onAllNodes(restLine and hasAnyAncestor(isDialog()))[0].performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("plans-the-rest-of-a-pack")
    }

    @Test
    fun aPlanThatWastesNothingSaysToFreezeARestAndGivesThePantryWhatItLeavesOnce() {
        val account = Instance.newAccount()
        // Five meals a day: 19 of 20 plans of the week that ends today froze a rest by today, 11 of 20 with three
        // (2026-11-20).
        val profileId = Instance.newProfile(account, dietType = "low_carb", mealCount = 5)
        val (_, found) = Instance.planThatFreezes(account, profileId)
        val rest = checkNotNull(found) { "eight draws froze no rest of meat or fish that leaves something for the pantry" }
        screen.startSignedIn(account)

        // The day the rest goes in the freezer, chosen in the calendar of plans: the plan opens at it. A day of the week
        // that ends today, so of this month or the one before.
        screen.openTab(text(R.string.tab_meal_plans))
        screen.scrollToText(text(R.string.plans_calendar_title))
        val day = LocalDate.parse(rest.date)
        if (YearMonth.from(day) != YearMonth.now()) {
            screen.onNode(hasContentDescription(text(R.string.plans_calendar_previous))).performScrollTo().performClick()
        }
        val free = text(R.string.plans_calendar_day_free, spoken(day))
        screen.waitUntil(20_000) {
            screen.onAllNodes(dayCell(day)).fetchSemanticsNodes().any { it.config[SemanticsProperties.ContentDescription].single() != free }
        }
        screen.onNode(dayCell(day)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(formatDayDate(rest.date)) and isSelected()).fetchSemanticsNodes().isNotEmpty() }

        // With the meal that opens the pack: freeze its rest at once, in the portions the plan takes.
        // As the screen shows them: in Polish the food's words of one letter are held to the next ("Udo z kurczaka").
        val freeze = shown(text(R.string.plans_freeze_rest, "\u0000", "\u0000").substringBefore(':'))
        val food = shown(rest.name)
        val line = SemanticsMatcher("the line that says what to freeze") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { asRead(it.text).startsWith(asRead(freeze)) && asRead(food) in asRead(it.text) }
        }
        // The meal may lie below the screen: reached by scrolling, not waited for.
        screen.scrollTo(line)
        screen.onAllNodes(line)[0].performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("plans-freeze-a-rest")

        // "Dodaj do spiżarni" gives the pantry what the plan leaves of it, frozen, dated a month from the day it went in, and
        // only once.
        val keep = hasContentDescription(text(R.string.plans_freeze_keep_for, rest.name, "\u0000").substringBefore("\u0000"), substring = true)
        screen.onNode(keep).performScrollTo().performClick()
        // In packages none bigger than the plan's portion of it, which a rest bigger than the portion fills more than one of.
        val packages = { Instance.frozenPackages(account, profileId)[rest.ingredientId].orEmpty() }
        screen.waitForTheApi { kotlin.math.abs(packages().sumOf { it.first } - rest.left) < 0.5 }
        assertEquals(setOf(day.plusDays(30).toString()), packages().map { it.second }.toSet())
        screen.waitForText(text(R.string.plans_freeze_in_pantry))
        assertTrue(screen.onAllNodes(keep).fetchSemanticsNodes().isEmpty())
        screen.keepScreenshot("plans-freeze-given-to-the-pantry")

        // In the pantry it stands as frozen, apart from anything fresh of the food: reached from the calendar's tabs, by
        // the way back at the top of the plan, which the meals have scrolled out of view.
        screen.onAllNodes(hasScrollToNodeAction())[0].performScrollToIndex(0)
        screen.pressTheBackArrow()
        screen.scrollToText(text(R.string.plans_calendar_title))
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.pantry_title)).performClick()
        screen.scrollToText(text(R.string.pantry_frozen))
        // A rest bigger than the plan's portion of it lies there in packages, each told from the others by its number.
        val held = packages().size
        val names = if (held == 1) listOf(text(R.string.pantry_frozen_name, rest.name)) else (1..held).map { text(R.string.pantry_frozen_package_name, rest.name, it) }
        names.forEach { screen.onNode(opening(text(R.string.pantry_change_of, it))).assertExists() }
        screen.keepScreenshot("pantry-a-frozen-row")
    }

    @Test
    fun aDishCookedForTwoDaysChangesOnBothAndItsMealsSayWhereItComesFrom() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 2, cookAhead = true)
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The first day's meal says what is cooked; asked to swap, it says what else that changes.
        screen.scrollToText(text(R.string.plans_cook_days))
        screen.keepScreenshot("plans-a-dish-to-cook-for-two-days")
        val title = Instance.mealToCook(account, planId)
        val before = Instance.dayRecipes(account, planId, 0)
        val change = text(R.string.plans_action_for, text(R.string.plans_change_meal), title)
        // Under the day's card, below the screen's edge at a large font: scrolled to, not waited for where it is.
        screen.scrollTo(hasContentDescription(change))
        screen.onAllNodesWithContentDescription(change)[0].performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.plans_swap)).performClick()
        screen.waitForEnabled(text(R.string.plans_offer_take))
        // Under the offer's figures, which a large font may push below the window's edge: scrolled to, as one scrolls to it.
        screen.onNode(hasText(text(R.string.plans_cooking_only)) and hasAnyAncestor(isDialog())).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("plans-an-offer-that-changes-both-days")
        screen.onNodeWithText(text(R.string.plans_offer_take)).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_offer_title)).fetchSemanticsNodes().isEmpty() }

        // The dish stands on both days, and the second says it is the rest of the first.
        screen.waitForTheApi(20_000) { Instance.dayRecipes(account, planId, 0) != before }
        val dish = (Instance.dayRecipes(account, planId, 0) - before.toSet()).single()
        assertTrue(dish in Instance.dayRecipes(account, planId, 1))
        putAwayRebalance()
        chooseDay(LocalDate.now().plusDays(1))
        val fromToday = InstrumentationRegistry.getInstrumentation().targetContext.resources
            .getStringArray(R.array.plans_cooking_day_from)[LocalDate.now().dayOfWeek.value - 1]
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
        screen.scrollToText(fromToday)
        screen.keepScreenshot("plans-a-dish-from-the-day-before")
    }

    @Test
    fun aDishCookedAheadIsSplitByWeightFromItsMealAndAnyDishOnAScreenOfItsOwn() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 2, cookAhead = true)
        screen.startSignedIn(account)
        // The amounts of the window in front alone: a meal's window under it lists its lines in grams too.
        val inFront = { window: SemanticsMatcher -> hasAnyAncestor(isDialog() and hasAnyDescendant(window)) }
        val amountsIn = { within: SemanticsMatcher ->
            screen.onAllNodes(grams and within).fetchSemanticsNodes().map(::gramsOf)
        }
        val amounts = { amountsIn(SemanticsMatcher("anywhere") { true }) }

        // The plans' screen leads to splitting any dish: there two equal portions of 1001 g are 501 g and 500 g, and what
        // a split cannot promise is said beside them.
        screen.openTab(text(R.string.tab_meal_plans))
        val line = text(R.string.plans_split_line, text(R.string.plans_split_link))
        screen.waitForText(line)
        screen.keepScreenshot("plans-the-way-to-splitting")
        screen.onNodeWithText(line).performFirstLinkClick()
        screen.waitForScreen(text(R.string.split_page_title))
        screen.onNode(hasText(text(R.string.split_on_scale)) and hasSetTextAction()).performTextInput("1001")
        screen.waitUntil(10_000) { amounts() == listOf(501L, 500L) }
        // The sentence of the risk stands under this one; the journeys' texts are formatted, and its "100%" is no format.
        screen.onNodeWithText(text(R.string.split_tare)).performScrollTo()
        screen.keepScreenshot("split-a-dish-on-its-own")
        screen.putKeyboardAway()
        screen.pressTheBackArrow()

        // The dish cooked for two days is split from its meal, by the energy the plan gives each day's portion, into
        // whole grams that add up to the food alone: the scale's weight less the empty pot's.
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(text(R.string.plans_cook_days))
        val title = Instance.mealToCook(account, planId)
        screen.onAllNodesWithText(shown(title))[0].performScrollTo().performClick()
        // Split once it is cooked, it asks for the empty pot to be weighed first.
        screen.onNode(hasText(text(R.string.split_empty_pot_hint)) and hasAnyAncestor(isDialog())).assertExists()
        screen.onNode(hasText(text(R.string.split_open)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForText(text(R.string.split_plan_intro_parts))
        screen.onNode(hasText(text(R.string.split_on_scale)) and hasSetTextAction()).performTextInput("2660")
        screen.awaitTheKeyboard()
        screen.onNodeWithText(text(R.string.split_in_pot)).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.split_empty_pot)) and hasSetTextAction()).performScrollTo().performTextInput("1410")
        val split = inFront(hasText(text(R.string.split_plan_intro_parts)))
        screen.waitUntil(10_000) { amountsIn(split).size == 2 && amountsIn(split).sum() == 1250L }
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.split_tare)) and split).performScrollTo()
        screen.keepScreenshot("plans-a-dish-split-by-weight")
    }

    @Test
    fun aPlanMadeTogetherSharesItsMealsMarksOneEatenForBothAndSplitsItsPotIntoBothPortions() {
        val account = Instance.newAccount()
        val adam = Instance.newProfile(account, name = "Adam")
        val ewa = Instance.newProfile(account, name = "Ewa")
        screen.signIn(account)
        val back = hasContentDescription(text(R.string.common_back))
        val inAWindow = hasAnyAncestor(isDialog())

        screen.openTab(text(R.string.tab_meal_plans))
        screen.waitForEnabled(text(R.string.plans_generate))
        screen.onNode(hasText(text(R.string.plans_generate)) and hasClickAction()).performClick()

        // The form: two days made together with the other profile of the account.
        screen.waitForText(text(R.string.plans_start_date))
        screen.onNodeWithText(text(R.string.plans_duration_days)).performTextReplacement("2")
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.plans_joint_plan_with)).performScrollTo().performClick()
        screen.onNode(hasText("Ewa") and hasClickAction()).performClick()
        // Its shared dishes cooked apart unless unticked: here in one pot, split by weight.
        val cookApart = hasText(text(R.string.plans_joint_cook_apart)) and isToggleable()
        screen.onNode(cookApart).performScrollTo().assertIsOn()
        screen.keepScreenshot("plans-a-plan-made-together")
        screen.onNode(cookApart).performClick()
        screen.onNode(cookApart).assertIsOff()
        screen.onNode(hasText(text(R.string.plans_generate_button)) and hasClickAction()).performScrollTo().performClick()

        // Each person gets a plan of their own; the one opened says with whom it is made.
        screen.waitForTheApi(60_000) { Instance.planIds(account, adam).isNotEmpty() && Instance.planIds(account, ewa).isNotEmpty() }
        val planId = Instance.planIds(account, adam).first()
        screen.waitForText(text(R.string.plans_joint_with, "Ewa"))

        // Its packs are counted in one kitchen with the other plan's, and the line says so.
        val countedTogether = text(R.string.plans_packs_line_joint, "Ewa", "\u0000").substringBefore("\u0000")
        screen.onNode(hasText(text(R.string.plans_facts)) and hasClickAction()).performScrollTo().performClick()
        screen.scrollToText(countedTogether, substring = true)
        screen.keepScreenshot("plans-packs-counted-together")

        // A meal both eat says so; among its changes it is marked eaten for both and cooked apart, in one pot as asked.
        val shared = Instance.sharedMeal(account, planId)
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), shared.title))
        val inTheMenu = hasAnyAncestor(isPopup())
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performScrollTo()
        screen.keepScreenshot("plans-a-shared-meal")
        screen.onAllNodes(change)[0].performClick()
        screen.onNode(hasText(text(R.string.plans_cook_apart)) and inTheMenu).assertIsOff()
        screen.onNode(hasText(text(R.string.plans_eaten_together)) and inTheMenu).assertExists()
        screen.keepScreenshot("plans-a-shared-meal-changes")

        // Another dish for it is asked for both, and the offer says it can be for this plan alone.
        screen.onNode(hasText(text(R.string.plans_swap)) and inTheMenu).performClick()
        screen.waitForText(text(R.string.plans_offer_for_all, "Ewa"))
        screen.keepScreenshot("plans-a-shared-swap")
        screen.onNode(hasText(text(R.string.common_cancel)) and inAWindow).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_offer_title)).fetchSemanticsNodes().isEmpty() }

        // Taking it off its day asks whether off both days or off this one alone.
        screen.onAllNodes(change)[0].performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.plans_remove)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_remove_for_all))
        screen.keepScreenshot("plans-a-shared-removal")
        screen.onNode(hasText(text(R.string.common_cancel)) and inAWindow).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_remove_for_all)).fetchSemanticsNodes().isEmpty() }

        // One press among its changes marks it eaten in both plans.
        screen.onAllNodes(change)[0].performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.plans_eaten_together)) and inTheMenu).performClick()
        screen.waitForTheApi(20_000) {
            Instance.mealEaten(account, planId, shared.mealId) && Instance.mealEaten(account, shared.theirPlanId, shared.theirMealId)
        }
        putAwayRebalance()

        // Its window gives what the whole pot takes, for both portions; both eaten, its split names them and leaves nothing to split.
        screen.onAllNodesWithText(shown(shared.title))[0].performScrollTo().performClick()
        // The sentence's opening, before the first number: the same whether the recipe makes as many servings or not.
        val pot = text(R.string.plans_portion_pot, "\u0000", "\u0000", "\u0000", "\u0000", "\u0000").split("\u0000")[0].trim(' ', '.', ',', '\u00A0')
        screen.waitForText(pot, substring = true)
        screen.onNode(hasText(pot, substring = true) and inAWindow).performScrollTo()
        screen.keepScreenshot("plans-a-pot")
        screen.onNode(hasText(text(R.string.split_open)) and inAWindow).pressInSight()
        screen.waitForText(text(R.string.split_all_eaten))
        // Looked for in the split's window alone: the meal's window under it names the other person too.
        val splitWindow = isDialog() and hasAnyDescendant(hasText(text(R.string.split_all_eaten)))
        val leftOut = text(R.string.split_eaten_left_out, "\u0000").substringBefore("\u0000")
        screen.waitUntil(10_000) {
            listOf(leftOut, "Adam: ", "Ewa: ").all { part -> screen.onAllNodes(hasText(part, substring = true) and hasAnyAncestor(splitWindow)).fetchSemanticsNodes().isNotEmpty() }
        }
        screen.keepScreenshot("plans-a-pot-split-all-eaten")
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(splitWindow)).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.split_all_eaten)).fetchSemanticsNodes().isEmpty() }

        // Its recipe is saved for either person from one row, the two buttons together.
        screen.onNode(hasText(text(R.string.plans_open_recipe)) and inAWindow).pressInSight()
        screen.scrollToText(text(R.string.recipe_save_to_favorites))
        screen.keepScreenshot("recipes-saved-for-two")
        screen.scrollTo(back)
        screen.onNode(back).performClick()

        // The plan is made again for both, or for this plan alone, as its window asks.
        screen.scrollToText(text(R.string.plans_recalculate))
        screen.onNodeWithText(text(R.string.plans_recalculate)).performClick()
        screen.waitForText(text(R.string.plans_reroll_title))
        // Both choices in view, the window scrolled to the last of them.
        screen.onNode(hasText(text(R.string.plans_reroll_for_me_hint)) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("plans-make-again-for-whom")
        screen.onNode(hasText(text(R.string.common_cancel)) and inAWindow).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_reroll_title)).fetchSemanticsNodes().isEmpty() }

        // The list says of the plan with whom it is made.
        screen.scrollTo(back)
        screen.onNode(back).performClick()
        screen.scrollToText(text(R.string.plans_joint_with, "Ewa"))
        screen.keepScreenshot("plans-a-list-together")

        // The diary says of a portion from the pot that a split comes only near it.
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        val fromPot = text(R.string.diary_meal_kcal_from_pot, "\u0000").split("\u0000")[1].trim()
        screen.scrollToText(fromPot, substring = true)
        screen.keepScreenshot("diary-a-pot-portion")
    }

    @Test
    fun theSharedDishesOfAPlanMadeTogetherAreCookedApartUntilSwitchedForTheWholePlanFromTodayOrForADay() {
        val account = Instance.newAccount()
        // Adam eats once more a day than Ewa: that meal is his alone.
        val adam = Instance.newProfile(account, name = "Adam", mealCount = 4)
        val ewa = Instance.newProfile(account, name = "Ewa", mealCount = 3)
        val planId = Instance.planTogether(account, adam, ewa)
        val shared = Instance.sharedMeal(account, planId)
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // Made together, its shared dishes are cooked apart: the switch of the whole plan says so, under its head.
        val whole = hasText(text(R.string.plans_joint_cook_apart)) and isToggleable()
        screen.scrollTo(whole)
        screen.onNode(whole).assertIsOn()
        screen.keepScreenshot("plans-cooked-apart-the-whole-plan")

        // The meal Adam alone eats says whose it is.
        screen.scrollToText(shown(text(R.string.plans_only_chip, "Adam")))
        screen.keepScreenshot("plans-a-meal-only-one-eats")
        screen.scrollTo(whole)

        // Switched off, from today: in one pot in both plans, as the app shows once the plan is back.
        screen.onNode(whole).performClick()
        screen.waitForTheApi(20_000) { !Instance.cooksApart(account, planId, shared.mealId) && !Instance.cooksApart(account, shared.theirPlanId, shared.theirMealId) }
        screen.waitUntil(20_000) { screen.onAllNodes(whole and isOff() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }

        // A day is switched on its own, from its menu.
        val day = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_day_options), formatDayDate(LocalDate.now().toString())))
        screen.scrollTo(day)
        screen.onAllNodes(day)[0].performClick()
        screen.onNode(hasText(text(R.string.plans_day_cook_apart)) and hasAnyAncestor(isPopup())).assertExists()
        screen.keepScreenshot("plans-a-day-cooked-apart-from-its-menu")
        screen.onNode(hasText(text(R.string.plans_day_cook_apart)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.cooksApart(account, planId, shared.mealId) }
        // The whole plan stays in one pot.
        screen.waitUntil(20_000) { screen.onAllNodes(whole and isOff() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aRecipeIsSentAsATextAndAsAPageToPrintFromAMealOfAPlanAndFromItsOwnScreen() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 2, cookAhead = true)
        val dish = Instance.dishToSend(account, planId)
        screen.startSignedIn(account)
        val inTheWindow = hasAnyAncestor(isDialog())

        // From the meal the dish is cooked at, it goes with what the window shows: the lines of its whole cooking, and
        // no figure of it.
        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(text(R.string.plans_cook_days))
        screen.onAllNodesWithText(shown(dish.title))[0].performScrollTo().performClick()
        // The ways to send it stand behind one button beside the window's title.
        val share = hasContentDescription(text(R.string.recipe_share_chooser)) and hasClickAction()
        val way = { words: Int -> screen.onNode(hasText(text(words)) and hasAnyAncestor(isPopup())) }
        screen.onNode(share and inTheWindow).performClick()
        screen.keepScreenshot("plans-a-meal-to-send")
        val fromTheMeal = sharedBy { way(R.string.recipe_share_text).performClick() }
        assertEquals(dish.title, fromTheMeal.getStringExtra(Intent.EXTRA_SUBJECT))
        val mealText = fromTheMeal.getStringExtra(Intent.EXTRA_TEXT).orEmpty().lines()
        assertEquals(dish.title, mealText[0])
        assertTrue(mealText[2], mealText[2].startsWith(text(R.string.recipe_share_ingredients_for, "")))
        assertTrue(mealText[3], mealText[3].startsWith("- ${dish.cookingLine}: "))
        assertTrue(mealText.contains("${text(R.string.recipe_share_method)}:"))
        assertTrue(mealText.contains("1. ${dish.firstStep}"))
        assertFalse(mealText.any { "kcal" in it })

        // As a page to print, under the dish's title: the printing's window is pictured and closed.
        screen.printedAs(dish.title, "plans-a-meal-to-print") {
            screen.onNode(share and inTheWindow).performClick()
            way(R.string.recipe_share_pdf).performClick()
        }

        // The recipe's own screen sends it as it is written there: its own servings and lines. The window's buttons
        // stand under its scrolling part.
        screen.onNode(hasText(text(R.string.plans_open_recipe)) and inTheWindow).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_open_recipe)).fetchSemanticsNodes().isEmpty() }
        screen.waitForText(text(R.string.recipes_nutrition_per_serving))
        screen.onNode(share).performClick()
        screen.keepScreenshot("recipes-a-recipe-to-send")
        val fromTheRecipe = sharedBy { way(R.string.recipe_share_text).performClick() }
        val recipeText = fromTheRecipe.getStringExtra(Intent.EXTRA_TEXT).orEmpty().lines()
        assertEquals(dish.title, recipeText[0])
        // A text for a message has plain spaces where the app holds words together with no-break ones.
        assertEquals(
            "${text(R.string.recipe_share_ingredients_for, plural(R.plurals.plans_portion_recipe, dish.servings, dish.servings.toString()))}:"
                .replace('\u00A0', ' '),
            recipeText[2],
        )
        assertTrue(recipeText[3], recipeText[3].startsWith("- ${dish.recipeLine}: "))
    }

    @Test
    fun theCalendarOpensAPlanAtTheDayChosenAndADayWithoutOneBeginsANewPlan() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val month = YearMonth.now()
        // The plan begins on the first of the month, which is never a day still to come: a meal of one cannot be eaten.
        val planId = Instance.newPlan(account, profileId, days = 3, start = month.atDay(1))
        // A meal of the first day eaten: its cell says so on a line of its own.
        Instance.markEaten(account, planId, Instance.mealAt(account, planId, 0, "breakfast").first)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        screen.scrollToText(text(R.string.plans_calendar_title))

        // The plan's second day says what it holds once the month is read, and opens the plan there.
        val planned = month.atDay(2)
        val free = text(R.string.plans_calendar_day_free, spoken(planned))
        screen.waitUntil(20_000) {
            screen.onAllNodes(dayCell(planned)).fetchSemanticsNodes().any { it.config[SemanticsProperties.ContentDescription].single() != free }
        }
        // The whole month in the picture: the calendar stands under the plans, its marks at its foot.
        screen.scrollTo(hasContentDescription(text(R.string.plans_calendar_marks_help)))
        screen.keepScreenshot("plans-the-calendar")
        // Every day of the month as tall as one that shows all its lines: one with a meal eaten, one of the plan, one free.
        val heights = listOf(month.atDay(1), planned, month.atDay(20)).map { screen.onNode(dayCell(it)).fetchSemanticsNode().boundsInRoot.height }
        assertEquals("the days of the calendar are as tall as each other: $heights", 1, heights.distinct().size)
        // The marks of a day stand in one row, each with its word; what they mean, in sentences, is behind the question mark.
        val marks = hasContentDescription(text(R.string.plans_calendar_marks_help))
        screen.onNode(marks).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.plans_calendar_legend_more)).performScrollTo()
        screen.keepScreenshot("plans-the-calendar-marks")
        screen.onNode(marks).performClick()
        screen.waitUntil(5_000) { screen.onAllNodesWithText(text(R.string.plans_calendar_legend_more)).fetchSemanticsNodes().isEmpty() }
        screen.onNode(dayCell(planned)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(formatDayDate(planned.toString())) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        // The chip is chosen before the day is drawn: the picture waits for the day's figures of macronutrients.
        screen.waitUntil(20_000) {
            screen.onAllNodes(hasContentDescription("${text(R.string.macros_protein)},", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        screen.keepScreenshot("plans-a-plan-at-its-day")
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()

        // A day that no plan holds begins a new plan on it.
        val open = month.atDay(20)
        screen.scrollToText(text(R.string.plans_calendar_title))
        screen.onNode(dayCell(open)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_start_date))
        screen.waitForText(formatDate(open.toString()))
    }

    @Test
    fun aFavouriteSetIsPutOnEveryDayOfAPlanFromItsMenu() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val (recipeId, _) = Instance.aRecipeFor(account, "breakfast", text(R.string.api_language))
        Instance.mark(account, profileId, recipeId, "favorite")
        Instance.newFavoriteSet(account, profileId, "Weekday", mapOf("breakfast" to recipeId))
        val planId = Instance.newPlan(account, profileId, days = 2)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The set picked in the window the plan's menu opens, on every day of the plan, as it begins.
        val options = hasContentDescription(text(R.string.plans_options))
        screen.scrollTo(options)
        screen.onNode(options).performClick()
        screen.onNodeWithText(text(R.string.favorite_sets_apply)).performClick()
        // The profile's sets are read once the window is open.
        screen.waitForText(text(R.string.favorite_sets_apply_pick_set))
        screen.onNode(hasText(text(R.string.favorite_sets_apply_pick_set)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText("Weekday") and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.keepScreenshot("plans-a-favourite-set-to-put-on")
        screen.onNode(hasText(text(R.string.favorite_sets_apply_confirm)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.recipesFor(account, planId, "breakfast") == listOf(recipeId, recipeId) }
        screen.waitUntil(20_000) { screen.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aMealIsMarkedEatenAMealOfOnesOwnAddedAndThePlanDeleted() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId)
        val (title, _) = Instance.firstMeal(account, planId)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The first meal is eaten: the box beside it, named by the meal, says so to the API.
        val eaten = text(R.string.plans_action_for, text(R.string.plans_mark_eaten), title)
        // The meals are below the plan's facts and its day: on a small screen, or at a large font, the list has drawn none
        // of them yet, and is scrolled to the box.
        screen.scrollTo(hasContentDescription(eaten))
        screen.onAllNodesWithContentDescription(eaten)[0].performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.firstMealEaten(account, planId) }
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(eaten) and isOn()).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("plans-a-meal-eaten")
        // The meal that was marked stands where it stood.
        screen.onAllNodesWithContentDescription(eaten)[0].assertIsDisplayed()
        putAwayRebalance()

        // A meal of one's own: one serving and how many, and what that adds to the day before it is sent.
        screen.scrollToText(text(R.string.plans_add_custom_meal))
        screen.onNodeWithText(text(R.string.plans_add_custom_meal)).performClick()
        screen.waitForText(text(R.string.plans_custom_modal_title))
        screen.onNodeWithText(text(R.string.plans_custom_name)).performTextInput("Grandma's soup")
        screen.onNodeWithText(text(R.string.plans_custom_calories)).performScrollTo().performTextInput("300")
        screen.onNodeWithText(text(R.string.plans_custom_protein)).performScrollTo().performTextInput("12")
        screen.onNodeWithText(text(R.string.plans_custom_fat)).performScrollTo().performTextInput("8")
        screen.onNodeWithText(text(R.string.plans_custom_carbs)).performScrollTo().performTextInput("40")
        // The three macronutrients stand side by side, or one under another at a size of text they do not fit beside.
        screen.assertLaidOutAs(
            MACROS_SIDE_BY_SIDE,
            *listOf(R.string.plans_custom_protein, R.string.plans_custom_fat, R.string.plans_custom_carbs).map { hasText(text(it)) }.toTypedArray(),
        )
        screen.onNodeWithText(text(R.string.plans_custom_servings)).performScrollTo().performTextReplacement("2")
        screen.waitForText(text(R.string.plans_custom_total, "600", "24", "16", "80"))
        screen.keepScreenshot("plans-a-meal-of-ones-own")
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.plans_custom_submit)).performClick()
        screen.waitForTheApi(20_000) { Instance.ownMeals(account, planId) == listOf("Grandma's soup") }
        screen.scrollToText("Grandma's soup")
        // Its card says what it comes to: its energy and its protein.
        val soup = screen.onNode(hasText("Grandma's soup") and hasClickAction())
        soup.assertTextContains(heldTogether(text(R.string.diary_meal_kcal, "600")), substring = true)
        soup.assertTextContains(shown(text(R.string.today_protein, "24")), substring = true)
        putAwayRebalance()

        // A meal of one's own by its calories alone: the rest is estimated, and the meal says so.
        screen.scrollToText(text(R.string.plans_add_custom_meal))
        screen.onNodeWithText(text(R.string.plans_add_custom_meal)).performClick()
        screen.waitForText(text(R.string.plans_custom_modal_title))
        screen.onNodeWithText(text(R.string.plans_custom_name)).performTextInput("A sandwich out")
        screen.onNodeWithText(text(R.string.plans_custom_calories)).performScrollTo().performTextInput("450")
        screen.waitForText(text(R.string.plans_custom_total_estimated, "450"))
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.plans_custom_submit)).performClick()
        screen.waitForTheApi(20_000) { Instance.ownMeals(account, planId).contains("A sandwich out") }
        screen.scrollToText("A sandwich out")
        screen.waitForText(text(R.string.plans_estimated_chip))
        screen.keepScreenshot("plans-a-meal-by-its-calories")
        putAwayRebalance()

        // An ingredient of a meal is substituted in a window of its own: its lines first, then what may replace the one chosen.
        val (other, line) = Instance.uneatenMeal(account, planId)
        val changeOther = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), other))
        screen.scrollTo(changeOther)
        screen.onAllNodes(changeOther)[0].performClick()
        screen.onNodeWithText("${text(R.string.plans_substitute_ingr)} ⇄").performClick()
        screen.waitForText(text(R.string.substitute_step_pick))
        // Looked for in the window alone: a meal behind it may be called as an ingredient is.
        screen.onNode(hasShownText(line) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForText(text(R.string.substitute_step_replace, line))
        // A field is a frame 48 dp high at the usual size of text, and grows with a larger one: the search, which has no
        // label and nothing under it, is that frame alone.
        val search = screen.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        if (screen.density.fontScale == 1f) search.assertHeightIsEqualTo(48.dp) else search.assertHeightIsAtLeast(48.dp)
        screen.keepScreenshot("plans-an-ingredient-to-substitute")
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.substitute_step_pick)).fetchSemanticsNodes().isEmpty() }

        // The plan as a table or on paper is the web application's: the menu opens the plan's page there, in the browser.
        val options = hasContentDescription(text(R.string.plans_options))
        screen.scrollTo(options)
        screen.onNode(options).performClick()
        screen.waitForText(text(R.string.web_table_and_print))
        screen.keepScreenshot("plans-the-plan-menu")
        opensSignedInTheBrowser("/meal-plans?profile=$profileId&plan=$planId") {
            screen.onNodeWithText(text(R.string.web_table_and_print)).performClick()
        }

        // The plan is deleted from its menu once that is confirmed, and the list is back.
        screen.onNode(options).performClick()
        screen.onNodeWithText(text(R.string.common_delete)).performClick()
        screen.waitForText(text(R.string.plans_delete_confirm))
        screen.onNode(hasText(text(R.string.common_delete)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.planIds(account, profileId).isEmpty() }
        screen.scrollToText(text(R.string.plans_calendar_title))
    }

    @Test
    fun aDayOfARunningPlanIsGivenAnotherNumberOfMealsAndAMealTakenOffItAndBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 2)
        val (count, _) = Instance.firstDay(account, planId)
        val wanted = if (count < 5) count + 1 else count - 1
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // Today's settings: another number of meals, and what that does said before it is saved.
        screen.dayChange(text(R.string.plans_day_settings))
        screen.waitForText(text(R.string.plans_settings_unchanged))
        screen.onNode(hasText(text(R.string.plans_settings_meal_count)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText(plural(R.plurals.plans_settings_meal_count_option, wanted, wanted)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_settings_other_days))
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_settings_unchanged)).fetchSemanticsNodes().isEmpty() }
        screen.keepScreenshot("plans-the-settings-of-a-day")
        screen.onNode(hasText(text(R.string.plans_settings_save)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(60_000) { Instance.firstDay(account, planId).let { (set, meals) -> set == wanted && meals.size == wanted } }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_settings_title)).fetchSemanticsNodes().isEmpty() }

        // Opened again, the window starts from the day as it is now.
        screen.dayChange(text(R.string.plans_day_settings))
        screen.waitForText(text(R.string.plans_settings_unchanged))
        screen.onNode(hasText(text(R.string.common_cancel)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_settings_title)).fetchSemanticsNodes().isEmpty() }

        // A meal is taken off its day once that is confirmed, with what it does said first.
        val (title, _) = Instance.firstMeal(account, planId)
        val meals = Instance.firstDay(account, planId).second
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), title))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_remove)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_remove_note))
        screen.keepScreenshot("plans-a-meal-taken-off-its-day")
        screen.onNode(hasText(text(R.string.plans_remove_confirm)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.firstDay(account, planId).second.size == wanted - 1 }

        // The card of the meal taken off, not the one of the settings before it, takes the change back whole: the meal
        // comes back on its day.
        val undo = hasText(text(R.string.plans_undo_change)) and hasClickAction()
        screen.waitUntil(20_000) {
            screen.onAllNodes(hasText(text(R.string.plans_rebalance_title))).fetchSemanticsNodes().isNotEmpty() &&
                screen.onAllNodes(undo).fetchSemanticsNodes().isNotEmpty()
        }
        screen.keepScreenshot("plans-a-meal-taken-off-taken-back")
        screen.onNode(undo).performClick()
        screen.waitForTheApi(20_000) { Instance.firstDay(account, planId).second.size == wanted }
        assertEquals(meals.sorted(), Instance.firstDay(account, planId).second.sorted())
    }

    @Test
    fun aPlanWhoseProfilesTargetMovedSaysBothTargetsAndTakesTheProfilesFromToday() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 3)
        // A list of the plan's days: taking the new target says first that the list goes out of date.
        Instance.newShoppingList(account, planId, LocalDate.now(), LocalDate.now().plusDays(2))
        // Ten kilograms less today: the profile's target moves by more than the plan lets pass.
        Instance.logWeight(account, profileId, 70.0, LocalDate.now())
        val (profileTarget, planTarget) = Instance.targetMoved(account, planId)!!
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // Both targets, what taking the profile's does, and what it does to the list.
        val moved = text(R.string.plans_target_moved, profileTarget, planTarget)
        screen.scrollToText(moved)
        val take = hasText(text(R.string.plans_retarget)) and hasClickAction()
        screen.scrollTo(take)
        screen.waitForText(text(R.string.plans_retarget_note))
        screen.waitForText(text(R.string.plans_list_out_of_date_days))
        screen.keepScreenshot("plans-a-target-moved")
        screen.onNode(take).performScrollTo().performClick()
        screen.waitForTheApi(60_000) { Instance.targetMoved(account, planId) == null }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(moved).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aPlanWhoseProfileMovedSaysWhatMovedMarksWhatLeftItsDietAndTakesItFromToday() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, mealCount = 3)
        val planId = Instance.newPlan(account, profileId, days = 3)
        // A meal more a day: the note says both numbers, and adds the times of day from today, the dishes staying.
        Instance.moveProfile(account, profileId, mealCount = 4)
        screen.startSignedIn(account)
        val back = hasContentDescription(text(R.string.common_back))

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        screen.scrollToText(shown(plural(R.plurals.plans_moved_meals, 4, 4, 3)))
        val take = hasText(text(R.string.plans_take_count)) and hasClickAction()
        screen.scrollTo(take)
        screen.waitForText(text(R.string.plans_take_count_note))
        screen.keepScreenshot("plans-a-number-of-meals-moved")
        screen.onNode(take).performScrollTo().performClick()
        screen.waitForTheApi(60_000) { !Instance.moved(account, planId, "mealCountMoved") }
        putAwayRebalance()

        // Another diet: the dishes from today outside it are marked, and one way takes the diet with the rest.
        Instance.moveProfile(account, profileId, dietType = "vegetarian")
        screen.scrollTo(back)
        screen.onNode(back).performClick()
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        val reroll = hasText(text(R.string.plans_moved_reroll)) and hasClickAction()
        screen.scrollTo(reroll)
        screen.waitForText(text(R.string.plans_moved_reroll_note))
        screen.keepScreenshot("plans-a-diet-moved")
        // The day it opens on, today, the plan's first: its dishes outside the diet, where the draw gave it some.
        if (Instance.outsideTheDiet(account, planId, day = 0) > 0) {
            screen.scrollToText(text(R.string.plans_conflict_diet))
            screen.keepScreenshot("plans-a-dish-outside-the-diet")
            screen.scrollTo(reroll)
        }
        screen.onNode(reroll).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_reroll_title))
        val confirm = hasText(text(R.string.plans_reroll_confirm)) and hasAnyAncestor(isDialog())
        screen.waitUntil(30_000) { runCatching { screen.onNode(confirm).assertIsEnabled() }.isSuccess }
        screen.onNode(confirm).performClick()
        screen.waitForTheApi(90_000) { !Instance.moved(account, planId, "dietMoved") }
    }

    @Test
    fun aDayMadeATrainingDayAloneLeavesItsWeekOffTheTargetTillTheWeekIsEvenedOut() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 7)
        // A list of the first three days: what changes them says first that the list goes out of date.
        Instance.newShoppingList(account, planId, LocalDate.now(), LocalDate.now().plusDays(2))
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // Today made a training day: what that does to the week, and the two ways of saving it.
        screen.dayChange(text(R.string.plans_day_settings))
        screen.waitForText(text(R.string.plans_settings_unchanged))
        // The day's own target and its cooking time may stay empty, and say so in their outline.
        val optional = hasStateDescription(text(R.string.common_optional))
        screen.onNode(hasText(text(R.string.plans_settings_own_target)) and hasSetTextAction() and hasAnyAncestor(isDialog())).assert(optional)
        screen.onNode(hasText(text(R.string.plans_settings_cook_time)) and hasSetTextAction() and hasAnyAncestor(isDialog())).assert(optional)
        screen.onNode(hasText(text(R.string.plans_settings_kind)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText(text(R.string.plans_day_kind_training)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        val saveDay = hasText(text(R.string.plans_settings_save_day)) and hasAnyAncestor(isDialog())
        screen.waitUntil(20_000) { screen.onAllNodes(saveDay).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(hasText(text(R.string.plans_list_out_of_date_days)) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("plans-a-day-and-its-week")
        // The rest of what it does to the week stands under its one line: the pace, and what evening the week out does.
        screen.onNode(hasText(text(R.string.plans_settings_week_more)) and hasAnyAncestor(isDialog())).pressInSight()
        val evenNote = plural(R.plurals.plans_settings_week_even_note, 2, "\u0000", 2, "\u0000").substringBefore("\u0000")
        screen.onNode(hasText(evenNote, substring = true) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.keepScreenshot("plans-a-day-and-its-week-more")
        screen.onNode(saveDay).performClick()
        screen.waitForTheApi(60_000) { Instance.firstWeek(account, planId).getBoolean("uneven") }
        // The window's title, not the card's after it, which in Polish has the same words.
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(text(R.string.plans_settings_title)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }

        // The card after the change says, under the change's name, that the list no longer matches the plan.
        screen.waitForText(text(R.string.history_cause_day_settings))
        screen.waitForText(text(R.string.plans_effect_open_list), substring = true)
        screen.keepScreenshot("plans-a-day-changed-and-its-list")
        putAwayRebalance()

        // The plan says the week stands off its target, and evens it out.
        val evenWeek = hasText(text(R.string.plans_even_week)) and hasClickAction()
        screen.scrollTo(evenWeek)
        screen.waitForText(text(R.string.plans_list_out_of_date_days))
        screen.keepScreenshot("plans-a-week-off-its-target")
        screen.onNode(evenWeek).performClick()
        screen.waitForTheApi(60_000) { !Instance.firstWeek(account, planId).getBoolean("uneven") }
        screen.waitUntil(20_000) { screen.onAllNodes(evenWeek).fetchSemanticsNodes().isEmpty() }
        // Evened out, the week's card names the change as the history does and offers to take it back whole; it says
        // nothing of the list, which stopped matching the plan before, as the plan says already.
        screen.waitForText(text(R.string.history_cause_week_evened))
        screen.waitForText(text(R.string.plans_undo_change))
        screen.onNodeWithText(text(R.string.plans_effect_open_list), substring = true).assertDoesNotExist()
        putAwayRebalance()

        // A meal of a day the list covers is to be taken off it: the window says the list goes out of date.
        val (title, _) = Instance.firstMeal(account, planId)
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), title))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_remove)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_settings_list_out_of_date))
        screen.keepScreenshot("plans-a-meal-taken-off-a-listed-day")
        screen.onNode(hasText(text(R.string.common_cancel)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_settings_list_out_of_date)).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun anIngredientIsSubstitutedAndItsWindowOpenedAgainOnTheMealStartsAnew() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        // A day the catalogue suggests a substitute for one of its meals: a few plans are made until one has it.
        var planId = ""
        var found: Instance.Substitutable? = null
        repeat(4) {
            if (found != null) return@repeat
            planId = Instance.newPlan(account, profileId, days = 1)
            found = Instance.substitutableMeal(account, planId)
            if (found == null) Instance.deletePlan(account, planId)
        }
        assumeTrue("No plan made had a meal with a substitute the catalogue suggests.", found != null)
        val (mealId, title, line, substitute) = found!!
        screen.startSignedIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The line leaves for what the catalogue suggests; where that moves a serving's figures, the change is taken.
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), title))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText("${text(R.string.plans_substitute_ingr)} ⇄").performClick()
        screen.waitForText(text(R.string.substitute_step_pick))
        // The window scrolls: what is tapped is scrolled into view first, or the tap lands beside it.
        screen.onNode(hasShownText(line) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForText(text(R.string.substitute_catalogue_suggests))
        screen.onAllNodes(hasShownText(substitute) and hasClickAction() and hasAnyAncestor(isDialog()))[0].pressInSight()
        val accept = hasText(text(R.string.substitute_accept_change)) and hasAnyAncestor(isDialog())
        val apply = hasText(text(R.string.substitute_apply)) and isEnabled()
        screen.waitUntil(20_000) { screen.onAllNodes(accept).fetchSemanticsNodes().isNotEmpty() || screen.onAllNodes(apply).fetchSemanticsNodes().isNotEmpty() }
        if (screen.onAllNodes(accept).fetchSemanticsNodes().isNotEmpty()) screen.onNode(accept).performScrollTo().performClick()
        screen.waitForEnabled(text(R.string.substitute_apply))
        val before = Instance.planRevision(account, planId)
        screen.onNode(hasText(text(R.string.substitute_apply)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.planRevision(account, planId) > before }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.substitute_step_pick)).fetchSemanticsNodes().isEmpty() }

        // Made without a model, the recipe's words can be corrected: they go into it, and the plan reads them.
        screen.onNode(hasText(text(R.string.plans_reword_button)) and hasClickAction()).performClick()
        screen.waitForText(text(R.string.plans_reword_intro))
        screen.onNode(hasText(text(R.string.own_recipe_field_title)) and hasSetTextAction()).performTextReplacement("Moja poprawiona miska")
        screen.putKeyboardAway()
        screen.keepScreenshot("plans-the-words-of-a-swap-corrected")
        screen.onNode(hasText(text(R.string.common_save)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForTheApi(20_000) { Instance.mealTitle(account, planId, mealId) == "Moja poprawiona miska" }
        screen.scrollToText("Moja poprawiona miska")
        putAwayRebalance()

        // Opened again on the meal, the window starts anew and stays open: it does not hand back the substitution it made.
        // The substitution may have reworded the meal's title, which names the way to change it.
        val changed = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), Instance.mealTitle(account, planId, mealId)))
        screen.scrollTo(changed)
        screen.onAllNodes(changed)[0].performClick()
        screen.onNodeWithText("${text(R.string.plans_substitute_ingr)} ⇄").performClick()
        screen.waitForText(text(R.string.substitute_step_pick))
        screen.waitForIdle()
        assertTrue(screen.onAllNodes(hasText(text(R.string.substitute_step_pick)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty())
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).pressInSight()
    }

    @Test
    fun aChangeThatIsRefusedIsSaidWhereItWasPressedHoweverFarDownThePlan() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 1)
        val (mealId, title) = Instance.mealAt(account, planId, 0, "dinner")
        screen.startSignedIn(account)
        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), title))
        screen.scrollTo(change)

        // The day's last meal is marked eaten on another device, which this screen has not heard of: no dish comes in its place.
        Instance.eatElsewhere(account, planId, mealId)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_swap)).performClick()

        val why = hasShownText(text(R.string.error_code_meal_eaten))
        screen.waitUntil(20_000) { screen.onAllNodes(why).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(why).assertIsDisplayed()
        screen.onAllNodes(change)[0].assertIsDisplayed()
        screen.keepScreenshot("plans-a-change-refused")

        // It stays until it is put away.
        screen.onNode(hasText(text(R.string.common_close)) and hasClickAction()).performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(why).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun theSwapsThatWouldUseUpWhatAPlanOpensAreFoundUnderItsPacksAndOneIsTaken() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        // A day's menu opens more than it finishes.
        val planId = Instance.newPlan(account, profileId, days = 1)
        assumeTrue("The plan made leaves no more than a fifth of any pack.", Instance.wastesAPack(account, planId))
        val swaps = Instance.useUpSwaps(account, planId)
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The plan's details unfold into its line of packs, which unfolds into what the plan leaves of each, and the way
        // to use them up.
        val details = hasText(text(R.string.plans_facts)) and hasClickAction()
        screen.waitUntil(20_000) { screen.onAllNodes(details).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(details).performScrollTo().performClick()
        val packs = SemanticsMatcher.keyIsDefined(SemanticsActions.Expand) and hasText(text(R.string.plans_packs_line, "\u0000").substringBefore("\u0000"), substring = true)
        screen.onNode(packs).performScrollTo().performClick()
        screen.scrollToText(text(R.string.plans_use_up_ask))
        screen.onNodeWithText(text(R.string.plans_use_up_ask)).performClick()

        // The screen offers what the API finds for the plan.
        if (swaps == 0) {
            screen.scrollToText(text(R.string.plans_use_up_none))
            return
        }
        val take = text(R.string.plans_offer_take)
        screen.waitUntil(30_000) { screen.onAllNodesWithText(take).fetchSemanticsNodes().size == swaps }
        screen.keepScreenshot("plans-use-up")
        val found = Instance.planRevision(account, planId)
        screen.onAllNodesWithText(take)[0].performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.planRevision(account, planId) > found }
        // The swaps were for the plan as it was: they go with it.
        screen.waitUntil(20_000) { screen.onAllNodesWithText(take).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aToppingGoesOnThePlateOfThePersonWhoseDayTheSharedDishesLeaveOffItsSplitAndIsEatenWithItsMeal() {
        val account = Instance.newAccount()
        // Adam eats high in protein, Ewa vegan: the plant dishes both eat leave his days short of protein, even on a
        // plate of his own.
        val adam = Instance.newProfile(account, name = "Adam", weightKg = 95, dietType = "high_protein", activityLevel = "active", mealCount = 4)
        val ewa = Instance.newProfile(account, name = "Ewa", dietType = "vegan", mealCount = 4)
        val (planId, found) = Instance.toppedPlanTogether(account, adam, ewa)
        val topped = checkNotNull(found) { "eight draws gave no topping on today's plate" }
        screen.startSignedIn(account)
        val inAWindow = hasAnyAncestor(isDialog())

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The meal says what is put on Adam's plate beside the dish both eat.
        val line = text(R.string.plans_topping_line, "\u0000", "\u0000", 0).substringBefore("\u0000") + shown(topped.topping)
        screen.scrollToText(line, substring = true)
        screen.keepScreenshot("plans-a-topping")

        // Its window says it is on his plate alone, not in the pot.
        screen.onAllNodesWithText(shown(topped.title))[0].performScrollTo().performClick()
        val note = text(R.string.plans_topping_note, "\u0000", "\u0000", 0).substringBefore("\u0000")
        screen.waitForText(note, substring = true)
        screen.onNode(hasText(note, substring = true) and inAWindow).performScrollTo()
        screen.keepScreenshot("plans-a-topping-in-the-meal")
        screen.onNode(hasText(text(R.string.common_close)) and inAWindow).pressInSight()

        // Eaten, the diary has it with its meal: the tabs are reached from the list of plans.
        Instance.markEaten(account, planId, topped.mealId)
        val back = hasContentDescription(text(R.string.common_back))
        screen.scrollTo(back)
        screen.onNode(back).performClick()
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        val eaten = text(R.string.diary_meal_topping, "\u0000", "\u0000").substringBefore("\u0000") + shown(topped.topping)
        screen.scrollToText(eaten, substring = true)
        screen.keepScreenshot("diary-a-topping")
    }

    @Test
    fun aLowCarbDayUnderItsBandIsGivenASideOfCarbohydrateNamedAsASideInAPlanOfOne() {
        val account = Instance.newAccount()
        // Low-carb without the grains, legumes and roots its recipes take most of their carbohydrate from: its days fall
        // under the band's floor, and the planner gives one of them a side of good carbohydrate.
        val me = Instance.newProfile(account, dietType = "low_carb", mealCount = 4)
        Instance.leaveOut(account, me, LOW_CARB_STARCHES)
        val (_, found) = Instance.toppedPlan(account, me)
        val topped = checkNotNull(found) { "eight draws gave no side on today's plate" }
        screen.startSignedIn(account)
        val inAWindow = hasAnyAncestor(isDialog())

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The meal says what goes beside its dish, as one person's plan says it: no plate of one of two, no pot.
        val line = text(R.string.plans_topping_line_own, "\u0000", "\u0000", 0).substringBefore("\u0000") + shown(topped.topping)
        screen.scrollToText(line, substring = true)
        val together = text(R.string.plans_topping_line, "\u0000", "\u0000", 0).substringBefore("\u0000")
        screen.onAllNodesWithText(together, substring = true).assertCountEquals(0)
        screen.keepScreenshot("plans-a-side")

        screen.onAllNodesWithText(shown(topped.title))[0].performScrollTo().performClick()
        val note = text(R.string.plans_topping_note_own, "\u0000", "\u0000", 0).substringBefore("\u0000") + shown(topped.topping)
        screen.waitForText(note, substring = true)
        screen.onNode(hasText(note, substring = true) and inAWindow).performScrollTo()
        screen.keepScreenshot("plans-a-side-in-the-meal")
        screen.onNode(hasText(text(R.string.common_close)) and inAWindow).pressInSight()
    }

    @Test
    fun aSharedDishIsServedOnEachPersonsOwnPlateItsWindowSaysBothPlatesAndAPartIsSplitByThem() {
        val account = Instance.newAccount()
        // Adam eats high in protein, Ewa as most do: a dish both eat is served on two plates of their own.
        val adam = Instance.newProfile(account, name = "Adam", weightKg = 95, dietType = "high_protein", activityLevel = "active", mealCount = 4)
        val ewa = Instance.newProfile(account, name = "Ewa", mealCount = 4)
        val (planId, found) = Instance.platedPlanTogether(account, adam, ewa)
        val plated = checkNotNull(found) { "eight draws gave no plate of his own today" }
        screen.startSignedIn(account)
        val inAWindow = hasAnyAncestor(isDialog())

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The meal's window shows both plates of the lines they hold otherwise than the recipe, and how the pot and a part are split.
        screen.scrollToText(shown(plated.title))
        screen.onAllNodesWithText(shown(plated.title))[0].performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_plates_title))
        screen.onNode(hasText(text(R.string.plans_plates_title)) and inAWindow).performScrollTo()
        screen.keepScreenshot("plans-the-plates-in-the-meal")
        screen.onNode(hasText(text(R.string.plans_plates_pot), substring = true) and inAWindow).assertExists()
        screen.onNode(hasText(text(R.string.split_part_risk)) and inAWindow).performScrollTo()

        // Split by one part weighed alone: each plate gets of it what the plan gives it.
        screen.onNode(hasText(text(R.string.split_open)) and inAWindow).pressInSight()
        screen.waitForText(text(R.string.split_plan_intro_parts))
        val splitWindow = isDialog() and hasAnyDescendant(hasText(text(R.string.split_plan_intro_parts)))
        val inSplit = hasAnyAncestor(splitWindow)
        screen.onNode(hasText(text(R.string.split_way_part)) and inSplit).performScrollTo().performClick()
        val line = plated.lines.first { it.share != null }
        val theirs = plated.theirs.first { it.name == line.name }
        screen.onNode(hasText(text(R.string.split_part_which)) and inSplit).performScrollTo().performClick()
        // A dish's ingredients may not all fit the menu at once.
        screen.onNode(hasText(shown(line.name)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.split_on_scale)) and hasSetTextAction() and inSplit).performScrollTo().performTextInput("400")
        val mine = Math.round(400 * line.quantity / (line.quantity + theirs.quantity))
        val amounts = { screen.onAllNodes(grams and inSplit).fetchSemanticsNodes().map(::gramsOf) }
        screen.waitUntil(10_000) { amounts() == listOf(mine, 400 - mine) }
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.split_part_risk)) and inSplit).performScrollTo()
        screen.keepScreenshot("plans-a-part-split-by-the-plates")
        screen.onNode(hasText(text(R.string.common_close)) and inSplit).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.split_plan_intro_parts)).fetchSemanticsNodes().isEmpty() }
        screen.onNode(hasText(text(R.string.common_close)) and inAWindow).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_plates_title)).fetchSemanticsNodes().isEmpty() }

        // Cooked apart, from among its changes: its window says Ewa's portion and both plates of every line, with no pot to split.
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), plated.title))
        screen.onAllNodes(change)[0].performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.plans_cook_apart)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.cooksApart(account, planId, plated.mealId) }
        screen.onAllNodesWithText(shown(plated.title))[0].performScrollTo().performClick()
        screen.waitUntil(10_000) { screen.onAllNodes(hasText("Ewa: ", substring = true) and inAWindow).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(hasText(text(R.string.plans_plates_apart)) and inAWindow).performScrollTo()
        screen.keepScreenshot("plans-the-plates-cooked-apart")
        // Each line of the dish is a row of the plates, one the recipe's proportion as well, beside its line among the ingredients.
        plated.lines.firstOrNull { it.share == null }?.let { same ->
            // A recipe may name one ingredient on two lines: each line is a row of both.
            val lines = plated.lines.count { it.name == same.name }
            check(screen.onAllNodes(hasText(shown(same.name)) and inAWindow).fetchSemanticsNodes().size == 2 * lines) { "${same.name} is no row of the plates" }
        }
        check(screen.onAllNodes(hasText(text(R.string.split_part_risk)) and inAWindow).fetchSemanticsNodes().isEmpty()) {
            "a dish cooked apart has no pot to split"
        }
    }

    /** Puts away the card that says how a change balanced its day, where the change left one. */
    @Test
    fun whatIsLeftOfAMealGoesToAMealOfTheNextDayInAWindowAndComesBackByItsUndo() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 2)
        val (dinnerId, dinner) = Instance.mealAt(account, planId, 0, "dinner")
        val (_, lunch) = Instance.mealAt(account, planId, 1, "lunch")
        screen.startSignedIn(account)
        val inAWindow = hasAnyAncestor(isDialog())

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // Today's dinner: half of it is left, and it goes to tomorrow's lunch.
        val change = hasContentDescription(text(R.string.plans_action_for, text(R.string.plans_change_meal), dinner))
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_leftover_action)).performClick()
        screen.waitForText(text(R.string.plans_leftover_eaten_legend))
        screen.onNode(hasText(text(R.string.plans_leftover_part)) and inAWindow).pressInSight()
        screen.onNode(hasText(text(R.string.plans_leftover_half)) and inAWindow).pressInSight()
        val place = text(R.string.plans_leftover_place, text(R.string.meal_lunch), lunch, "\u0000").substringBefore("\u0000")
        screen.onNode(hasText(shown(place), substring = true) and inAWindow).pressInSight()
        screen.keepScreenshot("plans-a-leftover-window")
        screen.onNode(hasText(text(R.string.plans_leftover_submit)) and hasClickAction()).performClick()
        screen.waitForTheApi(20_000) { Instance.isLeftover(account, planId, 1, "lunch") && Instance.mealEaten(account, planId, dinnerId) }

        // The plan says where it went and is on tomorrow, whose lunch is the leftover.
        screen.waitForText(text(R.string.plans_leftover_done, "\u0000", "\u0000").substringBefore("\u0000"), substring = true)
        putAwayRebalance()
        screen.scrollToText(text(R.string.plans_leftover_from_hint, "\u0000", "\u0000").substringBefore("\u0000"), substring = true)
        screen.keepScreenshot("plans-a-leftover")

        // Undone, the dinner is whole again and tomorrow's lunch is its dish.
        screen.scrollTo(change)
        screen.onAllNodes(change)[0].performClick()
        screen.onNodeWithText(text(R.string.plans_leftover_undo)).performClick()
        screen.waitForText(text(R.string.plans_leftover_undo_title))
        screen.keepScreenshot("plans-a-leftover-undo")
        screen.onNode(hasText(text(R.string.plans_leftover_undo)) and inAWindow).pressInSight()
        screen.waitForTheApi(20_000) { !Instance.isLeftover(account, planId, 1, "lunch") && !Instance.mealEaten(account, planId, dinnerId) }
    }

    private fun putAwayRebalance() {
        val dismiss = text(R.string.plans_rebalance_dismiss)
        if (screen.onAllNodesWithText(dismiss).fetchSemanticsNodes().isNotEmpty()) runCatching { screen.onNodeWithText(dismiss).performClick() }
    }

    /**
     * Chooses the day of [date] by its chip over the day open. The chips are the list's first item, which the list no
     * longer holds once it is scrolled far below them, as a large font scrolls it to a meal: scrolled back to first.
     */
    private fun chooseDay(date: LocalDate) {
        val chip = hasText(formatDayDate(date.toString()))
        screen.scrollTo(chip)
        screen.onNode(chip).performScrollTo().performClick()
    }

    /** The cell of [date] in the calendar: what it says begins with the day's name. */
    private fun dayCell(date: LocalDate): SemanticsMatcher = hasContentDescription("${spoken(date)}:", substring = true)

    private fun spoken(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

    @Test
    fun aMealOfOnesOwnIsARecipeLookedForAndPickedAsTheDiaryPicksOne() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId)
        val language = text(R.string.api_language)
        val (_, recipe) = Instance.recipes(account, 1, language).single()
        val before = Instance.firstDayRecipes(account, planId, language).count { it == recipe }
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()

        // The window opens at the figures typed, as it always did; beside them, what the diary's window picks from.
        screen.scrollToText(text(R.string.plans_add_custom_meal))
        screen.onNodeWithText(text(R.string.plans_add_custom_meal)).performClick()
        screen.waitForText(text(R.string.plans_custom_modal_title))
        screen.onNode(hasText(text(R.string.diary_kind_recipe)) and hasClickAction() and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText(text(R.string.diary_search_recipe)) and hasSetTextAction()).performTextInput(recipe)
        val found = hasText(shown(recipe)) and hasClickAction() and !hasSetTextAction() and hasAnyAncestor(isDialog())
        screen.waitUntil(20_000) { screen.onAllNodes(found).fetchSemanticsNodes().isNotEmpty() }
        screen.putKeyboardAway()
        screen.onNode(found).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_servings_field))
        screen.keepScreenshot("plans-a-meal-of-a-recipe")
        screen.onNode(hasText(text(R.string.plans_custom_submit)) and hasClickAction()).performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_custom_modal_title)).fetchSemanticsNodes().isEmpty() }
        // It goes in as that recipe, beside the day's meals.
        screen.waitForTheApi(20_000) { Instance.firstDayRecipes(account, planId, language).count { it == recipe } == before + 1 }
    }

    /** An amount in whole grams, as a split gives a portion: said in one go with whose it is and its share. */
    private val inGrams = Regex("^\\d+\u00A0g$")
    private val grams = SemanticsMatcher("an amount in grams") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { inGrams.matches(it.text) }
    }

    private fun gramsOf(portion: SemanticsNode): Long =
        portion.config[SemanticsProperties.Text].single { inGrams.matches(it.text) }.text.substringBefore('\u00A0').toLong()
}

/**
 * The grains, legumes and roots that carry most of the carbohydrate of the catalogue's low-carb recipes, by their English
 * names: left out, a low-carb plan's days fall under the band's floor often enough for a journey to find one today
 * (8 draws in 12 gave today a side on instance A, 2026-12-05).
 */
private val LOW_CARB_STARCHES = listOf(
    "Quinoa",
    "Sweet potato",
    "Edamame",
    "Black beans",
    "Kidney beans",
    "Red lentils",
    "Whole-grain bread",
    "Potato",
    "Apple",
)
