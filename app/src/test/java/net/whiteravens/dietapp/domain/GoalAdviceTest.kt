// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What the day of the target weight asks of the pace: the table the web holds its advice to, the same here. */
class GoalAdviceTest {
    private val today = LocalDate.of(2027, 1, 4)

    /** What each pace of none, 0.25, 0.5, 0.75 and 1 kg a week loses at first for the body, as the API works it out. */
    private fun losing(vararg kg: Double): List<CalorieTarget> = kg.map { loss ->
        CalorieTarget(
            bmr = 1780.0,
            maintenance = 2759.0,
            dailyDeficit = loss * 1100,
            weeklyLossKg = loss,
            requestedDeficit = loss * 1100,
            dailyTarget = 2759 - loss * 1100,
            targetMacros = Nutrition(2209.0, 138.0, 74.0, 249.0),
            source = "calculated",
            safetyFloor = 1500.0,
            safetyFloorApplied = false,
            deficitCapped = false,
            maintenanceUnderFloor = false,
            goalHeld = false,
            warnings = emptyList(),
        )
    }

    /** Every pace losing what it names. */
    private val asNamed = losing(0.0, 0.25, 0.5, 0.75, 1.0)

    /** 90 kg wanting 85 by [by], at [paces], the pace setting the target and none chosen, unless said otherwise. */
    private fun advice(
        weightKg: Double? = 90.0,
        targetKg: Double? = 85.0,
        by: LocalDate? = today.plusDays(70),
        paces: List<CalorieTarget>? = asNamed,
        paceSets: Boolean = true,
        chosen: String? = null,
    ) = goalAdvice(weightKg, targetKg, by, today, paces, paceSets, chosen)

    @Test
    fun saysNothingWithoutADayWithoutATargetWeightOrWithTheTargetWeightReached() {
        assertNull(advice(by = null))
        assertNull(advice(targetKg = null))
        assertNull(advice(targetKg = 90.0))
        assertNull(advice(targetKg = 95.0))
    }

    @Test
    fun saysThatADayGoneIsGoneWhateverThePace() {
        assertEquals(GoalAdvice.Passed, advice(by = today.minusDays(1)))
        assertEquals(GoalAdvice.Passed, advice(by = today.minusDays(1), paceSets = false))
    }

    @Test
    fun namesTheSlowestPaceThatGetsThereFiveKilogramsInTenWeeksIsHalfAKilogramAWeek() {
        assertEquals(GoalAdvice.Pace(neededKg = 0.5, pace = "0.5", lossKg = 0.5, chosen = false), advice())
        // Twice as far, a quarter of a kilogram a week gets there; a day nearer than that, it does not.
        assertEquals("0.25", (advice(by = today.plusDays(140)) as GoalAdvice.Pace).pace)
        assertEquals("0.5", (advice(by = today.plusDays(139)) as GoalAdvice.Pace).pace)
    }

    @Test
    fun saysThePaceChosenLosesEnoughWhereItLosesAsMuchAndOffersTheSlowerOneWhereItLosesMore() {
        assertTrue((advice(chosen = "0.5") as GoalAdvice.Pace).chosen)
        assertEquals(GoalAdvice.Pace(0.5, "0.5", 0.5, chosen = false), advice(chosen = "1.0"))
        assertEquals(GoalAdvice.Pace(0.5, "0.5", 0.5, chosen = false), advice(chosen = "0.25"))
    }

    @Test
    fun namesASlowedPaceByWhatItReallyLoses() {
        // 1 % of the weight a week holds 0.75 and 1 kg at 0.62.
        val slowed = losing(0.0, 0.25, 0.5, 0.62, 0.62)

        val pace = advice(paces = slowed, by = today.plusDays(59)) as GoalAdvice.Pace
        assertEquals("0.75", pace.pace)
        assertEquals(0.62, pace.lossKg, 0.0)
    }

    @Test
    fun givesTheDayTheFastestPaceAPlanKeepsReachesTheTargetWeightAroundWhereNoneGetsThere() {
        val slowed = losing(0.0, 0.25, 0.5, 0.62, 0.62)

        // 5 kg in five weeks is a kilogram a week; 0.62 kg a week takes 57 days.
        assertEquals(
            GoalAdvice.TooNear(neededKg = 1.0, pace = "0.75", lossKg = 0.62, reachedOn = today.plusDays(57), chosen = false),
            advice(paces = slowed, by = today.plusDays(35)),
        )
        assertTrue((advice(paces = slowed, by = today.plusDays(35), chosen = "1.0") as GoalAdvice.TooNear).chosen)
    }

    @Test
    fun from65CountsTheFasterPacesAsHalfAKilogramAndNamesThatOne() {
        val held = losing(0.0, 0.25, 0.5, 0.5, 0.5)

        val tooNear = advice(paces = held, by = today.plusDays(49), chosen = "1.0") as GoalAdvice.TooNear
        assertEquals("0.5", tooNear.pace)
        assertEquals(today.plusDays(70), tooNear.reachedOn)
        assertEquals(5.0 * 7 / 49, tooNear.neededKg!!, 1e-9)
        assertTrue(tooNear.chosen)
        assertEquals(GoalAdvice.Pace(0.5, "0.5", 0.5, chosen = true), advice(paces = held, chosen = "0.75"))
    }

    @Test
    fun namesTheSlowestOfThePacesTheLowestTargetMakesEqual() {
        val floored = losing(0.0, 0.25, 0.31, 0.31, 0.31)

        val pace = advice(paces = floored, by = today.plusDays(120)) as GoalAdvice.Pace
        assertEquals("0.5", pace.pace)
        assertEquals(0.31, pace.lossKg, 0.0)
    }

    @Test
    fun saysNothingWhereNoPaceLosesForTheBodyOrBeforeThePacesAreKnown() {
        assertNull(advice(paces = losing(0.0, 0.0, 0.0, 0.0, 0.0)))
        assertNull(advice(paces = null))
    }

    @Test
    fun saysWhatAWeekHasToLoseAndNamesNoPaceWhereThePaceSetsNoTarget() {
        assertEquals(GoalAdvice.Needs(0.5), advice(paceSets = false))
        assertNull(advice(paceSets = false, by = today))
    }

    @Test
    fun givesForTheDayItselfOnlyTheDayTheFastestPaceGetsThere() {
        assertEquals(
            GoalAdvice.TooNear(neededKg = null, pace = "1.0", lossKg = 1.0, reachedOn = today.plusDays(35), chosen = false),
            advice(by = today),
        )
    }
}
