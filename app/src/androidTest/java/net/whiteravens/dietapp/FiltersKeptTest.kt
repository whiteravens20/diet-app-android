// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.RecipeFilter
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.screens.recipes.RecipeFiltersDialog
import net.whiteravens.dietapp.ui.screens.recipes.RecipesViewModel
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The window of the recipes' filters over a turn of the phone. */
@RunWith(AndroidJUnit4::class)
class FiltersKeptTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun whatIsChosenAndTypedBeforeATurnOfThePhoneIsWhatIsAppliedAfterIt() {
        var applied: RecipeFilter? = null
        val tofu = IngredientChoice("tofu", "Tofu", "legumes")
        val turned = StateRestorationTester(compose)
        turned.setContent {
            DietAppTheme {
                RecipeFiltersDialog(
                    filter = RecipeFilter(search = "bowl", ingredients = listOf(tofu), withoutAllergens = listOf("nuts")),
                    refused = emptyMap(),
                    profiles = emptyList(),
                    cuisines = emptyList(),
                    allergens = listOf("gluten", "nuts"),
                    ingredientSearch = RecipesViewModel.IngredientSearch(),
                    onSearchIngredients = {},
                    onApply = { applied = it },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText(text(R.string.diet_vegan)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.difficulty_easy)).performScrollTo().performClick()
        compose.onNode(hasText(text(R.string.recipes_max_calories)) and hasSetTextAction()).performScrollTo().performTextReplacement("500")

        turned.emulateSavedInstanceStateRestore()
        compose.putKeyboardAway()
        compose.onNodeWithText(text(R.string.recipes_filters_apply)).performScrollTo().performClick()

        assertEquals(
            RecipeFilter(
                search = "bowl",
                dietType = "vegan",
                difficulty = "easy",
                maxCalories = 500,
                ingredients = listOf(tofu),
                withoutAllergens = listOf("nuts"),
            ),
            applied,
        )
    }
}
