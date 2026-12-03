// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.profiles

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import net.whiteravens.dietapp.data.remote.CalorieCalculationDto
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.testing.fixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What sets the calorie target in the pace's place, as the web application's form says it: a target typed by hand where
 * the form holds one, else grams that stand, and the pace where the target is calculated. The calculations are the
 * calorie answer a running backend gave, with its source and grams set.
 */
class PaceDecidedTest {
    private val json = AppModule.json()

    private fun target(source: String, grams: Boolean): CalorieTarget {
        val captured = json.parseToJsonElement(fixture("profile-calories")).jsonObject
        val come = JsonObject(mapOf("calories" to JsonPrimitive(2100), "difference" to JsonPrimitive(0), "proteinPerKg" to JsonPrimitive(2.0)))
        val changed: Map<String, JsonElement> = captured + ("source" to JsonPrimitive(source)) + (if (grams) mapOf("grams" to come) else emptyMap())
        return json.decodeFromJsonElement(CalorieCalculationDto.serializer(), JsonObject(changed)).toDomain()
    }

    @Test
    fun `a calculated target leaves the pace to set it, and nothing is said before the figures are known`() {
        assertNull(paceDecidedBy(target("calculated", grams = false), typed = false))
        assertNull(paceDecidedBy(null, typed = true))
    }

    @Test
    fun `grams that stand set it unless the form holds a target typed by hand, which goes before them`() {
        assertEquals(PaceDecidedBy.GRAMS, paceDecidedBy(target("manual_override", grams = true), typed = false))
        assertEquals(PaceDecidedBy.TYPED, paceDecidedBy(target("manual_override", grams = true), typed = true))
        assertEquals(PaceDecidedBy.TYPED, paceDecidedBy(target("manual_override", grams = false), typed = true))
    }
}
