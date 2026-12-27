// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import net.whiteravens.dietapp.data.remote.MacrosOffWhyDto
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.MacrosOffCause
import net.whiteravens.dietapp.domain.MacrosOffWhy
import org.junit.Assert.assertEquals
import org.junit.Test

/** Why a day's macros are off, read as the API writes it (packages/shared meal-plan.ts, `MacrosOffWhy`). */
class MacrosOffWhyMappingTest {
    private val json = AppModule.json()

    private fun why(missed: String?) = json.decodeFromString<MacrosOffWhyDto>(
        """{"over":"fat","under":"protein",${missed?.let { "\"missed\":\"$it\"," }.orEmpty()}"causes":[{"kind":"diet"}]}""",
    ).toDomain()

    @Test
    fun `keeps of the two only the one a limit holds against the day, and both where every macro is an aim or the API does not say`() {
        val diet = listOf(MacrosOffCause.Diet)
        assertEquals(MacrosOffWhy(over = "fat", under = null, diet), why("over"))
        assertEquals(MacrosOffWhy(over = null, under = "protein", diet), why("under"))
        assertEquals(MacrosOffWhy(over = "fat", under = "protein", diet), why("both"))
        assertEquals(MacrosOffWhy(over = "fat", under = "protein", diet), why(null))
    }
}
