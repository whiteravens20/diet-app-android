// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import io.mockk.every
import io.mockk.mockk
import net.whiteravens.dietapp.domain.FreezerStock
import net.whiteravens.dietapp.domain.FrozenRest
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.PlanPacks
import net.whiteravens.dietapp.domain.PlanThawDay
import net.whiteravens.dietapp.domain.Thaw
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawLater
import net.whiteravens.dietapp.domain.ThawParcel
import org.junit.Assert.assertEquals
import org.junit.Test

/** On which day of a plan what goes in the freezer and what comes out of it is said, as the web's page says it. */
class FreezerTest {
    private fun meal(id: String, slot: String) = mockk<Meal>().also { meal ->
        every { meal.id } returns id
        every { meal.slot } returns slot
    }

    /** Three days from Monday, a lunch on each; Monday's opens a pack of chicken whose rest Wednesday takes 100 g of. */
    private fun plan(frozen: List<FrozenRest>, fromFreezer: List<FreezerStock> = emptyList()): MealPlan {
        val days = listOf("2026-01-05", "2026-01-06", "2026-01-07").mapIndexed { index, date ->
            mockk<PlanDay>().also { day ->
                every { day.date } returns date
                every { day.meals } returns listOf(meal("lunch-$index", "lunch"))
            }
        }
        return mockk<MealPlan>().also { plan ->
            every { plan.days } returns days
            every { plan.packs } returns PlanPacks(500.0, 250.0, emptyList(), frozen, fromFreezer)
        }
    }

    private val chicken = FrozenRest(
        ingredientId = "chicken",
        name = "Chicken breast",
        unit = "g",
        date = "2026-01-05",
        mealId = "lunch-0",
        amount = 350,
        thawed = listOf(Thaw("2026-01-07", "lunch-2", 100)),
        left = 250,
        inPantry = false,
    )

    /** What a day takes out of the freezer as the server says it: one food, its [parcels], and the next day's part. */
    private fun thawDay(date: String, vararg parcels: ThawParcel, quiet: Boolean = false, later: ThawLater? = null) = PlanThawDay(
        date,
        listOf(ThawFood("plan", "chicken", "Chicken breast", "g", parcels.toList(), parcels.sumOf { it.amount }, listOf("lunch"), later, 0)),
        quiet,
    )

    private fun withThaw(vararg days: PlanThawDay): MealPlan = plan(emptyList()).also { plan ->
        every { plan.packs } returns PlanPacks(500.0, 250.0, emptyList(), thaw = days.toList())
    }

    private val wednesday = ThawParcel(7, "me", 100, "lunch", "2026-01-07")

    @Test
    fun `a day's take from the freezer is said the day before it, from today on`() {
        val plan = withThaw(thawDay("2026-01-07", wednesday))

        assertEquals(listOf(ThawNoteOf(plan.packs.thaw[0], tomorrow = true)), thawNotesOf(plan, "2026-01-06", today = "2026-01-05"))
        assertEquals(emptyList<ThawNoteOf>(), thawNotesOf(plan, "2026-01-07", today = "2026-01-05"))
        // A day gone says nothing.
        assertEquals(emptyList<ThawNoteOf>(), thawNotesOf(plan, "2026-01-06", today = "2026-01-07"))
    }

    @Test
    fun `a day whose day before is over, or is no day of the plan, says its take on itself`() {
        val plan = withThaw(thawDay("2026-01-07", wednesday))
        assertEquals(listOf(ThawNoteOf(plan.packs.thaw[0], tomorrow = false)), thawNotesOf(plan, "2026-01-07", today = "2026-01-07"))
        val first = withThaw(thawDay("2026-01-05", wednesday.copy(date = "2026-01-05")))
        assertEquals(listOf(ThawNoteOf(first.packs.thaw[0], tomorrow = false)), thawNotesOf(first, "2026-01-05", today = "2026-01-05"))
    }

    @Test
    fun `the head of a day is marked while something is still to take out, not once it is out or nothing is taken out`() {
        val plan = withThaw(thawDay("2026-01-07", wednesday))
        assertEquals(true, thawing(thawNotesOf(plan, "2026-01-06", "2026-01-05")))
        val out = withThaw(thawDay("2026-01-07", wednesday.copy(out = true)))
        assertEquals(false, thawing(thawNotesOf(out, "2026-01-06", "2026-01-05")))
        val quiet = withThaw(thawDay("2026-01-07", wednesday, quiet = true))
        assertEquals(false, thawing(thawNotesOf(quiet, "2026-01-06", "2026-01-05")))
    }

    private fun parcel(amount: Int, mealType: String, date: String = "2026-12-12", out: Boolean = false) =
        ThawParcel(amount, "me", amount, mealType, date, out)

    private fun food(parcels: List<ThawParcel>, mealTypes: List<String>, later: ThawLater?, left: Int) =
        ThawFood("plan", "turkey", "Turkey breast", "g", parcels, parcels.sumOf { it.amount }, mealTypes, later, left)

