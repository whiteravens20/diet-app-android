// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.ui.screens.favorites.MarkRow
import net.whiteravens.dietapp.ui.screens.recipes.RecipeCard
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The cards of the recipes' list and the rows of the favourites, as wide as on most phones of Samsung's: one as high as
 * another, whether its name takes one line or three, with every name whole.
 */
@RunWith(AndroidJUnit4::class)
class RecipeCardsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun recipe(title: String) = Recipe(
        id = title,
        title = title,
        description = "",
        servings = 1,
        mealTypes = listOf("lunch", "dinner"),
        dietTags = emptyList(),
        ingredients = emptyList(),
        steps = emptyList(),
        prepMinutes = 15,
        cookMinutes = 40,
        difficulty = "medium",
        nutritionPerServing = Nutrition(calories = 683.0, protein = 24.0, fat = 21.0, carbs = 92.0),
        byModel = null,
        cuisine = null,
        allergens = emptyList(),
        source = null,
        own = false,
        fromSwap = false,
        submitted = false,
        dish = "grains",
    )

    /** How many lines the [name] is laid out in, and whether some of it is left out of them. */
    private fun lines(name: String): Pair<Int, Boolean> {
        val found = mutableListOf<TextLayoutResult>()
        compose.onNode(hasShownText(name), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(found)
        return found.single().let { it.lineCount to (it.multiParagraph.didExceedMaxLines || it.isLineEllipsized(it.lineCount - 1)) }
    }

    /** That each of the [names] is in a card as high as the others', with the text of the phone [fontScale] times as large. */
    private fun assertEven(fontScale: Float, picture: String, names: List<String> = NAMES, each: @Composable (String) -> Unit) {
        // As the phone makes a text larger, which a large one grows less by than a small one; and in Polish, as the names are.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = Configuration(context.resources.configuration).apply {
            this.fontScale = fontScale
            setLocale(Locale.forLanguageTag("pl"))
        }
        compose.setContent {
            CompositionLocalProvider(LocalConfiguration provides settings, LocalDensity provides Density(context.createConfigurationContext(settings))) {
                DietAppTheme {
                    Column(Modifier.requiredWidth(328.dp).verticalScroll(rememberScrollState())) {
                        names.forEach { name -> Box(Modifier.testTag(name)) { each(name) } }
                    }
                }
            }
        }
        compose.keepScreenshot(picture)

        val laidOut = names.map(::lines)
        assertEquals("The names take one line, two and three: $laidOut", listOf(1, 2, 3), laidOut.map { it.first })
        assertTrue("Every name is whole: $laidOut", laidOut.none { it.second })
        val heights = names.map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot().height.value }
        val pixel = 1f / compose.density.density
        assertTrue("One is as high as another, to a pixel: $heights", heights.max() - heights.min() <= pixel * 1.01f)
    }

    @Test
    fun aRecipesCardIsAsHighAsAnotherWhateverItsNameTakes() =
        assertEven(1f, "recipe-cards") { RecipeCard(recipe(it), onOpen = {}, mine = false, busy = false, onSubmit = {}, onDelete = {}) }

    @Test
    fun soItIsWithTheLargerTextOfThePhonesSettings() =
        assertEven(1.15f, "recipe-cards-larger-text") { RecipeCard(recipe(it), onOpen = {}, mine = false, busy = false, onSubmit = {}, onDelete = {}) }

    @Test
    fun aFavouritesRowIsAsHighAsAnotherWhateverItsNameTakes() = assertEven(1f, "favourite-rows", NAMES.dropLast(1) + LONGEST) {
        MarkRow(MarkedRecipe(it, it, mealTypes = listOf("dinner"), sentiment = "favorite", dietTags = emptyList(), calories = 683.0), waiting = false, onOpen = {}, onChange = {})
    }

    private companion object {
        val NAMES = listOf("Hummus", "Cukinie faszerowane kuskusem i edamame", "Cukinie faszerowane kuskusem, czarną fasolą i orzechami włoskimi")

        /** Three lines of a favourite's row, which leaves its name more room, and more in Polish than in English: "Zmień" is shorter than "Change". */
        const val LONGEST = "Cukinie faszerowane kuskusem, czarną fasolą i orzechami włoskimi z sosem jogurtowym"
    }
}
