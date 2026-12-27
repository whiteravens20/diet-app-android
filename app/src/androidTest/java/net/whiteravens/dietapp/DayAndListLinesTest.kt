// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.BuyLater
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.EatenElsewhere
import net.whiteravens.dietapp.domain.FrozenKept
import net.whiteravens.dietapp.domain.ItemShare
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.MacrosOffCause
import net.whiteravens.dietapp.domain.MacrosOffWhy
import net.whiteravens.dietapp.domain.RowPacks
import net.whiteravens.dietapp.domain.RowPantry
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.testing.EachLanguage
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.ui.common.carbsAgainst
import net.whiteravens.dietapp.ui.common.carbsAim
import net.whiteravens.dietapp.ui.common.carbsTarget
import net.whiteravens.dietapp.ui.screens.diary.OtherPlanMealRow
import net.whiteravens.dietapp.ui.screens.plans.DayChangeHelpDialog
import net.whiteravens.dietapp.ui.screens.plans.MacrosOffWhyLines
import net.whiteravens.dietapp.ui.screens.plans.OtherPlanMealCard
import net.whiteravens.dietapp.ui.screens.plans.ProteinShortLine
import net.whiteravens.dietapp.ui.screens.plans.StaysFrozenLines
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemRow
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a plan's day says of a day off its macros, what its packs say stays in the freezer, what a list's row says of
 * whose pantry holds what is at home and of what the freezer keeps, and a meal eaten from another plan in the diary
 * and in a plan's day, and the window on how a day is changed: in English, then in Polish, each kept for the eye as
 * a phone in that language keeps it.
 */
@RunWith(AndroidJUnit4::class)
class DayAndListLinesTest {
    @get:Rule
    val compose = createComposeRule()

    private val eye = EachLanguage(compose)

    @Test
    fun aDayOnKetoOrLowCarbOffItsMacrosNamesItsCarbohydrateAsItsLineOfFiguresDoes() {
        eye.show { MacrosOffWhyLines(MacrosOffWhy(over = "carbs", under = "fat", causes = emptyList()), lessFibre = true) }

        eye.check("plans-macros-off-less-fibre") { language, lines ->
            val lean = if (language == "en") "Too much carbohydrate less fibre, too little fat." else "Za dużo węglowodanów bez błonnika, za mało tłuszczu."
            assertTrue(lines.toString(), lean in lines)
        }
    }

    @Test
    fun aDietsBandHoldsTheCarbohydrateTheInstanceCountsAndNamesItByThatFigure() {
        eye.show {
            // Keto from an instance that counts less fibre, and from one that does not say it; low-carb under its band.
            Text(carbsAgainst(carbs = 40.0, counted = 14.0, ceiling = 25.0, floor = 0.0))
            Text(carbsAgainst(carbs = 40.0, counted = null, ceiling = 25.0, floor = 0.0))
            Text(carbsAgainst(carbs = 70.0, counted = 40.0, ceiling = 100.0, floor = 50.0))
            // Under a figure in a grid: where it stands, by the figure held against the band.
            Text(carbsAim(carbs = 40.0, counted = 14.0, ceiling = 25.0, floor = 0.0))
            // A target alone, by what the instance says it counts.
            Text(carbsTarget(ceiling = 25.0, floor = 0.0, lessFibre = true))
            Text(carbsTarget(ceiling = 25.0, floor = 0.0, lessFibre = false))
        }

        eye.check("carbs-band-lines") { language, lines ->
            val said = if (language == "en") {
                listOf(
                    "carbs less fibre 14 g, at most 25 g",
                    "carbs 40 g, above the limit of 25 g",
                    "carbs less fibre 40 g, below the range 50–\u2060100 g",
                    "at most 25 g",
                    "carbs less fibre at most 25 g",
                    "carbohydrate at most 25 g",
                )
            } else {
                listOf(
                    "węglowodany bez błonnika 14 g, w normie do 25 g",
                    "węglowodany 40 g, ponad normę do 25 g",
                    "węglowodany bez błonnika 40 g, poniżej normy 50–\u2060100 g",
                    "w normie do 25 g",
                    "węglowodany bez błonnika do 25 g",
                    "węglowodany do 25 g",
                )
            }
            for (line in said) assertTrue("$line in $lines", line in lines)
        }
    }

    @Test
    fun aDayOffItsMacrosSaysWhatItHoldsTooMuchAndTooLittleOfAndEachThingThatMakesItSo() {
        val why = MacrosOffWhy(
            over = "fat",
            under = "protein",
            causes = listOf(MacrosOffCause.Fixed(26), MacrosOffCause.CookTime(15), MacrosOffCause.NoWaste, MacrosOffCause.Repeats(1), MacrosOffCause.ProteinKinds),
        )
        eye.show { MacrosOffWhyLines(why, lessFibre = false) }

        eye.check("plans-macros-off-why") { language, lines ->
            val lean = if (language == "en") "Too much fat, too little protein." else "Za dużo tłuszczu, za mało białka."
            assertTrue(lines.toString(), lean in lines)
            // Each cause on a line of its own.
            assertEquals(lines.toString(), 5, lines.count { it.startsWith("• ") })
        }
    }

