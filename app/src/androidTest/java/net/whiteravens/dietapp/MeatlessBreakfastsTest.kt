// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MealLine
import net.whiteravens.dietapp.domain.MeatlessOffer
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.testing.EachLanguage
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.ui.components.MeatlessBreakfasts
import net.whiteravens.dietapp.ui.screens.plans.MealCard
import net.whiteravens.dietapp.ui.screens.plans.MealDialog
import net.whiteravens.dietapp.ui.screens.plans.MealToCook
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/**
 * The box of breakfasts without meat or fish, as a profile's preferences and a plan's form show it: off and on on a diet
 * with meat, ticked and fixed on the vegetarian diet, off and fixed with the reason on a diet with too few such
 * breakfasts; in Polish and in English, in the light and in the dark. And a breakfast with meat chosen by hand in such a
 * plan, on its card and in its window: said quietly, where what the profile has ruled out is said as a warning. And a
 * reason this version of the app does not know, which a newer server can give: something to check, as a warning.
 */
@RunWith(AndroidJUnit4::class)
class MeatlessBreakfastsTest {
    @get:Rule
    val compose = createComposeRule()

    private val eye = EachLanguage(compose)

    /** The colours of the theme the content is drawn in. */
    private lateinit var scheme: ColorScheme

    private val offer = MeatlessOffer(least = 6, byDiet = mapOf("balanced" to 63, "vegetarian" to 63, "keto" to 4))

    private val today = LocalDate.now().toString()
    private val tomorrow = LocalDate.now().plusDays(1).toString()

    /** Tomorrow's breakfast of a plan, in [language], with what stands against it. */
    private fun breakfast(language: String, dish: String, conflicts: List<String>): Meal {
        val english = language == "en"
        val (name, lines) =
            when (dish) {
                "ham" ->
                    (if (english) "Scrambled eggs with ham" else "Jajecznica z szynką") to
                        listOf(
                            MealLine("egg", if (english) "Eggs" else "Jajka", 3.0, "piece", grams = 150.0),
                            MealLine("ham", if (english) "Ham" else "Szynka", 40.0, "g"),
                        )
                else ->
                    (if (english) "Porridge with peanut butter" else "Owsianka z masłem orzechowym") to
                        listOf(
                            MealLine("oats", if (english) "Oats" else "Płatki owsiane", 60.0, "g"),
                            MealLine("peanut-butter", if (english) "Peanut butter" else "Masło orzechowe", 20.0, "g"),
                        )
            }
        return Meal(
            id = dish,
            slot = "breakfast",
            name = name,
            recipeId = "recipe-$dish",
            servings = 1.0,
            eaten = false,
            offDiet = false,
            nutrition = Nutrition(430.0, 28.0, 30.0, 12.0),
            lines = lines,
            allergens = if (dish == "ham") listOf("eggs") else listOf("peanuts"),
            conflicts = conflicts,
            disliked = emptyList(),
            custom = false,
            quantityScale = 1.0,
            cookAhead = null,
            byModel = null,
            outsideLimits = emptyList(),
            onlyRecipe = false,
        )
    }

    @Composable
    private fun Card(meal: Meal) = MealCard(
        meal = meal,
        date = tomorrow,
        today = today,
        changeable = true,
        parted = null,
        swapping = false,
        waiting = false,
        added = false,
        readOnly = false,
        busy = false,
        aiOn = false,
        onEaten = {},
        onChange = {},
        onPickFavorite = {},
        onSubstitute = {},
        onRemove = {},
        onOpen = {},
    )

