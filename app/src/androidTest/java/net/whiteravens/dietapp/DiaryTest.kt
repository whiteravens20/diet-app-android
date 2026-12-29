// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.Manifest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.airplaneMode
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.eatenToday
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.HELD_DOT
import net.whiteravens.dietapp.testing.heldTogether
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import org.json.JSONObject
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import net.whiteravens.dietapp.testing.savedStateHolds
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight
import net.whiteravens.dietapp.testing.waitForTheDay
import org.junit.Assert.assertTrue

/**
 * The diary: what was eaten today on the dashboard and written from there, a recipe and an ingredient
 * found and written, an entry changed and taken out, the plan's day and its meals seen from the diary
 * and the other way, a day copied, and what is written without a network.
 */
@RunWith(AndroidJUnit4::class)
class DiaryTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @After
    fun backOnline() = screen.airplaneMode(false)

    private fun number(value: Int) = NumberFormat.getNumberInstance(Locale.getDefault()).apply { isGroupingUsed = false }.format(value)

    /** What is clickable in the window in front: the same words may stand on the screen under it. */
    private fun inTheWindow(words: String): SemanticsMatcher = hasText(words) and hasClickAction() and hasAnyAncestor(isDialog())

    /** Opens the diary from the bar's "More". */
    private fun openTheDiary() {
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
    }

    /** The unit of an amount in the window, chosen as it is called there. */
    private fun chooseUnit(name: String) {
        screen.onNode(hasText(text(R.string.diary_unit)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText(name) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }

    /** The day's button to add to it, reached first: the day's water card stands above it. */
    private fun pressAdd() {
        val add = hasText(text(R.string.diary_add_title)) and hasClickAction()
        screen.scrollTo(add)
        screen.onNode(add).performScrollTo().performClick()
    }

    /** The way back, wherever the list was scrolled to: a header scrolled far enough is no longer composed. */
    private fun goBack() {
        screen.scrollTo(hasContentDescription(text(R.string.common_back)))
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()
    }

    /** A meal of one's own written in the open window, by its calories alone. The first of its name is the kind's own chip. */
    private fun writeMeal(name: String, calories: String) {
        screen.onAllNodes(inTheWindow(text(R.string.diary_kind_meal)))[0].pressInSight()
        screen.onNode(hasText(text(R.string.diary_meal_name)) and hasSetTextAction()).performScrollTo().performTextInput(name)
        screen.onNode(hasText(text(R.string.diary_calories)) and hasSetTextAction()).performScrollTo().performTextInput(calories)
        screen.putKeyboardAway()
    }

    /** The open window's button that writes what it holds; the window goes. */
    private fun submit() {
        screen.onNode(inTheWindow(text(R.string.diary_submit))).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodes(inTheWindow(text(R.string.diary_submit))).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun eachMacroOfTheDayIsSaidAgainstTheKindTheProfileKeepsItAs() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.changeProfile(
            account,
            profileId,
            JSONObject().put("macroKinds", JSONObject().put("protein", "least").put("fat", "most").put("carbs", "aim")),
        )
        Instance.writeInTheDiary(account, profileId, "Owsianka", 400)
        screen.startSignedIn(account)
        openTheDiary()

        // Protein short of its least and fat within its most, said as the profile keeps them; carbohydrate as its aim.
        val opening = { id: Int -> InstrumentationRegistry.getInstrumentation().targetContext.getString(id).substringBefore("%") }
        val least = hasContentDescription(opening(R.string.diary_of_least_under), substring = true)
        val most = hasContentDescription(opening(R.string.diary_in_band_ceiling), substring = true)
        screen.waitUntil(20_000) { screen.onAllNodes(least).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(most).assertExists()
        screen.onNode(least).performScrollTo()
        screen.keepScreenshot("diary-macro-kinds")
    }

    @Test
    fun aMealOfOnesOwnTypedInTheWindowIsKeptForWhenAndroidEndsTheApp() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        openTheDiary()

        pressAdd()
        writeMeal("Grandma's stew", "640")

        // What Android keeps of the app when it ends it in the background, and opens the window again from.
        assertTrue("the meal typed is not in the saved state", screen.savedStateHolds("Grandma's stew"))
    }

    @Test
    fun theDiaryGoesThroughTheProfilesWeeksInSumAWeekAtATime() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        openTheDiary()

        // The last seven days, folded to one line under the day's entries; opened, of a new profile with nothing
        // written, and no week after them.
        val week = hasText(text(R.string.week_title)) and hasClickAction()
        screen.scrollTo(week)
        screen.onNode(week).performClick()
        screen.scrollToText(text(R.string.week_nothing))
        val next = hasText(text(R.string.week_next)) and hasClickAction()
        screen.scrollTo(next)
        screen.onNode(next).assertIsNotEnabled()
        screen.keepScreenshot("diary-the-last-seven-days")

        // A week back, and forth again.
        screen.onNode(hasText(text(R.string.week_previous)) and hasClickAction()).performScrollTo().performClick()
        screen.scrollToText(text(R.string.week_title_of))
        screen.onNode(next).performScrollTo().assertIsEnabled().performClick()
        screen.scrollToText(text(R.string.week_title))
    }

    @Test
    fun whatWasEatenTodayIsOnTheDashboardAndWrittenFromIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val target = number(Instance.dailyTarget(account, profileId))
        screen.startSignedIn(account)

        screen.waitForText(eatenToday("0", target))
        screen.keepScreenshot("diary-today-on-the-dashboard")

        // Its button opens the window to write something, over the diary of today.
        screen.onNode(hasText(text(R.string.diary_add)) and hasClickAction()).performClick()
        screen.waitForText(text(R.string.diary_search_recipe))
        screen.keepScreenshot("diary-the-window-on-a-recipe")
        writeMeal("Grandma's soup", "300")
        screen.waitForText(text(R.string.diary_adds_line, "300"))
        screen.keepScreenshot("diary-the-window-on-a-meal-of-ones-own")
        submit()

        // Written by its calories alone, its macronutrients are the API's estimate, and said to be.
        screen.scrollToText("Grandma's soup")
        screen.waitForText("≈ ${text(R.string.diary_estimated)}")
        screen.keepScreenshot("diary-an-entry-of-ones-own")
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf("Grandma's soup") }

        // Back on the dashboard, the day is read anew.
        goBack()
        screen.waitForText("≈ ${eatenToday("300", target)}")
    }

    @Test
    fun aWindowSaysWhatIsWrongWithWhatItHolds() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        openTheDiary()
        pressAdd()

        // Nothing is picked: a recipe cannot be written yet, and the window says what it waits for.
        screen.waitForText(text(R.string.diary_pick_recipe_first))

        screen.onNode(inTheWindow(text(R.string.diary_kind_meal))).pressInSight()
        screen.onNode(hasText(text(R.string.diary_calories)) and hasSetTextAction()).performScrollTo().performTextInput("99999")
        screen.putKeyboardAway()
        screen.onNode(inTheWindow(text(R.string.diary_submit))).pressInSight()

        screen.waitForText(text(R.string.refusal_empty))
        screen.waitForText(text(R.string.refusal_at_most, number(5000)))
        screen.keepScreenshot("diary-the-window-refusing")
        screen.onNode(inTheWindow(text(R.string.common_cancel))).pressInSight()
        // The day's last meal of the profile, below the rest of the day: reached, not waited for.
        screen.scrollTo(hasContentDescription(text(R.string.diary_add_to, text(R.string.meal_dinner))))
    }

    @Test
    fun aRecipeAndAnIngredientAreFoundWrittenChangedAndTakenOut() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val language = text(R.string.api_language)
        val (_, recipe) = Instance.recipes(account, 1, language).single()
        val (_, ingredient) = Instance.ingredient(account, "Large egg", language)
        screen.startSignedIn(account)
        openTheDiary()

        // A recipe found by its title, in a serving and a half.
        pressAdd()
        screen.onNode(hasText(text(R.string.diary_search_recipe)) and hasSetTextAction()).performTextInput(recipe)
        val foundRecipe = hasText(shown(recipe)) and hasClickAction() and !hasSetTextAction()
        screen.waitUntil(20_000) { screen.onAllNodes(foundRecipe).fetchSemanticsNodes().isNotEmpty() }
        screen.putKeyboardAway()
        screen.keepScreenshot("diary-a-recipe-found")
        screen.onNode(foundRecipe).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.diary_servings_field)) and hasSetTextAction()).performScrollTo().performTextReplacement("1,5")
        screen.putKeyboardAway()
        submit()
        screen.scrollToText(recipe)
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf(recipe) }

        // An ingredient found by its name, in pieces: the window says what the typed pieces weigh; in grams nothing more,
        // and in pieces again the weight is back.
        pressAdd()
        screen.onNode(inTheWindow(text(R.string.diary_kind_ingredient))).pressInSight()
        screen.onNode(hasText(text(R.string.diary_search_ingredient)) and hasSetTextAction()).performTextInput(ingredient)
        val foundIngredient = hasText(shown(ingredient)) and hasClickAction() and !hasSetTextAction()
        screen.waitUntil(20_000) { screen.onAllNodes(foundIngredient).fetchSemanticsNodes().isNotEmpty() }
        screen.putKeyboardAway()
        screen.onNode(foundIngredient).performScrollTo().performClick()
        chooseUnit(text(R.string.unit_name_piece))
        screen.onNode(hasText(text(R.string.diary_quantity)) and hasSetTextAction()).performScrollTo().performTextInput("3")
        screen.putKeyboardAway()
        // Eggs of 55 g: three are 165 g, four 220 g.
        fun weighs(grams: Int) = hasText(heldTogether(text(R.string.amount_g, "$grams")), substring = true)
        fun waitFor(grams: Int, shown: Boolean) =
            screen.waitUntil(20_000) { screen.onAllNodes(weighs(grams)).fetchSemanticsNodes().isNotEmpty() == shown }
        waitFor(165, shown = true)
        screen.keepScreenshot("diary-pieces-say-what-they-weigh")
        chooseUnit("g")
        waitFor(165, shown = false)
        chooseUnit(text(R.string.unit_name_piece))
        waitFor(165, shown = true)
        screen.keepScreenshot("diary-an-ingredient-picked")
        submit()
        screen.scrollToText(ingredient)
        screen.waitForTheApi { Instance.diaryEntries(account, profileId).toSet() == setOf(recipe, ingredient) }

        // Changed: the amount as it was given, in its pieces with what they weigh, and the figures the API works out anew.
        screen.onNodeWithContentDescription(text(R.string.diary_edit_label, ingredient)).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_edit_title))
        waitFor(165, shown = true)
        screen.keepScreenshot("diary-the-window-changing-an-entry")
        screen.onNode(hasText("3") and hasSetTextAction()).performTextReplacement("4")
        screen.putKeyboardAway()
        waitFor(220, shown = true)
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()
        screen.waitForText(heldTogether(plural(R.plurals.amount_piece, 4, "4")), substring = true)
        screen.keepScreenshot("diary-a-day-with-entries")

        // Taken out, without a question: it is written again as easily.
        screen.onNodeWithContentDescription(text(R.string.diary_remove_label, ingredient)).performScrollTo().performClick()
        screen.keepScreenshot("diary-an-entry-taken-out")
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf(recipe) }
        screen.waitUntil(20_000) { screen.onAllNodesWithText(shown(ingredient)).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aPlansDaySaysWhatTheDiaryAddsAndItsMealsAreMarkedFromTheDiary() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val planId = Instance.newPlan(account, profileId)
        val (title, _) = Instance.firstMeal(account, planId)
        Instance.writeInTheDiary(account, profileId, "A large dinner", 3000)
        screen.startSignedIn(account)

        // The plan's day counts it, and says how much of what it holds it is.
        screen.openTheDashboardsMore()
        screen.scrollToText(text(R.string.overview_title_active))
        screen.onNode(hasText(text(R.string.overview_open)) and hasClickAction()).performScrollTo().performClick()
        val line = plural(R.plurals.plans_diary_line, 1, 1, number(3000))
        screen.scrollToText(line)
        screen.keepScreenshot("diary-as-a-plans-day-says-it")

        // What to do of a day over its target is asked in a window its mark opens: how far off it is, and the ways.
        screen.onNode(hasText(text(R.string.plans_day_over)) and hasClickAction()).performScrollTo().performClick()
        val question = hasText(text(R.string.plans_off_target_question_over).substringBefore("%"), substring = true) and hasAnyAncestor(isDialog())
        screen.waitUntil(20_000) { screen.onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(hasText(text(R.string.plans_spread)) and hasAnyAncestor(isDialog())).assertExists()
        screen.keepScreenshot("plans-a-day-over-its-target-asks")
        screen.onNode(hasText(text(R.string.common_close)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitUntil(20_000) { screen.onAllNodes(question).fetchSemanticsNodes().isEmpty() }

        // The entry itself stands in the plan's day, under the dinner, marked as the diary's.
        screen.scrollToText("A large dinner")
        screen.waitForText(text(R.string.plans_from_diary_chip))
        screen.keepScreenshot("diary-an-entry-in-the-plans-day")

        // From the plan's day to its diary, a link in sight beside the day's history.
        val toTheDiary = hasText(text(R.string.plans_open_diary)) and hasClickAction()
        screen.scrollTo(toTheDiary)
        screen.onNode(toTheDiary).performScrollTo().performClick()
        screen.waitForScreen(text(R.string.diary_title))
        screen.scrollToText(text(R.string.diary_plan_over))
        screen.keepScreenshot("diary-the-plans-day-over-its-target")

        // A meal of the plan marked eaten from the diary is eaten on the plan.
        val eaten = hasContentDescription(text(R.string.diary_eaten_of, title))
        screen.scrollTo(eaten)
        screen.onAllNodes(eaten)[0].performClick()
        screen.waitForTheApi { Instance.firstMealEaten(account, planId) }
        screen.waitUntil(20_000) { screen.onAllNodes(eaten and isOn()).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("diary-a-meal-of-the-plan-eaten")

        // A meal of the plan opens from the diary in its window, as the plan shows it; closing the window comes back to
        // the diary.
        screen.onAllNodes(hasText(shown(title), substring = true) and hasClickAction())[0].performScrollTo().performClick()
        val inTheWindow = hasAnyAncestor(isDialog())
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(text(R.string.recipes_ingredients)) and inTheWindow).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("diary-a-meal-of-the-plan-opened")
        screen.onNode(hasText(text(R.string.common_close)) and inTheWindow).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        screen.onAllNodes(eaten)[0].assertExists()
    }

    @Test
    fun aMealOfOnesOwnIsChangedByItsNameAndFiguresAMacronutrientLeftEmptyEstimated() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        // Written by its energy alone: its macronutrients are estimated.
        Instance.writeInTheDiary(account, profileId, "Soup", 300)
        screen.startSignedIn(account)
        openTheDiary()

        // The day's entries come after the diary's head: the entry is reached once the list has it.
        val edit = hasContentDescription(text(R.string.diary_edit_label, "Soup"))
        screen.scrollTo(edit)
        screen.onNode(edit).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_edit_title))
        val calories = hasText(text(R.string.diary_calories)) and hasSetTextAction()
        val protein = hasText(text(R.string.diary_protein)) and hasSetTextAction()
        screen.onNode(calories).assert(hasText("300", substring = true))
        screen.keepScreenshot("diary-changing-a-meal-of-ones-own")

        screen.onNode(hasText(text(R.string.diary_meal_name)) and hasSetTextAction()).performScrollTo().performTextReplacement("Soup with bread")
        screen.onNode(calories).performScrollTo().performTextReplacement("450")
        screen.onNode(protein).performScrollTo().performTextReplacement("20")
        screen.putKeyboardAway()
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()

        // The protein given is kept; fat and carbohydrate are estimated from what it leaves of the energy.
        screen.waitForTheApi {
            Instance.diaryFigures(account, profileId) == listOf(Triple("Soup with bread", 450 to 20, listOf("fat", "carbs")))
        }
        screen.waitForText(shown("Soup with bread"))
    }

    @Test
    fun anotherDayIsCopiedIntoThisOneOnce() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.writeInTheDiary(account, profileId, "Yesterday's stew", 400, LocalDate.now().minusDays(1))
        screen.startSignedIn(account)
        openTheDiary()

        // Beside the date, which comes once the profiles are read: a window, the day before already picked.
        val copy = hasText(text(R.string.diary_copy_title)) and hasClickAction()
        screen.scrollTo(copy)
        screen.onNode(copy).performClick()
        val (before, after) = text(R.string.diary_copy_button, "\u0000").split("\u0000")
        val button = hasClickAction() and hasText(before, substring = true) and hasText(after, substring = true)
        screen.waitUntil(10_000) { screen.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("diary-the-copying-window")
        screen.onNode(button).performClick()

        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf("Yesterday's stew") }
        // The window goes once the copy is made, and the day says what came, under its date.
        screen.waitUntil(10_000) { screen.onAllNodes(button).fetchSemanticsNodes().isEmpty() }
        screen.scrollToText(plural(R.plurals.diary_copied, 1, 1))
        screen.keepScreenshot("diary-a-day-copied")
    }

    @Test
    fun whatIsWrittenWithoutANetworkWaitsAndIsInTheDiaryOnceTheNetworkIsBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val target = number(Instance.dailyTarget(account, profileId))
        screen.startSignedIn(account)
        openTheDiary()
        screen.waitForText(text(R.string.diary_eaten_line, "0", target))

        screen.airplaneMode(true)
        pressAdd()

        // A search needs a connection, and says what can be written without one.
        screen.onNode(inTheWindow(text(R.string.diary_kind_recipe))).pressInSight()
        screen.onNode(hasText(text(R.string.diary_search_recipe)) and hasSetTextAction()).performTextInput("oats")
        screen.waitForText(text(R.string.diary_search_offline))
        screen.putKeyboardAway()
        screen.keepScreenshot("diary-a-search-without-a-network")

        writeMeal("A sandwich", "400")
        submit()

        // It is there, marked, with what is known of it; the sum is the server's, and says what it leaves out.
        screen.scrollToText("A sandwich")
        screen.waitForText(text(R.string.change_waiting))
        screen.waitForText(heldTogether(text(R.string.diary_meal_kcal, "400")), substring = true)
        screen.scrollToText(text(R.string.diary_eaten_line, "0", target))
        screen.waitForText(plural(R.plurals.diary_sum_leaves_out, 1, 1))
        screen.keepScreenshot("diary-an-entry-waiting")

        // With the network back it goes by itself, and the day is read as the server has it.
        screen.airplaneMode(false)
        screen.waitForTheApi(90_000) { Instance.diaryEntries(account, profileId) == listOf("A sandwich") }
        // Written by its calories alone, its figures are an estimate, and the line says so.
        screen.waitForText("≈ ${text(R.string.diary_eaten_line, "400", target)}", timeoutMillis = 30_000)
        screen.waitUntil(30_000) { screen.onAllNodesWithText(text(R.string.change_waiting)).fetchSemanticsNodes().isEmpty() }
        screen.keepScreenshot("diary-an-entry-sent")
    }

    @Test
    fun anEntryThatWaitsIsTakenBackUnsent() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val target = number(Instance.dailyTarget(account, profileId))
        screen.startSignedIn(account)
        openTheDiary()
        screen.waitForText(text(R.string.diary_eaten_line, "0", target))

        screen.airplaneMode(true)
        pressAdd()
        writeMeal("Second thoughts", "100")
        submit()
        screen.scrollToText("Second thoughts")

        screen.onNodeWithContentDescription(text(R.string.diary_remove_label, "Second thoughts")).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodesWithText("Second thoughts").fetchSemanticsNodes().isEmpty() }

        // With the network back nothing of it goes: what is written next is all the server has.
        screen.airplaneMode(false)
        pressAdd()
        writeMeal("A sure thing", "100")
        submit()
        screen.waitForTheApi(30_000) { Instance.diaryEntries(account, profileId) == listOf("A sure thing") }
    }

    /** The kind of product chosen in the open window, and what is typed into its field. */
    private fun typeForAProduct(words: String) {
        screen.onNode(inTheWindow(text(R.string.diary_kind_product))).pressInSight()
        typeAgainForAProduct(words)
    }

    private fun typeAgainForAProduct(words: String) {
        screen.onNode(hasText(text(R.string.diary_product_field)) and hasSetTextAction()).performScrollTo().performTextReplacement(words)
    }

    @Test
    fun aBeerOfOnesOwnSaysItsAlcoholOnItsLabelAndTheDaySaysWhatOfItWasAlcohol() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)

        openTheDiary()
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))
        typeForAProduct("piwo jasne")
        screen.waitForText(text(R.string.diary_product_nothing_here))
        screen.onNode(inTheWindow(text(R.string.diary_product_add_own))).pressInSight()

        // The instance takes a product's alcohol: the form asks for it, in % vol.
        screen.waitForText(text(R.string.products_add_title))
        screen.onNode(hasText(text(R.string.products_name)) and hasSetTextAction()).performScrollTo().performTextReplacement("Piwo jasne")
        screen.onNode(hasText(text(R.string.products_calories)) and hasSetTextAction()).performScrollTo().performTextReplacement("43")
        screen.onNode(hasText(text(R.string.products_alcohol)) and hasSetTextAction()).performScrollTo().performTextReplacement("5")
        screen.putKeyboardAway()
        screen.keepScreenshot("alcohol-the-form")
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()

        // Picked at once: its label in the window says its alcohol.
        screen.waitForText(text(R.string.diary_product_source_own))
        screen.onNode(hasText(text(R.string.diary_label_by_volume, decimal(5.0))) and hasAnyAncestor(isDialog())).performScrollTo()
        screen.onNode(hasText(text(R.string.diary_label_alcohol)) and hasAnyAncestor(isDialog())).assertExists()
        screen.keepScreenshot("alcohol-the-label")
        screen.onNode(hasText("${text(R.string.diary_quantity)} (g)") and hasSetTextAction()).performScrollTo().performTextReplacement("500")
        screen.putKeyboardAway()
        submit()
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf("Piwo jasne") }

        // The day says what of what was eaten was alcohol: 5 % vol of 500 hold 19.7 g, 138 kcal.
        screen.scrollToText(text(R.string.diary_eaten_alcohol, decimal(19.7), number(138)))
        screen.keepScreenshot("alcohol-the-day")

        // The diary alone says it: today's card on the dashboard gives the day's figures without it.
        goBack()
        screen.openTab(text(R.string.tab_dashboard))
        // The beer's macronutrients are estimated from its energy: the day's figure says so.
        screen.waitForText("≈ ${eatenToday(number(215), number(Instance.dailyTarget(account, profileId)))}")
        val alcohol = text(R.string.diary_eaten_alcohol, "", "").substringBefore(":")
        screen.onAllNodes(hasText(alcohol, substring = true)).assertCountEquals(0)
    }

    /** A figure with its fraction as the app shows it in the phone's language. */
    private fun decimal(value: Double) =
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(value)

    @Test
    fun aProductOfOnesOwnIsWrittenWhereNothingIsFoundAndGoesIntoTheDay() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)

        openTheDiary()
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))
        typeForAProduct("chleb babci")
        screen.waitForText(text(R.string.diary_product_nothing_here))
        screen.onNode(inTheWindow(text(R.string.diary_product_add_own))).pressInSight()

        // What cannot be right is said of its field before anything is sent.
        screen.waitForText(text(R.string.products_add_title))
        screen.putKeyboardAway()
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()
        screen.waitForText(text(R.string.products_err_name))
        screen.waitForText(text(R.string.products_err_calories))
        screen.keepScreenshot("products-the-form-says-what-is-wrong")

        screen.onNode(hasText(text(R.string.products_name)) and hasSetTextAction()).performScrollTo().performTextReplacement("Chleb babci")
        screen.onNode(hasText(text(R.string.products_calories)) and hasSetTextAction()).performScrollTo().performTextReplacement("245")
        screen.putKeyboardAway()
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()

        // Picked at once, as what the entry is made of, and said to be one's own.
        screen.waitForText(text(R.string.diary_product_source_own))
        screen.keepScreenshot("diary-a-product-of-ones-own-picked")
        screen.onNode(hasText("${text(R.string.diary_quantity)} (g)") and hasSetTextAction()).performScrollTo().performTextReplacement("100")
        screen.waitForText(text(R.string.diary_adds_line, "245"))
        screen.putKeyboardAway()
        submit()
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf("Chleb babci") }
        // Its figures are said to be one's own, not those of Open Food Facts.
        screen.scrollToText("Chleb babci")
        screen.waitForText(text(R.string.diary_entry_source_own))

        // Found again by its name, marked as one's own.
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))
        typeForAProduct("chleb babci")
        screen.waitForText("${heldTogether(text(R.string.diary_per_100, "245", "g"))}$HELD_DOT${text(R.string.diary_product_own_mark)}")
    }

    @Test
    fun aProductIsFoundByItsNameWrittenInAnAmountAndChanged() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)

        openTheDiary()
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))
        typeForAProduct("mleko probne")
        screen.waitForText("Mleko próbne 3,2%, Próbna Marka")
        screen.keepScreenshot("diary-a-product-found")
        screen.onNode(inTheWindow("Mleko próbne 3,2%, Próbna Marka")).pressInSight()

        // What its label says, with what it does not say said to be so, and where it comes from.
        screen.waitForText(text(R.string.diary_label_energy))
        screen.waitForText(text(R.string.diary_label_unknown))
        screen.waitForText(text(R.string.diary_adds_line, "150"))
        screen.putKeyboardAway()
        screen.keepScreenshot("diary-a-product-picked")
        screen.onNodeWithText(text(R.string.diary_product_source_name)).performScrollTo()
        screen.keepScreenshot("diary-a-product-and-its-source")
        submit()

        screen.scrollToText("Mleko próbne 3,2%, Próbna Marka")
        screen.waitForText(text(R.string.diary_entry_source))
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf("Mleko próbne 3,2%, Próbna Marka") }
        screen.keepScreenshot("diary-a-product-written")

        // Changed in its own unit.
        screen.onNodeWithContentDescription(text(R.string.diary_edit_label, "Mleko próbne 3,2%, Próbna Marka")).performClick()
        screen.onNode(hasText("${text(R.string.diary_quantity)} (ml)") and hasSetTextAction()).performTextReplacement("500")
        screen.awaitTheKeyboard()
        screen.onNode(inTheWindow(text(R.string.common_save))).pressInSight()
        screen.waitForText(heldTogether(text(R.string.diary_meal_kcal, "300")), substring = true)
    }

    @Test
    fun anEntryOfAProductOfTheBaseGoesOnToTheReadersCorrectionWhichSearchesFindInItsPlace() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        val milk = "Mleko próbne 3,2%, Próbna Marka"

        openTheDiary()
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))
        typeForAProduct("mleko probne")
        screen.waitForText(milk)
        screen.onNode(inTheWindow(milk)).pressInSight()
        screen.waitForText(text(R.string.diary_product_correct_hint))
        screen.putKeyboardAway()
        submit()
        screen.waitForTheApi { Instance.diaryEntries(account, profileId) == listOf(milk) }

        // The entry's window offers the correction; the form starts from what the base says.
        screen.scrollTo(hasContentDescription(text(R.string.diary_edit_label, milk)))
        screen.onNodeWithContentDescription(text(R.string.diary_edit_label, milk)).performScrollTo().performClick()
        screen.onNode(inTheWindow(text(R.string.diary_entry_correct))).pressInSight()
        // The entry's button is worded as the form's title: the form is open once its intro shows.
        screen.waitForText(text(R.string.products_correct_intro))
        screen.keepScreenshot("diary-a-product-corrected")
        screen.onNode(hasText(text(R.string.products_calories)) and hasSetTextAction()).performScrollTo().performTextReplacement("70")
        screen.putKeyboardAway()
        // The form lies over the entry's window, which has a Save of its own: the form's is the one with its intro.
        val theForm = isDialog() and hasAnyDescendant(hasText(text(R.string.products_correct_intro)))
        screen.onNode(hasText(text(R.string.common_save)) and hasClickAction() and hasAnyAncestor(theForm)).performClick()

        // The entry is of the correction now, and a search finds the correction in the base's place.
        screen.scrollToText(milk)
        screen.waitForText(text(R.string.diary_entry_source_own))
        screen.keepScreenshot("diary-an-entry-of-a-correction")
        pressAdd()
        typeForAProduct("mleko probne")
        screen.waitForText(text(R.string.diary_product_own_mark), substring = true)
    }

    @Test
    fun aCodeIsAskedAboutOnAWordAndWhatIsWrongWithItIsSaid() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)

        openTheDiary()
        pressAdd()
        screen.waitForText(text(R.string.diary_search_recipe))

        // A slip of the finger is said at once, and asks nobody.
        typeForAProduct("5900512320358")
        screen.awaitTheKeyboard()
        screen.onNode(inTheWindow(text(R.string.diary_product_check))).pressInSight()
        screen.waitForText(text(R.string.diary_product_code_bad))
        screen.keepScreenshot("diary-a-code-mistyped")

        // Open Food Facts cannot be reached from the instance of these tests: that is said, with the way on.
        typeAgainForAProduct("5901112223330")
        screen.onNode(inTheWindow(text(R.string.diary_product_check))).pressInSight()
        screen.waitForText(text(R.string.diary_product_as_own))
        screen.keepScreenshot("diary-a-code-that-cannot-be-asked-about")

        // A product of the instance's own table, whose figures do not add up: it can be written, with a word.
        typeAgainForAProduct("5901234123457")
        screen.onNode(inTheWindow(text(R.string.diary_product_check))).pressInSight()
        screen.waitForText("Baton próbny")
        screen.waitForText(text(R.string.diary_product_doubtful))
        screen.putKeyboardAway()
        screen.keepScreenshot("diary-a-product-that-does-not-add-up")

        // One without figures cannot, and becomes a meal of its name.
        screen.onNode(inTheWindow(text(R.string.diary_change_pick))).pressInSight()
        typeAgainForAProduct("4001724819806")
        screen.onNode(inTheWindow(text(R.string.diary_product_check))).pressInSight()
        screen.waitForText(text(R.string.diary_product_no_figures))
        screen.onNode(inTheWindow(text(R.string.diary_product_as_own))).pressInSight()
        screen.onNode(hasText(text(R.string.diary_meal_name)) and hasSetTextAction()).performScrollTo()
        screen.waitForText("Bez etykiety próbny")
    }

    @Test
    fun theDiarysOwnScanOpensTheCameraOverItsWindow() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.CAMERA)
        screen.startSignedIn(account)
        openTheDiary()

        // Beside the day's button to add to it.
        val scan = hasText(text(R.string.diary_product_scan)) and hasClickAction()
        screen.scrollTo(scan)
        screen.keepScreenshot("diary-add-and-scan")
        screen.onNode(scan).performScrollTo().performClick()
        screen.waitForText(text(R.string.scanner_title))

        // Typing the code leads back to the window, on a product.
        screen.onNodeWithText(text(R.string.scanner_type_instead)).performClick()
        screen.waitForText(text(R.string.diary_product_field))
    }

    @Test
    fun theCameraIsOfferedAndCanBePutAside() {
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.CAMERA)
        screen.startSignedIn(account)

        screen.waitForTheDay()
        screen.onNode(hasText(text(R.string.diary_product_scan)) and hasClickAction()).performClick()
        screen.waitForText(text(R.string.scanner_title))
        screen.keepScreenshot("diary-the-camera")

        // Typing the code is always there, and leads back to the window, on a product.
        screen.onNodeWithText(text(R.string.scanner_type_instead)).performClick()
        screen.waitForText(text(R.string.diary_product_field))
    }
}