    @Test
    fun aDayOffByALimitAloneSaysTheSideThatCounts() {
        eye.show {
            MacrosOffWhyLines(MacrosOffWhy(over = "fat", under = null, causes = emptyList()), lessFibre = false)
            MacrosOffWhyLines(MacrosOffWhy(over = null, under = "protein", causes = emptyList()), lessFibre = false)
        }

        eye.check("plans-macros-off-one-side") { language, lines ->
            val said = if (language == "en") listOf("Too much fat.", "Too little protein.") else listOf("Za dużo tłuszczu.", "Za mało białka.")
            assertEquals(said, lines.filter { it in said })
        }
    }

    @Test
    fun thePacksSayWhatOfThePlansFoodsStaysInTheFreezerAndWhy() {
        val names = mapOf("en" to "Bacon", "pl" to "Boczek")
        eye.show { language ->
            StaysFrozenLines(
                listOf(
                    FrozenKept(names.getValue(language), "g", amount = 220, packages = 1, later = false, mostInTwoDays = 130),
                    FrozenKept(names.getValue(language), "g", amount = 500, packages = 2, later = true, mostInTwoDays = 0),
                ),
            )
        }

        eye.check("plans-stays-frozen") { language, lines ->
            if (language == "en") {
                assertTrue(lines.toString(), "Stays in the freezer:" in lines)
                assertTrue(lines.toString(), lines.any { it.startsWith("• Bacon, 220 g: the plan eats at most 130 g of it in 2 days") })
            } else {
                assertTrue(lines.toString(), "Zostaje w zamrażarce:" in lines)
                assertTrue(lines.toString(), lines.any { it.startsWith("• Boczek, 220 g: w dwa dni plan zje z tego nie więcej niż 130 g") })
            }
            assertEquals(lines.toString(), 2, lines.count { it.startsWith("• ") })
        }
    }

    @Test
    fun aRowSaysWhosePantryHoldsWhatIsAtHomeAndWhatTheFreezerStillKeeps() {
        val names = mapOf("en" to "Firm tofu", "pl" to "Tofu naturalne")
        eye.show { language ->
            ShoppingItemRow(
                ShoppingItem(
                    id = "row-$language",
                    name = names.getValue(language),
                    totalQuantity = 1080.0,
                    toBuyQuantity = 380.0,
                    unit = "g",
                    displayUnit = "g",
                    atHome = 700.0,
                    purchasedQuantity = null,
                    pantryBestBefore = null,
                    estimatedCalories = 1500.0,
                    packs = null,
                    checked = false,
                    shares = listOf(ItemShare("a", "Adam", 540.0), ItemShare("e", "Ewa", 540.0)),
                    pantries = listOf(RowPantry("a", "Adam", 700.0)),
                    frozenKept = 220.0,
                ),
                busy = false,
                readOnly = false,
                waiting = false,
                onChange = {},
                onOpen = {},
            )
        }

        eye.check("shopping-from-pantries-and-the-freezer") { language, lines ->
            if (language == "en") {
                assertTrue(lines.toString(), "From the pantry: Adam 700 g" in lines)
                assertTrue(lines.toString(), "Still in the freezer: 220 g. The plan does not thaw it." in lines)
            } else {
                assertTrue(lines.toString(), "Ze spiżarni: Adam 700 g" in lines)
                assertTrue(lines.toString(), "Jeszcze w zamrażarce: 220 g. Plan tego nie rozmraża." in lines)
            }
        }
    }

    @Test
    fun aRowPartlyAtHomeSaysOfHowMuchByTheNumberAloneWhichFitsAnyWordCounted() {
        val names = mapOf("en" to "Garlic", "pl" to "Czosnek")
        eye.show { language ->
            Column {
                listOf(3.0, 1.0).forEach { needed ->
                    ShoppingItemRow(
                        ShoppingItem(
                            id = "row-$language-$needed",
                            name = names.getValue(language),
                            totalQuantity = needed,
                            toBuyQuantity = needed - 0.5,
                            unit = "g",
                            displayUnit = "clove",
                            atHome = 0.5,
                            purchasedQuantity = null,
                            pantryBestBefore = null,
                            estimatedCalories = 10.0,
                            packs = null,
                            checked = false,
                        ),
                        busy = false,
                        readOnly = false,
                        waiting = false,
                        onChange = {},
                        onOpen = {},
                    )
                }
            }
        }

        eye.check("shopping-of-how-much") { language, lines ->
            val said = if (language == "en") listOf("(of 3)", "(of 1)") else listOf("(z 3)", "(z 1)")
            said.forEach { assertTrue(lines.toString(), it in lines) }
        }
    }