    /** A text that says [words], a no-break space read as a space. */
    private fun says(words: String) = SemanticsMatcher("says \"$words\"") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.replace('\u00A0', ' ') == words }
    }

    /** How many points of the text [what] matches are drawn in [colour]: of its letters and of what is behind them. */
    private fun pointsIn(what: SemanticsMatcher, colour: Color): Int {
        val text = compose.onNode(what, useUnmergedTree = true)
        text.performScrollTo()
        val picture = text.captureToImage().toPixelMap()
        var points = 0
        for (x in 0 until picture.width) {
            for (y in 0 until picture.height) {
                val point = picture[x, y]
                if (abs(point.red - colour.red) < 0.02f && abs(point.green - colour.green) < 0.02f && abs(point.blue - colour.blue) < 0.02f) points++
            }
        }
        return points
    }

    /**
     * The box in its four states, in the language it is shown in: off and on on the balanced diet, ticked and fixed on
     * the vegetarian one, off and fixed on keto, which has too few such breakfasts. A fifth, on an instance from before
     * the preference, which offers none, is not shown.
     */
    @Composable
    private fun Boxes() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("balanced" to false, "balanced" to true, "vegetarian" to false, "keto" to true).forEach { (diet, checked) ->
                MeatlessBreakfasts(diet = diet, checked = checked, hint = stringResource(R.string.meatless_profile_hint), offer = offer, onChange = {})
            }
            MeatlessBreakfasts(diet = "balanced", checked = true, hint = stringResource(R.string.meatless_profile_hint), offer = null, onChange = {})
        }
    }

    @Test
    fun theBoxIsOffOrOnOnADietWithMeatTickedAndFixedOnAVegetarianOneAndOffWithTheReasonWhereTooFew() {
        eye.show { _ -> Boxes() }

        eye.check("meatless-breakfasts") { language, _ ->
            val (label, already, tooFew) =
                if (language == "en") {
                    Triple(
                        "Breakfasts without meat or fish",
                        "This diet has no meat or fish anyway.",
                        "This diet has too few breakfasts without meat or fish: 4, and it needs at least 6.",
                    )
                } else {
                    Triple(
                        "Śniadania bez mięsa i ryb",
                        "Ta dieta i tak nie ma mięsa ani ryb.",
                        "Dla tej diety jest za mało śniadań bez mięsa i ryb: 4, a potrzeba co najmniej 6.",
                    )
                }
            // Four: the instance from before the preference shows none.
            val boxes = compose.onAllNodes(says(label))
            boxes.assertCountEquals(4)
            boxes[0].assertIsOff().assertIsEnabled()
            boxes[1].assertIsOn().assertIsEnabled()
            // The vegetarian diet has neither at any meal: ticked, and no choice to make.
            boxes[2].assertIsOn().assertIsNotEnabled().assert(says(already))
            // Keto with four such breakfasts of six a week needs: off, fixed, and why.
            boxes[3].assertIsOff().assertIsNotEnabled().assert(says(tooFew))
        }
    }

    @Test
    fun theBoxReadsInTheDarkToo() {
        // In Polish, whose words of one letter a phone in Polish checks are held to the next.
        compose.setContent {
            DietAppTheme(darkTheme = true) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) {
                        val configuration = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag("pl")) }
                        val context = LocalContext.current.createConfigurationContext(configuration)
                        CompositionLocalProvider(
                            LocalContext provides context,
                            LocalConfiguration provides configuration,
                            LocalResources provides context.resources,
                        ) {
                            Boxes()
                        }
                    }
                }
            }
        }
        compose.onAllNodes(says("Śniadania bez mięsa i ryb"))[1].assertIsOn()
        compose.keepScreenshot("meatless-breakfasts-dark")
    }

    @Test
    fun aBreakfastWithMeatChosenByHandIsMarkedQuietlyOnItsCardWhereAnAllergenIsMarkedAsAWarning() {
        eye.show { language ->
            scheme = MaterialTheme.colorScheme
            Card(breakfast(language, "ham", listOf("meat_at_breakfast")))
            Card(breakfast(language, "peanuts", listOf("allergen")))
        }

        eye.check("plans-meat-at-breakfast") { language, lines ->
            val (meat, allergen) = if (language == "en") "Breakfast with meat" to "Allergen" else "Śniadanie z mięsem" to "Alergen"
            assertTrue(lines.toString(), meat in lines)
            assertTrue(lines.toString(), allergen in lines)
            // Not in the fill of a warning; the allergen's chip is, which shows the fill is found where it is drawn.
            assertEquals(0, pointsIn(says(meat), scheme.errorContainer))
            assertTrue(pointsIn(says(allergen), scheme.errorContainer) > 50)
        }
    }

    @Test
    fun aReasonTheAppDoesNotKnowIsMarkedOnItsCardAsSomethingToCheckAsAWarning() {
        eye.show { language ->
            scheme = MaterialTheme.colorScheme
            // A reason a newer server gives, which this version of the app does not know.
            Card(breakfast(language, "peanuts", listOf("a_reason_of_a_newer_server")))
        }

        eye.check("plans-unknown-conflict") { language, lines ->
            val (check, allergen) = if (language == "en") "To check" to "Allergen" else "Do sprawdzenia" to "Alergen"
            assertTrue(lines.toString(), check in lines)
            assertFalse(lines.toString(), allergen in lines)
            assertTrue(pointsIn(says(check), scheme.errorContainer) > 50)
        }
    }

    @Test
    fun aBreakfastWithMeatChosenByHandSaysWhyItStaysInItsWindowQuietlyBesideAnAllergenSaidAsAWarning() {
        eye.show { language ->
            scheme = MaterialTheme.colorScheme
            // Chosen by hand, and holding eggs, which the profile has come to avoid since.
            val meal = breakfast(language, "ham", listOf("meat_at_breakfast", "allergen"))
            MealDialog(
                meal = meal,
                date = tomorrow,
                toCook = MealToCook(meal.lines, meal.servings, whole = false),
                cooking = emptyList(),
                dietType = "balanced",
                onOpenRecipe = null,
                onDismiss = {},
            )
        }

        eye.check("plans-meat-at-breakfast-window") { language, lines ->
            val (meat, allergen) =
                if (language == "en") {
                    "This breakfast has meat or fish: it stays because it was chosen by hand. The plan's other breakfasts are without meat or fish." to
                        "This recipe holds an allergen the profile now avoids. Swap the meal."
                } else {
                    "To śniadanie ma mięso albo rybę: zostaje, bo wybrano je ręcznie. Pozostałe śniadania planu są bez mięsa i ryb." to
                        "Ten przepis zawiera alergen, którego profil teraz unika. Zamień posiłek."
                }
            assertTrue(lines.toString(), meat in lines)
            assertTrue(lines.toString(), allergen in lines)
            // Not in the colour of an error; the allergen's words are, which shows the colour is found where it is drawn.
            assertEquals(0, pointsIn(says(meat) and hasAnyAncestor(isDialog()), scheme.error))
            assertTrue(pointsIn(says(allergen) and hasAnyAncestor(isDialog()), scheme.error) > 20)
        }
    }
}
