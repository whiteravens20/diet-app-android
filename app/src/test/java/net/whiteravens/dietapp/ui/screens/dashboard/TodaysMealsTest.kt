// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import net.whiteravens.dietapp.domain.DiaryPlanMeal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

/** Which of a day's meals the dashboard shows first, by the time and by what is eaten. */
class TodaysMealsTest {
    private fun meal(slot: String, eaten: Boolean = false) = DiaryPlanMeal(slot, slot, slot, "r-$slot", eaten, 400.0)

    private fun at(time: String, vararg meals: DiaryPlanMeal) = todaysMeals(meals.toList(), LocalTime.parse(time))

    @Test
    fun `the meal of the time of day comes first, the others after it in the day's order`() {
        val day = at("08:00", meal("dinner"), meal("snack"), meal("breakfast"), meal("lunch"))

        assertEquals("breakfast" to false, day.next?.slot to day.late)
        assertEquals(listOf("lunch", "snack", "dinner"), day.others.map { it.slot })
    }

    @Test
    fun `a meal eaten makes way for the one after it, which is still to come`() {
        val day = at("08:00", meal("breakfast", eaten = true), meal("lunch"), meal("dinner"))

        assertEquals("lunch" to false, day.next?.slot to day.late)
        assertEquals(listOf("breakfast", "dinner"), day.others.map { it.slot })
    }

    @Test
    fun `a time the day has no meal at shows the one after it, and one not marked before it stays among the others`() {
        val day = at("10:30", meal("breakfast"), meal("lunch"), meal("dinner"))

        assertEquals("lunch" to false, day.next?.slot to day.late)
        assertEquals(listOf("breakfast", "dinner"), day.others.map { it.slot })
    }

    @Test
    fun `with nothing left from now on, the last not eaten before is shown`() {
        val day = at("20:00", meal("breakfast"), meal("lunch"), meal("snack", eaten = true), meal("dinner", eaten = true))

        assertEquals("lunch" to true, day.next?.slot to day.late)
        assertEquals(listOf("breakfast", "snack", "dinner"), day.others.map { it.slot })
    }

    @Test
    fun `a day eaten whole has no next meal, and all of its meals stand together`() {
        val day = at("20:00", meal("breakfast", eaten = true), meal("dinner", eaten = true))

        assertNull(day.next)
        assertFalse(day.late)
        assertEquals(listOf("breakfast", "dinner"), day.others.map { it.slot })
    }

    @Test
    fun `two meals of one time of day are both kept`() {
        val first = DiaryPlanMeal("one", "snack", "Owsianka", "r", false, 200.0)
        val second = DiaryPlanMeal("two", "snack", "Jabłko", null, false, 80.0)
        val day = todaysMeals(listOf(first, second), LocalTime.of(16, 0))

        assertEquals("one" to listOf("two"), day.next?.id to day.others.map { it.id })
    }
}
