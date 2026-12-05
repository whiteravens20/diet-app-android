// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import net.whiteravens.dietapp.data.remote.CalorieCalculationDto
import net.whiteravens.dietapp.di.AppModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a profile's figures come to, read as the API writes it (packages/shared nutrition.ts, `CalorieCalculation`). */
class CalorieTargetMappingTest {
    private val json = AppModule.json()

    private fun calculation(targetMacros: String) = json.decodeFromString<CalorieCalculationDto>(
        """{"bmr":1850,"maintenance":2580,"weeklyLossTarget":"0.5","requestedDeficit":550,"dailyDeficit":300,""" +
            """"weeklyLossKg":0.27,"dailyTarget":2280,"targetMacros":$targetMacros,"source":"calculated",""" +
            """"safetyFloor":1500,"deficitCapped":false,"safetyFloorApplied":false,"maintenanceUnderFloor":false,""" +
            """"goalHeld":false,"warnings":[]}""",
    ).toDomain()

    @Test
    fun `keeps on low-carb the diet's band, which what the figures come to says`() {
        val target = calculation("""{"protein":171,"fat":126,"carbs":114,"carbsFloor":57}""").targetMacros

        assertEquals(114.0, target.carbs, 0.0)
        assertEquals(57.0, target.carbsFloor!!, 0.0)
    }

    @Test
    fun `has no band where carbohydrate is an aim`() {
        assertNull(calculation("""{"protein":144,"fat":77,"carbs":259,"carbsFloor":null}""").targetMacros.carbsFloor)
    }
}