    /** Four packages for a Saturday that eats 475 g at breakfast and lunch, 150 g kept for Sunday's breakfast. */
    private fun turkey(out: (Int) -> Boolean) = food(
        listOf(50, 165, 210, 200).map { parcel(it, if (it == 50 || it == 165) "breakfast" else "lunch", out = out(it)) },
        listOf("breakfast", "lunch"),
        ThawLater(150, "2026-12-13", "breakfast"),
        0,
    )

    private fun eaten(part: ThawFood) = part.amount - (part.later?.amount ?: 0) - part.left

    /** [whole] said in two parts, as a day's note says it: what is taken out already, and what is still to take out. */
    private fun split(whole: ThawFood) =
        thawPartOf(whole, whole.parcels.filter { it.out }) to thawPartOf(whole, whole.parcels.filter { !it.out })

    @Test
    fun `what is kept for the next day is said with what is still to take out, as what is out is eaten first`() {
        val (out, rest) = split(turkey { it == 50 || it == 165 })

        assertEquals(215, out.amount)
        assertEquals(listOf("breakfast"), out.mealTypes)
        assertEquals(null, out.later)
        assertEquals(0, out.left)
        assertEquals(410, rest.amount)
        assertEquals(listOf("lunch"), rest.mealTypes)
        assertEquals(ThawLater(150, "2026-12-13", "breakfast"), rest.later)
        assertEquals(0, rest.left)
    }

    @Test
    fun `the parts add up to the food, whichever packages are out`() {
        val wholes = listOf(50, 165, 210, 200).flatMap { first ->
            listOf(50, 165, 210, 200).map { second -> turkey { it == first || it == second } }
        } + listOf(
            listOf(true, false, false), listOf(false, true, false), listOf(false, false, true),
            listOf(true, true, false), listOf(false, true, true),
        ).map { outs ->
            // A package of 286 g for a lunch of 150 g, the rest not in the plan, beside two that a lunch and the next day eat.
            food(
                listOf(parcel(286, "lunch", out = outs[0]), parcel(120, "lunch", out = outs[1]), parcel(90, "dinner", out = outs[2])),
                listOf("lunch", "dinner"),
                ThawLater(60, "2026-12-13", null),
                136,
            )
        }

        for (whole in wholes) {
            val (out, rest) = split(whole)
            assertEquals(whole.amount, out.amount + rest.amount)
            assertEquals(eaten(whole), eaten(out) + eaten(rest))
            assertEquals(whole.later?.amount ?: 0, (out.later?.amount ?: 0) + (rest.later?.amount ?: 0))
            assertEquals(whole.left, out.left + rest.left)
            for (part in listOf(out, rest)) {
                assertEquals(true, part.left >= 0)
                assertEquals(true, eaten(part) >= 0)
            }
        }
    }

    @Test
    fun `no meal of the day is named for packages the day eats nothing of`() {
        val whole = food(
            listOf(parcel(300, "lunch", out = true), parcel(200, "breakfast", date = "2026-12-13")),
            listOf("lunch"),
            ThawLater(150, "2026-12-13", "breakfast"),
            50,
        )

        val rest = split(whole).second

        assertEquals(200, rest.amount)
        assertEquals(emptyList<String>(), rest.mealTypes)
        assertEquals(150, rest.later?.amount)
        assertEquals(50, rest.left)
    }

    @Test
    fun `the meals of the day its packages are for are named, not the next day's meal of the same name`() {
        // Saturday eats 100 g at breakfast and 200 g at lunch, Sunday 150 g at breakfast; 30 g are not in the plan.
        val whole = food(
            listOf(parcel(100, "breakfast", out = true), parcel(200, "lunch"), parcel(180, "breakfast", date = "2026-12-13")),
            listOf("breakfast", "lunch"),
            ThawLater(150, "2026-12-13", "breakfast"),
            30,
        )

        val rest = split(whole).second

        assertEquals(380, rest.amount)
        assertEquals(listOf("lunch"), rest.mealTypes)
        assertEquals(150, rest.later?.amount)
        assertEquals(30, rest.left)
    }

    @Test
    fun `the day's meals are named for a package of the next day that the day eats, the day's own gone`() {
        val whole = food(
            listOf(parcel(300, "breakfast"), parcel(200, "breakfast", date = "2026-12-13")),
            listOf("breakfast"),
            ThawLater(150, "2026-12-13", "breakfast"),
            50,
        )

        val part = thawPartOf(whole, whole.parcels.drop(1))

        assertEquals(200, part.amount)
        assertEquals(listOf("breakfast"), part.mealTypes)
        assertEquals(null, part.later)
        assertEquals(0, part.left)
        assertEquals(whole, thawPartOf(whole, whole.parcels))
    }

    @Test
    fun `a rest goes in with the meal that opens its pack, or with its day where that meal is the other plan's`() {
        val other = chicken.copy(ingredientId = "salmon", mealId = "their-lunch")
        val monday = plan(listOf(chicken, other)).days[0]

        val (byMeal, ofDay) = frozenOfDay(plan(listOf(chicken, other)), monday)

        assertEquals(mapOf("lunch-0" to listOf(chicken)), byMeal)
        assertEquals(listOf(other), ofDay)
        assertEquals(emptyMap<String, List<FrozenRest>>() to emptyList<FrozenRest>(), frozenOfDay(plan(listOf(chicken)), plan(listOf(chicken)).days[1]))
    }
}
