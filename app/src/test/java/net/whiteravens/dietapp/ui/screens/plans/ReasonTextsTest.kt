// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.whiteravens.dietapp.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * The words of what stands against a meal and of why a substitution may not be made: every reason the contract names has
 * words of its own in the app, and one this version of the app does not know, which a newer server may give, is said as
 * such, never as another reason.
 */
class ReasonTextsTest {
    private val schemas: JsonObject = Json.parseToJsonElement(
        File(checkNotNull(System.getProperty("contract.dir")) { "The build sets contract.dir" }, "openapi.json").readText(),
    ).jsonObject.getValue("components").jsonObject.getValue("schemas").jsonObject

    private fun JsonObject.choices(): Set<String> = getValue("enum").jsonArray.map { it.jsonPrimitive.content }.toSet()

    @Test
    fun `every conflict of the contract has words of its own, and only those`() {
        val conflicts = schemas.getValue("PlannedMeal").jsonObject.getValue("properties").jsonObject
            .getValue("restrictionConflicts").jsonObject.getValue("items").jsonObject.choices()

        assertEquals(conflicts, CONFLICT_TEXTS.keys)
        assertEquals(conflicts.size, CONFLICT_TEXTS.values.toSet().size)
        conflicts.forEach { assertEquals(it, CONFLICT_TEXTS.getValue(it), conflictTexts(it)) }
    }

    @Test
    fun `a conflict this version does not know is something to check, and no known one is`() {
        assertEquals(R.string.plans_conflict_unknown to R.string.unknown_reason_hint, conflictTexts("a_reason_of_a_newer_server"))
        assertFalse(CONFLICT_TEXTS.values.any { (label, hint) -> label == R.string.plans_conflict_unknown || hint == R.string.unknown_reason_hint })
    }

    @Test
    fun `every violation of the contract has words of its own, and one this version does not know says so`() {
        val violations = schemas.getValue("SubstitutionViolation").jsonObject.choices()

        assertEquals(violations, VIOLATION_TEXTS.keys)
        assertEquals(violations.size, VIOLATION_TEXTS.values.toSet().size)
        violations.forEach { assertEquals(it, VIOLATION_TEXTS.getValue(it), violationTextOf(it)) }
        assertEquals(R.string.unknown_reason_hint, violationTextOf("a_reason_of_a_newer_server"))
        assertFalse(R.string.unknown_reason_hint in VIOLATION_TEXTS.values)
    }
}
