// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.assertLaidOutAs
import net.whiteravens.dietapp.ui.screens.recipes.SERVINGS_AND_TIMES
import net.whiteravens.dietapp.testing.clickFirst
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.heldTogether
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForEnabled
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The meals of a day in their order, with the names a card gives them at its head. */
private val MEALS = listOf(
    "breakfast" to R.string.meal_breakfast,
    "second_breakfast" to R.string.meal_second_breakfast,
    "lunch" to R.string.meal_lunch,
    "snack" to R.string.meal_snack,
    "dinner" to R.string.meal_dinner,
)

@RunWith(AndroidJUnit4::class)
class RecipesTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    private fun type(label: String, value: String) = screen.onNodeWithText(label).performScrollTo().performTextInput(value)

    private fun press(label: String) {
        screen.putKeyboardAway()
        screen.onNodeWithText(label).performScrollTo().performClick()
    }

    /**
     * Finds [name] in the catalogue and puts it on a line of its own, [amount] of it. The whole name
     * is typed, so that it is among the few found that are offered; the field typed into, which
     * holds it too, is not what is picked.
     */
    private fun addIngredient(name: String, amount: String) {
        type(text(R.string.own_recipe_add_ingredient), name)
        screen.putKeyboardAway()
        val found = hasText(shown(name)) and hasClickAction() and !hasSetTextAction()
        screen.waitUntil(30_000) { screen.onAllNodes(found).fetchSemanticsNodes().isNotEmpty() }
        screen.onAllNodes(found)[0].performScrollTo().performClick()
        screen.onNodeWithContentDescription(text(R.string.own_recipe_amount_of, name)).performScrollTo().performTextInput(amount)
        screen.putKeyboardAway()
    }

    @Test
    fun aRecipeIsFoundBySearchAndOpenedWithItsIngredients() {
        val account = Instance.newAccount()
        val (title, ingredient) = Instance.aRecipe(account, text(R.string.api_language))
        screen.signIn(account)

        screen.openTab(text(R.string.nav_recipes))
        screen.onNodeWithText(text(R.string.recipes_search_placeholder)).performTextInput(title)

        // The recipe's card, not the search field that holds its title too. The cards are below the
        // tabs, the search and the filters: with the keyboard up they may begin below its edge.
        val card = hasText(shown(title)) and hasClickAction() and !hasSetTextAction()
        val list = screen.onNode(hasScrollToNodeAction())
        screen.waitUntil(30_000) { runCatching { list.performScrollToNode(card) }.isSuccess }
        screen.keepScreenshot("recipes-found-by-search")
        screen.putKeyboardAway()
        // Its card says the meals it is for, the first of the day at the head of them.
        val meals = Instance.recipeMeals(account, Instance.recipes(account, 1, text(R.string.api_language)).single().first)
        screen.onAllNodes(card)[0].assertTextContains(text(MEALS.first { (slot) -> slot in meals }.second), substring = true)
        screen.clickFirst(card)

        screen.waitForText(text(R.string.recipes_ingredients))
        screen.onNode(hasScrollToNodeAction()).performScrollToNode(hasShownText(ingredient))
        screen.waitForText(ingredient)
        screen.keepScreenshot("recipes-a-recipe")

        // The recipe's bar goes as the recipe is read on, a long name with it, and comes back as soon as the recipe is
        // scrolled back, the way back with it. Only a finger moves it: a list taken straight to a line, as the steps
        // above take it, leaves the bar where it is.
        val back = hasContentDescription(text(R.string.common_back))
        val page = screen.onNode(hasScrollToNodeAction())
        page.performTouchInput { swipeUp() }
        screen.waitUntil(5_000) { !screen.onNode(back).isDisplayed() }
        page.performTouchInput { swipeDown(startY = centerY, endY = centerY + height / 4f) }
        screen.waitUntil(5_000) { screen.onNode(back).isDisplayed() }
    }

    @Test
    fun aRecipeIsMarkedForAProfileFromItsViewAndSoAreTheIngredientsOfItsLines() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val (recipeId, title) = Instance.recipes(account, 1, text(R.string.api_language)).single()
        screen.signIn(account)

        screen.openTab(text(R.string.nav_recipes))
        screen.onNodeWithText(text(R.string.recipes_search_placeholder)).performTextInput(title)
        val card = hasText(shown(title)) and hasClickAction() and !hasSetTextAction()
        val list = screen.onNode(hasScrollToNodeAction())
        screen.waitUntil(30_000) { runCatching { list.performScrollToNode(card) }.isSuccess }
        screen.putKeyboardAway()
        screen.clickFirst(card)

        // The profile's chip marks the recipe as a favourite, and takes the mark off again.
        screen.waitForText(text(R.string.recipe_save_to_favorites))
        val chip = hasText("Ala") and hasClickAction()
        screen.onNode(chip).performScrollTo().performClick()
        screen.waitForTheApi(30_000) { Instance.marks(account, profileId)[recipeId]?.first == "favorite" }
        screen.keepScreenshot("recipes-marked-for-a-profile")
        screen.waitForEnabled("Ala")
        screen.onNode(chip).performScrollTo().performClick()
        screen.waitForTheApi(30_000) { recipeId !in Instance.marks(account, profileId) }

        // The first line's ingredient marked as a favourite of the profile, then as one it avoids.
        val ingredient = Instance.recipeIngredients(account, recipeId).first()
        // Each toggle says which ingredient it is of.
        val favourite = hasContentDescription(text(R.string.plans_action_for, text(R.string.recipe_mark_favorite), ""), substring = true)
        val avoid = hasContentDescription(text(R.string.plans_action_for, text(R.string.recipe_mark_avoid), ""), substring = true)
        screen.onAllNodes(favourite)[0].performScrollTo().performClick()
        screen.waitForTheApi(30_000) { ingredient in Instance.preferredIngredients(account, profileId, "favoriteIngredientIds") }
        screen.waitUntil(30_000) { screen.onAllNodes(avoid and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        screen.onAllNodes(avoid)[0].performScrollTo().performClick()
        screen.waitForTheApi(30_000) {
            ingredient in Instance.preferredIngredients(account, profileId, "excludedIngredientIds") &&
                ingredient !in Instance.preferredIngredients(account, profileId, "favoriteIngredientIds")
        }
        screen.keepScreenshot("recipes-an-ingredient-avoided")
    }

    @Test
    fun theLibraryIsNarrowedInItsWindowOfFiltersAndOnesOwnRecipesHaveATabOfTheirOwn() {
        val account = Instance.newAccount()
        Instance.newProfile(account)
        screen.signIn(account)
        screen.openTab(text(R.string.nav_recipes))

        // A recipe drafted by a model waits for a model on the account: without one the button is
        // off and says why; with one it opens the window of choices.
        val draft = hasText(text(R.string.recipes_ai_draft)) and hasClickAction()
        screen.waitUntil(30_000) { screen.onAllNodes(draft).fetchSemanticsNodes().isNotEmpty() }
        if (Instance.aiMode(account) == "none") {
            screen.waitForText(text(R.string.ai_off_note, text(R.string.ai_off_turn_on)))
            screen.onNode(draft).assertIsNotEnabled()
        } else {
            screen.waitUntil(30_000) { screen.onAllNodes(draft and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            screen.onNode(draft).performScrollTo().performClick()
            screen.waitForText(text(R.string.draft_title))
            screen.onNodeWithText(text(R.string.common_close)).performClick()
        }

        // The filters open in a window of their own and say, once applied, how many are at work.
        screen.onNodeWithText(text(R.string.recipes_filters)).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.difficulty_easy)).performScrollTo().performClick()
        screen.keepScreenshot("recipes-the-filters")
        screen.onNodeWithText(text(R.string.recipes_filters_apply)).performScrollTo().performClick()
        screen.waitForText(plural(R.plurals.recipes_filters_on, 1, 1))
        screen.onNodeWithText(text(R.string.recipes_clear_filters)).performScrollTo().performClick()
        screen.waitForText(text(R.string.recipes_filters))

        // A new account has no recipes of its own.
        screen.onNodeWithText(text(R.string.recipes_tab_mine)).performScrollTo().performClick()
        screen.waitForText(text(R.string.recipes_mine_empty_title))
    }

    @Test
    fun aLineInPiecesSaysWhatItsPiecesWeighAsTheyAreTyped() {
        val account = Instance.newAccount()
        val egg = Instance.ingredient(account, "Large egg", text(R.string.api_language)).second
        screen.signIn(account)
        screen.openTab(text(R.string.nav_recipes))
        screen.onNode(hasText(text(R.string.recipes_write)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForScreen(text(R.string.own_recipe_new_title))

        // Two of an egg in its first unit, grams: nothing more is said.
        addIngredient(egg, "2")
        val weighs = hasText(heldTogether(text(R.string.amount_g, "110")), substring = true)
        screen.onAllNodes(weighs).assertCountEquals(0)
        // In pieces, the line says what they weigh: two eggs of 55 g.
        screen.onNodeWithContentDescription(text(R.string.own_recipe_unit_of, egg)).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.unit_name_piece)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(weighs).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(weighs).performScrollTo()
        screen.keepScreenshot("recipes-a-line-in-pieces-weighs")
    }

    @Test
    fun aRecipeIsWrittenByHandWithWhatAServingHoldsAndANewVersionOfItIsSavedFromItsView() {
        val account = Instance.newAccount()
        val language = text(R.string.api_language)
        val oats = Instance.ingredient(account, "Rolled oats", language).second
        val milk = Instance.ingredient(account, "Whole milk", language).second
        screen.signIn(account)
        screen.openTab(text(R.string.nav_recipes))

        screen.onNode(hasText(text(R.string.recipes_write)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForScreen(text(R.string.own_recipe_new_title))
        // Servings and the two times stand side by side, or one under another at a size of text they do not fit
        // beside. How hard it is and its cuisine need more than a phone's form gives, whole, and stand one under the other here.
        screen.assertLaidOutAs(
            SERVINGS_AND_TIMES,
            *listOf(R.string.own_recipe_field_servings, R.string.own_recipe_field_prep, R.string.own_recipe_field_cook)
                .map { hasText(text(it)) and hasSetTextAction() }.toTypedArray(),
        )
        type(text(R.string.own_recipe_field_description), "Oats cooked in milk.")
        press(text(R.string.meal_breakfast))
        // Before any ingredient, what the dish is waits for them.
        screen.onNodeWithText(text(R.string.own_recipe_field_starch_base)).performScrollTo()
        assertEquals(3, screen.onAllNodesWithText(text(R.string.own_recipe_trait_waiting)).fetchSemanticsNodes().size)
        screen.keepScreenshot("recipes-written-traits-waiting")
        addIngredient(oats, "60")
        addIngredient(milk, "250")
        // An ingredient's note stands behind a button beside its name until it is asked for.
        val oatsNote = hasContentDescription(text(R.string.own_recipe_note_of, oats))
        screen.onAllNodes(oatsNote and hasSetTextAction()).assertCountEquals(0)
        screen.onNode(oatsNote and hasClickAction()).performScrollTo().performClick()
        screen.onNode(oatsNote and hasSetTextAction()).performTextInput("fine")
        screen.putKeyboardAway()
        type(text(R.string.own_recipe_step_number, 1), "Cook the oats in the milk for five minutes.")

        // What a serving holds is worked out as the recipe is written, and its allergens with it.
        val allergens = text(R.string.recipe_allergens)
        screen.waitForText(allergens, substring = true)
        screen.putKeyboardAway()
        // The form from its top, its first field: the bar names the window.
        screen.onNodeWithText(text(R.string.own_recipe_field_title)).performScrollTo()
        screen.keepScreenshot("recipes-written-by-hand")
        screen.onNodeWithText(allergens, substring = true).performScrollTo()
        screen.keepScreenshot("recipes-written-serving")

        // What the dish is, proposed from the ingredients: built on oats, groats.
        screen.waitForText(text(R.string.starch_base_groats))
        screen.onNodeWithText(text(R.string.own_recipe_traits_legend)).performScrollTo()
        screen.keepScreenshot("recipes-written-traits")

        // A recipe without a name is refused, and the field says why.
        press(text(R.string.own_recipe_save))
        screen.waitForText(text(R.string.refusal_empty))
        screen.waitForText("${text(R.string.own_recipe_failed)} ${text(R.string.own_recipe_fix_fields)}")
        screen.onNodeWithText(text(R.string.own_recipe_field_title)).performScrollTo()
        screen.keepScreenshot("recipes-written-without-a-name")
        type(text(R.string.own_recipe_field_title), "Oat porridge")
        // The title names a porridge: the proposal follows it.
        screen.waitForText(text(R.string.recipe_form_porridge_dessert))
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.own_recipe_field_starch_base)).performScrollTo()
        screen.keepScreenshot("recipes-written-traits-from-the-title")
        press(text(R.string.own_recipe_save))

        // Saved, it opens as one of the account's own: its view, not the form, has the way to edit it.
        screen.waitForTheApi { Instance.ownRecipes(account).size == 1 }
        val written = Instance.ownRecipes(account).single().first
        // It keeps what the form showed of the dish: oats in milk, nothing sweet in it, a porridge on groats.
        assertEquals(Triple("savoury", "porridge_dessert", "groats"), Instance.recipeTraits(account, written))
        val edit = hasContentDescription(text(R.string.own_recipe_edit_title))
        screen.waitUntil(30_000) { screen.onAllNodes(edit).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForText("Oat porridge")

        // Edited from its view, it is saved as a new version in its place.
        screen.onNode(edit).performClick()
        screen.waitForScreen(text(R.string.own_recipe_edit_title))
        // The form shows once the recipe is read: the note written stands open, the button stands where none was.
        screen.waitForText(text(R.string.own_recipe_field_servings))
        screen.onNode(oatsNote and hasSetTextAction()).assertTextContains("fine")
        screen.onNode(hasContentDescription(text(R.string.own_recipe_note_of, milk)) and hasClickAction() and !hasSetTextAction()).assertExists()
        screen.onNodeWithText(text(R.string.own_recipe_field_servings)).performScrollTo().performTextReplacement("2")
        press(text(R.string.own_recipe_save))
        screen.waitForTheApi { Instance.ownRecipes(account).singleOrNull()?.let { (id, servings) -> id != written && servings == 2 } == true }
        screen.waitUntil(30_000) { screen.onAllNodes(edit).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("recipes-written-and-edited")

        // Deleted from its view: the question says what becomes of its plans and of a suggestion of it,
        // and the screen goes back with the recipe gone from the account's own.
        screen.onNode(hasContentDescription(text(R.string.recipe_delete_title))).performClick()
        screen.waitForText(text(R.string.recipes_delete_confirm))
        screen.keepScreenshot("recipes-deleting-ones-own")
        screen.onNode(hasText(text(R.string.common_delete)) and hasClickAction()).performClick()
        screen.waitForTheApi { Instance.ownRecipes(account).isEmpty() }
        screen.waitUntil(30_000) { screen.onAllNodes(edit).fetchSemanticsNodes().isEmpty() }
    }
}