    @Test
    fun aRowOfFreshMeatSaysHowManyOfItsPacksToBuyLaterAndTheDayAloneWhereAllOfThemWait() {
        val names = mapOf("en" to "Ground beef", "pl" to "Mielona wołowina")
        eye.show { language ->
            Column {
                listOf(1, 2).forEach { packs ->
                    ShoppingItemRow(
                        ShoppingItem(
                            id = "row-$language-$packs",
                            name = names.getValue(language),
                            totalQuantity = 450.0 * packs,
                            toBuyQuantity = 450.0 * packs,
                            unit = "g",
                            displayUnit = "g",
                            atHome = 0.0,
                            purchasedQuantity = null,
                            pantryBestBefore = null,
                            estimatedCalories = 1100.0 * packs,
                            packs = RowPacks(packs, 500.0, "g", 500.0 * packs),
                            checked = false,
                            buyLater = listOf(BuyLater(1, "2026-12-25")),
                        ),
                        busy = false,
                        readOnly = false,
                        waiting = false,
                        onChange = {},
                        onOpen = {},
                    )
                }
            }
        }

        eye.check("shopping-packs-to-buy-later") { language, lines ->
            val said =
                if (language == "en") listOf("Buy on Friday (25 Dec) at the earliest.", "Of these, buy 1 pack on Friday (25 Dec) at the earliest.")
                else listOf("Kup najwcześniej w piątek (25 gru).", "Z tego 1 opakowanie kup najwcześniej w piątek (25 gru).")
            assertEquals(lines.toString(), said, lines.filter { "25" in it })
        }
    }

    @Test
    fun aDayThatLacksMuchProteinSaysHowMuchOfWhatItAimsAt() {
        eye.show { ProteinShortLine(134.4, 178.0) }

        eye.check("plans-protein-short") { language, lines ->
            val said =
                if (language == "en") "Too little protein: 134 of 178 g, more than a fifth less than the day aims at."
                else "Za mało białka: 134 z 178 g, ponad jedną piątą mniej, niż zakłada dzień."
            assertTrue(lines.toString(), said in lines)
        }
    }

    @Test
    fun aRowBoughtByWeightSaysSoAndKeepsItsBoxUnderItsAmounts() {
        val names = mapOf("en" to "Turkey breast", "pl" to "Pierś z indyka")
        eye.show { language ->
            val turkey = ShoppingItem(
                id = "turkey-$language",
                name = names.getValue(language),
                totalQuantity = 240.0,
                toBuyQuantity = 240.0,
                unit = "g",
                displayUnit = "g",
                atHome = 0.0,
                purchasedQuantity = 1000.0,
                pantryBestBefore = null,
                estimatedCalories = 260.0,
                packs = null,
                checked = true,
                boughtLooseOn = "2026-11-24",
                byWeight = true,
            )
            var opened by remember { mutableStateOf(false) }
            ShoppingItemRow(turkey, busy = false, readOnly = false, waiting = false, onChange = {}, onOpen = { opened = true })
            if (opened) ShoppingItemSheet(turkey, busy = false, readOnly = false, onChange = {}, onClosed = { opened = false })
        }

        eye.check("shopping-bought-by-weight") { language, lines ->
            val name = names.getValue(language)
            val (closed, box) =
                if (language == "en") "bought by weight 1000 g" to "Bought by weight"
                else "kupione na wagę 1000 g" to "Kupione na wagę"
            assertTrue(lines.toString(), closed in lines)
            compose.onNode(hasShownText(name) and hasClickAction()).performClick()
            compose.onNodeWithText(box).assertIsDisplayed().assertIsOn()
        }
    }

    @Test
    fun aMealEatenFromAnotherPlanStandsInTheDiaryAndInAPlansDay() {
        val names = mapOf("en" to "Porridge with apple", "pl" to "Owsianka z jabłkiem")
        eye.show { language ->
            val meal = DiaryPlanMeal("m-$language", "breakfast", names.getValue(language), "r", eaten = true, calories = 420.0)
            OtherPlanMealRow(meal, onOpen = {})
            OtherPlanMealCard(EatenElsewhere(meal, "plan", Macros(14.0, 12.0, 62.0)), onOpen = {})
        }

        eye.check("diary-and-plan-a-meal-from-another-plan") { language, lines ->
            val (line, chip) = if (language == "en") "From another plan" to "from another plan" else "Z innego planu" to "z innego planu"
            assertTrue(lines.toString(), lines.any { it.startsWith(line) })
            assertTrue(lines.toString(), chip in lines)
        }
    }

    @Test
    fun theWindowOnHowADayIsChangedSaysWhatStaysTheWaysWhenAndWhatItChangesAndOpensTheWays() {
        eye.show { DayChangeHelpDialog(date = "2026-11-25", joint = true, onVariants = {}, onReroll = {}, onDismiss = {}) }

        eye.check("plans-how-to-change-a-day") { language, lines ->
            val (title, ways, change) = if (language == "en") {
                Triple("Changing a day and keeping your own meals", "Other ways…", "Change day…")
            } else {
                Triple("Jak zmienić dzień i zachować własne posiłki", "Inne warianty…", "Zmień dzień…")
            }
            assertTrue(lines.toString(), title in lines)
            assertTrue(lines.toString(), ways in lines)
            assertTrue(lines.toString(), change in lines)
            // Four ways, and five things a change takes with it in a joint plan.
            assertEquals(lines.toString(), 9, lines.count { it.startsWith("• ") })
        }
    }
}
