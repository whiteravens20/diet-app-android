// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.local

import net.whiteravens.dietapp.data.remote.MealPlanDto
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.testing.fixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansAtHandTest {
    private val plan = AppModule.json().decodeFromString<MealPlanDto>(fixture("meal-plan")).toDomain()
    private val plans = PlansAtHand()

    @Test
    fun `a plan the server answers takes the place of the one at hand, and a copy read meanwhile does not`() {
        val copy = plan.copy(syncedAt = 1L)
        assertSame(copy, plans.orNewer(copy))
        assertSame(copy, plans[plan.id])

        val answered = plan.copy(revision = plan.revision + 1, syncedAt = 2L)
        plans.take(answered)

        assertSame(answered, plans.orNewer(plan.copy(syncedAt = 1L)))
        assertSame(answered, plans[plan.id])
    }

    @Test
    fun `the plans asked for last stay at hand where there are more than a page of the list holds, until they are forgotten`() {
        val all = List(21) { plan.copy(id = "plan-$it") }
        all.take(20).forEach(plans::take)
        assertNotNull(plans["plan-0"])

        plans.take(all.last())

        assertEquals(listOf("plan-1"), all.map { it.id }.filter { plans[it] == null })
        plans.forget("plan-0")
        assertNull(plans["plan-0"])
        assertNotNull(plans["plan-2"])
        plans.forgetAll()
        assertEquals(emptyList<String>(), all.map { it.id }.filter { plans[it] != null })
    }

    @Test
    fun `a plan read before the application went over to another language is named in the one before, and a plan read since is not`() {
        var language = "en"
        var now = 100L
        val spoken = PlansAtHand({ language }, { now })
        val before = plan.copy(syncedAt = 99L)
        assertFalse(spoken.inAnotherLanguage(before))

        // The first plan asked for in the new language tells it, whichever it is.
        language = "pl"
        spoken[plan.id]
        now = 200L

        assertTrue(spoken.inAnotherLanguage(before))
        assertFalse(spoken.inAnotherLanguage(plan.copy(syncedAt = 150L)))
    }
}
