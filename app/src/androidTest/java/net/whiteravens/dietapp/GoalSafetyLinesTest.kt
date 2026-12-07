// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.CaloriePreview
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.Expenditure
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.MacroSplit
import net.whiteravens.dietapp.domain.ProteinHeld
import net.whiteravens.dietapp.testing.EachLanguage
import net.whiteravens.dietapp.ui.components.ExpenditureProposal
import net.whiteravens.dietapp.ui.components.ExpenditureTooFast
import net.whiteravens.dietapp.ui.screens.profiles.DietAbout
import net.whiteravens.dietapp.ui.screens.profiles.LimitFields
import net.whiteravens.dietapp.ui.screens.profiles.CaloriePreviewCard
import net.whiteravens.dietapp.ui.screens.profiles.OwnTargetField
import net.whiteravens.dietapp.ui.screens.profiles.PaceChoice
import net.whiteravens.dietapp.ui.screens.profiles.ProfileForm
import net.whiteravens.dietapp.ui.screens.profiles.ProfileMarks
import net.whiteravens.dietapp.ui.screens.profiles.RiskNote
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the goal's safety says on the phone: a body under 18 or underweight told that no loss is planned, with nothing
 * to tick; the paces from 65, a faster pace kept counted as the slower one, and what a slowed pace loses at first; the
 * least a target typed by hand may be; protein raised or held for the body; the real expenditure's proposal stopped at
 * the body's rest, and a weight changing too fast for it; and what a limit of one kind of protein costs a vegan day.
 * In English, then in Polish, each kept for the eye.
 */
@RunWith(AndroidJUnit4::class)
class GoalSafetyLinesTest {
    @get:Rule
    val compose = createComposeRule()

    private val eye = EachLanguage(compose)

