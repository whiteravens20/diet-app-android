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
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.BreakfastsOffer
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MealLine
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.testing.EachLanguage
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.ui.components.BreakfastChoices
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
 * The boxes of what breakfasts are held to, as a profile's preferences and a plan's form show them: without meat or
 * fish, and sweet. Off and on on a diet with meat; the first ticked and fixed on the vegetarian diet and while
 * breakfasts are sweet, and free again beside another plan whose breakfasts are not; each off and fixed with the reason
 * on a diet with too few of its breakfasts; in Polish and in English, in the light and in the dark. And a breakfast
 * chosen by hand that is not what its plan holds them to, on its card and in its window: said quietly, where what the
 * profile has ruled out is said as a warning. And a reason this version of the app does not know, which a newer server
 * can give: something to check, as a warning.
 */
@RunWith(AndroidJUnit4::class)
class BreakfastChoicesTest {
    @get:Rule
    val compose = createComposeRule()

    private val eye = EachLanguage(compose)

    /** The colours of the theme the content is drawn in. */
    private lateinit var scheme: ColorScheme

    /** An instance whose catalogue has too few breakfasts of either kind for keto. */
    private val rules = instance(
        meatless = BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 63, "vegetarian" to 63, "keto" to 4)),
        sweet = BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 44, "vegetarian" to 44, "keto" to 1)),
    )

    private fun instance(meatless: BreakfastsOffer?, sweet: BreakfastsOffer?) =
        InstanceRules(maxProfiles = 2, catalogueSupply = emptyMap(), meatlessBreakfasts = meatless, sweetBreakfasts = sweet)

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
                "eggs" ->
                    (if (english) "Scrambled eggs" else "Jajecznica") to
                        listOf(
                            MealLine("egg", if (english) "Eggs" else "Jajka", 3.0, "piece", grams = 150.0),
                            MealLine("butter", if (english) "Butter" else "Masło", 5.0, "g"),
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
            allergens = if (dish == "peanuts") listOf("peanuts") else listOf("eggs"),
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

    @Composable
    private fun Boxes(diet: String, held: BreakfastChoice, rules: InstanceRules = this.rules, sweetForAll: Boolean = true) = BreakfastChoices(
        diet = diet,
        held = held,
        meatlessHint = stringResource(R.string.meatless_profile_hint),
        sweetHint = stringResource(R.string.sweet_profile_hint),
        rules = rules,
        sweetForAll = sweetForAll,
        onMeatless = {},
        onSweet = {},
    )

    /**
     * The two boxes in each state, in the language they are shown in: both off and the first on on the balanced diet;
     * sweet breakfasts, which hold the first ticked and fixed; the vegetarian diet, which does as well; keto, which has
     * too few of either; and an instance from before each preference, which offers none and shows none.
     */
    @Composable
    private fun States() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Boxes("balanced", BreakfastChoice())
            Boxes("balanced", BreakfastChoice(meatless = true))
            Boxes("balanced", BreakfastChoice(sweet = true))
            Boxes("vegetarian", BreakfastChoice())
            Boxes("keto", BreakfastChoice(meatless = true, sweet = true))
            Boxes("balanced", BreakfastChoice(meatless = true, sweet = true), instance(meatless = null, sweet = null))
        }
    }

    @Test
    fun theBoxesAreFreeOnADietWithMeatTheFirstFixedWhereItSaysNothingAndEachOffWithTheReasonWhereTooFew() {
        eye.show { _ -> States() }

        eye.check("breakfast-choices") { language, _ ->
            val english = language == "en"
            // Five of each: the instance from before the preferences shows none.
            val meatless = compose.onAllNodes(says(if (english) "Breakfasts without meat or fish" else "Śniadania bez mięsa i ryb"))
            val sweet = compose.onAllNodes(says(if (english) "Sweet breakfasts" else "Śniadania na słodko"))
            meatless.assertCountEquals(5)
            sweet.assertCountEquals(5)
            meatless[0].assertIsOff().assertIsEnabled()
            sweet[0].assertIsOff().assertIsEnabled()
            meatless[1].assertIsOn().assertIsEnabled()
            sweet[1].assertIsOff().assertIsEnabled()
            // A sweet breakfast has neither: the first is ticked, and no choice to make, though it is kept off.
            sweet[2].assertIsOn().assertIsEnabled()
            meatless[2].assertIsOn().assertIsNotEnabled()
                .assert(says(if (english) "Sweet breakfasts have no meat or fish anyway." else "Słodkie śniadania i tak nie mają mięsa ani ryb."))
            // Nor has the vegetarian diet, at any meal; its breakfasts may still be sweet or not.
            meatless[3].assertIsOn().assertIsNotEnabled()
                .assert(says(if (english) "This diet has no meat or fish anyway." else "Ta dieta i tak nie ma mięsa ani ryb."))
            sweet[3].assertIsOff().assertIsEnabled()
            // Keto with four and one of the six a week needs: off, fixed, and why.
            meatless[4].assertIsOff().assertIsNotEnabled().assert(
                says(
                    if (english) {
                        "This diet has too few breakfasts without meat or fish: 4, and it needs at least 6."
                    } else {
                        "Dla tej diety jest za mało śniadań bez mięsa i ryb: 4, a potrzeba co najmniej 6."
                    },
                ),
            )
            sweet[4].assertIsOff().assertIsNotEnabled().assert(
                says(
                    if (english) {
                        "This diet has too few sweet breakfasts: 1, and it needs at least 6."
                    } else {
                        "Dla tej diety jest za mało słodkich śniadań: 1, a potrzeba co najmniej 6."
                    },
                ),
            )
        }
    }

    @Test
    fun theFirstBoxStaysFreeBesideAnotherPlanWhoseBreakfastsAreNotSweet() {
        eye.show { _ -> Boxes("balanced", BreakfastChoice(sweet = true), sweetForAll = false) }

        eye.check("breakfast-choices-of-two") { language, _ ->
            compose.onNode(says(if (language == "en") "Breakfasts without meat or fish" else "Śniadania bez mięsa i ryb")).assertIsOff().assertIsEnabled()
            compose.onNode(says(if (language == "en") "Sweet breakfasts" else "Śniadania na słodko")).assertIsOn().assertIsEnabled()
        }
    }

    @Test
    fun theBoxesReadInTheDarkToo() {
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
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Boxes("balanced", BreakfastChoice())
                                Boxes("balanced", BreakfastChoice(sweet = true))
                                Boxes("keto", BreakfastChoice(meatless = true, sweet = true))
                            }
                        }
                    }
                }
            }
        }
        compose.onAllNodes(says("Śniadania na słodko"))[1].assertIsOn()
        compose.keepScreenshot("breakfast-choices-dark")
    }

    @Test
    fun aBreakfastChosenByHandThatIsNotWhatThePlanHoldsThemToIsMarkedQuietlyOnItsCardWhereAnAllergenIsMarkedAsAWarning() {
        eye.show { language ->
            scheme = MaterialTheme.colorScheme
            Card(breakfast(language, "ham", listOf("meat_at_breakfast")))
            Card(breakfast(language, "eggs", listOf("savoury_breakfast")))
            Card(breakfast(language, "peanuts", listOf("allergen")))
        }

        eye.check("plans-breakfasts-by-hand") { language, lines ->
            val (meat, savoury, allergen) =
                if (language == "en") {
                    Triple("Breakfast with meat", "Savoury breakfast", "Allergen")
                } else {
                    Triple("Śniadanie z mięsem", "Wytrawne śniadanie", "Alergen")
                }
            assertTrue(lines.toString(), meat in lines)
            assertTrue(lines.toString(), savoury in lines)
            assertTrue(lines.toString(), allergen in lines)
            // Not in the fill of a warning; the allergen's chip is, which shows the fill is found where it is drawn.
            assertEquals(0, pointsIn(says(meat), scheme.errorContainer))
            assertEquals(0, pointsIn(says(savoury), scheme.errorContainer))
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