    @Test
    fun aBodyUnder18OrUnderweightIsToldThatNoLossIsPlannedWithNothingToTick() {
        eye.show {
            RiskNote(listOf("minor"))
            RiskNote(listOf("underweight"))
        }

        eye.check("profiles-no-loss-planned") { language, lines ->
            val minor = if (language == "en") "Under 18 the application plans no loss" else "Poniżej 18 lat aplikacja nie planuje redukcji"
            val held = if (language == "en") "The goal is saved, but plans follow maintenance." else "Wybrany cel zostaje zapisany, ale plany trzymają się zapotrzebowania."
            val help = if (language == "en") {
                "If controlling food has become a way to cope with feelings, talk to a doctor."
            } else {
                "Jeśli kontrola jedzenia stała się sposobem radzenia sobie z emocjami, porozmawiaj z lekarzem."
            }
            assertTrue(lines.toString(), lines.any { it.startsWith(minor) })
            assertEquals(lines.toString(), 2, lines.count { it == held })
            // Where to turn is said to the underweight body alone.
            assertEquals(lines.toString(), 1, lines.count { it == help })
            assertTrue(compose.onAllNodes(isToggleable()).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun from65AFasterPaceKeptCountsAsTheSlowerOneAndASlowedPaceSaysWhatItLosesAtFirst() {
        val paces = olderPaces()
        // A woman of 70 who chose a kilogram a week before the rule: the pace is kept and counted as half a kilogram.
        val form = ProfileForm(sex = "female", weeklyLossTarget = "1.0")
        eye.show {
            PaceChoice(form, WeightUnit.KG, paces) {}
            CaloriePreviewCard(CaloriePreview(paces.last(), paces), behind = false, waiting = false, failed = false, refused = false, carbsLessFibre = false)
        }

        eye.check("profiles-paces-from-65") { language, lines ->
            val (counted, age, loses, pregnancy) = if (language == "en") {
                listOf(
                    "counted as 0.5 kg",
                    "From 65 a plan is made for a loss of at most 0.5 kg a week, so that muscle is not lost with the fat.",
                    "at first about 0.45 kg a week",
                    "When pregnant or breastfeeding, do not plan a loss: ask a doctor.",
                )
            } else {
                listOf(
                    "liczone jako 0,5 kg",
                    "Od 65 lat plan zakłada redukcję najwyżej o 0,5 kg na tydzień, żeby razem z tłuszczem nie tracić mięśni.",
                    "na początku to około 0,45 kg tygodniowo",
                    "W ciąży i w czasie karmienia piersią nie planuj redukcji: zapytaj lekarza.",
                )
            }
            assertTrue(lines.toString(), lines.any { counted in it })
            assertTrue(lines.toString(), age in lines)
            assertTrue(lines.toString(), lines.any { loses in it })
            assertTrue(lines.toString(), pregnancy in lines)
            // Each line of the card follows from the one before: the pace chosen counts as half a kilogram, and what
            // that asks for is slowed.
            val (heldForAge, asks) = if (language == "en") {
                "The pace you chose, 1 kg a week, counts as 0.5 kg: from 65 a plan is made for a loss of no more than that." to
                    "A pace of 0.5 kg a week asks for 550 kcal a day less."
            } else {
                "Wybrane tempo 1 kg na tydzień liczy się jako 0,5 kg: od 65 lat plan zakłada redukcję najwyżej o tyle." to
                    "Tempo 0,5 kg na tydzień wymaga 550 kcal dziennie mniej."
            }
            assertTrue(lines.toString(), heldForAge in lines)
            assertTrue(lines.toString(), lines.any { it.startsWith(asks) })
            // The faster pace that is not the profile's is not offered.
            assertTrue(lines.toString(), lines.none { "0.75" in it || "0,75" in it })
        }
    }

    @Test
    fun aTargetTypedByHandSaysTheLeastThisBodyMayType() {
        eye.show { OwnTargetField(ProfileForm(ownTarget = "1100"), ProfileMarks(), {}, least = 1123.0) }

        eye.check("profiles-least-typed-target") { language, lines ->
            val hint = if (language == "en") "At least 1123 kcal. Leave it empty and the pace decides." else "Najmniej 1123 kcal. Zostaw puste, a zdecyduje tempo."
            assertTrue(lines.toString(), hint in lines)
        }
    }

    @Test
    fun theRealExpendituresProposalSaysWhereItStopsAndThatADiaryWrittenInPartGivesTooLowAFigure() {
        val shown = Expenditure(state = "proposed", estimate = 1500, maintenance = 2453, correction = -610, target = 1903, targetCorrected = 1752, held = true)
        eye.show { ExpenditureProposal(shown, deciding = false, failed = null, onAccept = {}, onLater = {}) }

        eye.check("dashboard-expenditure-held") { language, lines ->
            val held = if (language == "en") "The application goes no lower: the target stops at 1752 kcal." else "Niżej aplikacja nie zejdzie: cel zatrzymuje się na 1752 kcal."
            val caution = if (language == "en") "A diary with days written in part gives a figure too low." else "Dziennik z dniami zapisanymi tylko w części daje za niską liczbę."
            assertTrue(lines.toString(), held in lines)
            assertTrue(lines.toString(), lines.any { it.startsWith(caution) })
        }
    }

    @Test
    fun aVeganProfileIsToldThatALimitOfOneKindOfProteinMayLeaveADayShortOfItsProtein() {
        eye.show { LimitFields(ProfileForm(dietType = "vegan"), ProfileMarks(), {}) }

        eye.check("profiles-same-kind-vegan") { language, lines ->
            val vegan = if (language == "en") {
                "On the vegan diet most protein comes from legumes (tofu included). Dishes without them hold less, so with a limit a day may fall short of its protein target."
            } else {
                "Na diecie wegańskiej większość białka dają strączki (z tofu). Dania bez nich mają mniej białka, więc z limitem dzień może wyjść poniżej celu białka."
            }
            assertTrue(lines.toString(), vegan in lines)
        }
    }

    @Test
    fun aVegetarianProfileIsToldNothingOfIt() {
        eye.show { LimitFields(ProfileForm(dietType = "vegetarian"), ProfileMarks(), {}) }

        eye.check("profiles-same-kind-vegetarian") { language, lines ->
            val vegan = if (language == "en") "On the vegan diet most protein comes from legumes" else "Na diecie wegańskiej większość białka"
            val kinds = if (language == "en") "Kinds of protein:" else "Rodzaje białka:"
            assertTrue(lines.toString(), lines.any { it.startsWith(kinds) })
            assertTrue(lines.toString(), lines.none { it.startsWith(vegan) })
        }
    }

    @Test
    fun aWeightChangingTooFastIsSaidToBeTooEarlyToGoByInTheAccountsUnitWithNothingToDecide() {
        val falling = Expenditure(state = "too_fast", estimate = 3530, maintenance = 2828, correction = null, target = 2278, targetCorrected = null, kgPerWeek = -1.41)
        eye.show {
            ExpenditureTooFast(falling, WeightUnit.KG)
            ExpenditureTooFast(falling.copy(kgPerWeek = 1.06), WeightUnit.LB)
        }

        eye.check("dashboard-expenditure-too-fast") { language, lines ->
            val (down, up, why) = if (language == "en") {
                Triple(
                    "Your weight is falling by 1.4 kg a week, faster than 1% of your body weight.",
                    "Your weight is rising by 2.3 lb a week, faster than 1% of your body weight.",
                    "With a change this fast much of it may be water, so your real expenditure cannot be judged yet. The app looks again in a week.",
                )
            } else {
                Triple(
                    "Waga spada o 1,4 kg na tydzień, szybciej niż o 1% masy ciała.",
                    "Waga rośnie o 2,3 lb na tydzień, szybciej niż o 1% masy ciała.",
                    "Przy tak szybkiej zmianie dużą jej część może stanowić woda, więc rzeczywistego wydatku nie da się jeszcze ocenić. Aplikacja sprawdzi to znowu za tydzień.",
                )
            }
            assertTrue(lines.toString(), lines.any { it == "$down $why" })
            assertTrue(lines.toString(), lines.any { it == "$up $why" })
            assertTrue(compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun proteinHeldForTheBodySaysWhereItWasRaisedOrHeldAndPerKilogramOfWhichWeight() {
        // As the API works them out: a woman of 40, 160 cm and 90 kg on the vegan diet, 1400 kcal typed, raised to 1.2 g
        // for each of the 64 kg of a BMI of 25; and a man of 30, 178 cm and 69.7 kg, very active, on the high-protein
        // diet, held at 3 g for each of his own kilograms.
        fun target(bmr: Double, maintenance: Double, target: Double, macros: Triple<Double, Double, Double>, held: ProteinHeld) = CalorieTarget(
            bmr = bmr,
            maintenance = maintenance,
            dailyDeficit = maintenance - target,
            weeklyLossTarget = null,
            requestedDeficit = 0.0,
            dailyTarget = target,
            targetMacros = Nutrition(calories = target, protein = macros.first, fat = macros.second, carbs = macros.third),
            source = if (target < maintenance) "manual_override" else "calculated",
            safetyFloor = if (target < maintenance) 1200.0 else 1500.0,
            safetyFloorApplied = false,
            deficitCapped = false,
            maintenanceUnderFloor = false,
            goalHeld = false,
            warnings = emptyList(),
            proteinHeld = held,
        )
        val raised = target(1539.0, 2155.0, 1400.0, Triple(77.0, 42.0, 178.0), ProteinHeld(lifted = true, grams = 77, perKg = 1.2, onRealWeight = false))
        val held = target(1665.0, 3330.0, 3330.0, Triple(209.0, 128.0, 336.0), ProteinHeld(lifted = false, grams = 209, perKg = 3.0, onRealWeight = true))
        eye.show {
            CaloriePreviewCard(CaloriePreview(raised, listOf(raised)), behind = false, waiting = false, failed = false, refused = false, carbsLessFibre = false)
            CaloriePreviewCard(CaloriePreview(held, listOf(held)), behind = false, waiting = false, failed = false, refused = false, carbsLessFibre = false)
        }

        eye.check("profiles-protein-held") { language, lines ->
            val (up, down) = if (language == "en") {
                "Protein was raised to 77 g a day, 1.2 g per kilogram of the weight at a BMI of 25: your diet's share of the target gave less than your body needs to keep its muscles." to
                    "Protein was held at 209 g a day, 3 g per kilogram of your weight: your diet's share of the target gave more than the safe upper limit."
            } else {
                "Białko podniesiono do 77 g dziennie, czyli 1,2 g na kilogram masy przy BMI 25: udział twojej diety w celu dawał mniej, niż ciało potrzebuje, żeby chronić mięśnie." to
                    "Białko ograniczono do 209 g dziennie, czyli 3 g na kilogram twojej masy ciała: udział twojej diety w celu dawał więcej niż bezpieczna górna granica."
            }
            assertTrue(lines.toString(), up in lines)
            assertTrue(lines.toString(), down in lines)
        }
    }

    @Test
    fun aDietWithACeilingOfCarbohydrateSaysOnceHowItIsCountedAsTheInstanceCountsItAndItsCautionSaysNothingOfIt() {
        eye.show {
            DietAbout("keto", MacroSplit(25, 70, 5), limitsOn = false, lessFibre = true)
            DietAbout("low_carb", MacroSplit(30, 50, 20), limitsOn = false, lessFibre = false)
            DietAbout("balanced", MacroSplit(25, 30, 45), limitsOn = false, lessFibre = false)
        }

        eye.check("profiles-diet-counts") { language, lines ->
            val (lessFibre, withFibre, caution, fibre) = if (language == "en") {
                listOf(
                    "Carbohydrate is counted less its fibre, and a product with a barcode as its label gives it.",
                    "Carbohydrate is counted with its fibre.",
                    "Before you start, ask a doctor",
                    "fibre",
                )
            } else {
                listOf(
                    "Węglowodany liczone są bez błonnika, a produkt z kodem kreskowym tak, jak podaje jego etykieta.",
                    "Węglowodany liczone są razem z błonnikiem.",
                    "Zanim zaczniesz, porozmawiaj z lekarzem",
                    "błonni",
                )
            }
            // Keto from an instance that counts less fibre, low-carb from one that does not say it; balanced says neither.
            assertEquals(lines.toString(), 1, lines.count { it == lessFibre })
            assertEquals(lines.toString(), 1, lines.count { it == withFibre })
            assertTrue(lines.toString(), lines.filter { it.startsWith(caution) }.none { fibre in it })
        }
    }

    @Test
    fun theDietChosenSaysWhatItsDayAimsAtWhatKetoSwitchesOnAndItsCaution() {
        eye.show {
            // Keto from an instance that counts its carbohydrate less its fibre.
            DietAbout("keto", MacroSplit(25, 70, 5), limitsOn = true, lessFibre = true)
            DietAbout("vegan", MacroSplit(20, 28, 52), limitsOn = true, lessFibre = false)
            DietAbout("high_protein", MacroSplit(35, 30, 35), limitsOn = true, lessFibre = false)
            // Where no profile is written, keto says nothing of the limits; low-carb from an instance that does not say it counts less fibre.
            DietAbout("low_carb", MacroSplit(30, 50, 20), limitsOn = false, lessFibre = false)
        }

        eye.check("profiles-diet-about") { language, lines ->
            val (keto, limits, vegan, kidney, lowCarb) = if (language == "en") {
                listOf(
                    "A day of this diet aims at 25% of its energy from protein, 70% from fat and at most 5% from carbohydrate less its fibre.",
                    "Choosing this diet turns on two limits from labels where they are not set: fibre at least 25 g and saturated fat at most a tenth of the day's energy.",
                    "You need a reliable source of vitamin B12, such as a supplement or fortified foods. The application does not count vitamins.",
                    "With kidney disease, do not follow this diet without a doctor's approval.",
                    "A day of this diet aims at 30% of its energy from protein, 50% from fat and at most 20% from carbohydrate.",
                )
            } else {
                listOf(
                    "Dzień tej diety celuje w 25% energii z białka, 70% z tłuszczów i najwyżej 5% z węglowodanów bez błonnika.",
                    "Wybranie tej diety włącza dwa limity z etykiet, jeśli nie są ustawione: błonnik co najmniej 25 g i tłuszcze nasycone najwyżej jedna dziesiąta energii dnia.",
                    "Potrzebne jest pewne źródło witaminy B12, na przykład suplement albo produkty wzbogacane. Aplikacja nie liczy witamin.",
                    "Przy chorobie nerek nie stosuj tej diety bez zgody lekarza.",
                    "Dzień tej diety celuje w 30% energii z białka, 50% z tłuszczów i najwyżej 20% z węglowodanów.",
                )
            }
            assertTrue(lines.toString(), keto in lines)
            assertEquals(lines.toString(), 1, lines.count { it == limits })
            assertTrue(lines.toString(), vegan in lines)
            assertTrue(lines.toString(), kidney in lines)
            assertTrue(lines.toString(), lowCarb in lines)
            // Keto's and low-carb's caution, once each.
            assertEquals(lines.toString(), 2, lines.count { it.startsWith(if (language == "en") "Before you start, ask a doctor" else "Zanim zaczniesz, porozmawiaj z lekarzem") })
        }
    }

    /**
     * The paces of a woman of 70, 165 cm and 71 kg, moderately active, as the API works them out: from half a kilogram
     * a quarter of her maintenance holds the pace, and the two faster paces count as half a kilogram.
     */
    private fun olderPaces(): List<CalorieTarget> {
        fun pace(chosen: String?, target: Double, requested: Double, capped: Boolean = false, heldForAge: Boolean = false) = CalorieTarget(
            bmr = 1230.0,
            maintenance = 1968.0,
            dailyDeficit = 1968.0 - target,
            weeklyLossKg = Math.round((1968.0 - target) * 7 * 100 / 7700) / 100.0,
            weeklyLossTarget = chosen,
            requestedDeficit = requested,
            dailyTarget = target,
            targetMacros = Nutrition(calories = target, protein = 90.0, fat = target * 0.3 / 9, carbs = target * 0.45 / 4),
            source = "calculated",
            safetyFloor = 1200.0,
            safetyFloorApplied = false,
            deficitCapped = capped,
            paceHeldForAge = heldForAge,
            maintenanceUnderFloor = false,
            goalHeld = false,
            warnings = if (target < 1550) listOf("older", "low_target") else listOf("older"),
        )
        return listOf(
            pace(null, 1968.0, 0.0),
            pace("0.25", 1693.0, 275.0),
            pace("0.5", 1476.0, 550.0, capped = true),
            // From 65 the faster paces count as half a kilogram: what they ask for is said as they count.
            pace("0.75", 1476.0, 550.0, capped = true, heldForAge = true),
            pace("1.0", 1476.0, 550.0, capped = true, heldForAge = true),
        )
    }
}
