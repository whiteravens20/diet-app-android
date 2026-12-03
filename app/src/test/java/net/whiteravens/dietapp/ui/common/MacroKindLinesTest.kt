// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import net.whiteravens.dietapp.domain.MacroKinds
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a macro stands against its target as its kind judges it, as the web application judges it. */
class MacroKindLinesTest {
    @Test
    fun `a least is under it below its target, a most over it above, each to the gram it is shown in, and an aim is never judged`() {
        assertEquals(KindStanding.UNDER, kindStanding(139.4, 140.0, MacroKinds.LEAST))
        assertEquals(KindStanding.IN, kindStanding(139.6, 140.0, MacroKinds.LEAST))
        assertEquals(KindStanding.IN, kindStanding(180.0, 140.0, MacroKinds.LEAST))
        assertEquals(KindStanding.OVER, kindStanding(70.6, 70.0, MacroKinds.MOST))
        assertEquals(KindStanding.IN, kindStanding(70.4, 70.0, MacroKinds.MOST))
        assertEquals(KindStanding.IN, kindStanding(20.0, 70.0, MacroKinds.MOST))
        assertEquals(KindStanding.IN, kindStanding(300.0, 70.0, MacroKinds.AIM))
        assertEquals(KindStanding.IN, kindStanding(10.0, 70.0, MacroKinds.AIM))
    }

    @Test
    fun `a day reads its macros as the profile kept them, aims where it kept none, and carbohydrate by the band where there is one`() {
        val kept = MacroKinds(protein = MacroKinds.LEAST, fat = MacroKinds.MOST, carbs = MacroKinds.MOST)

        assertEquals(kept, kept.ofDay(carbsFloor = null))
        assertEquals(MacroKinds(), (null as MacroKinds?).ofDay(carbsFloor = null))
        assertEquals(kept.copy(carbs = MacroKinds.AIM), kept.ofDay(carbsFloor = 0.0))
        assertEquals(kept.copy(carbs = MacroKinds.AIM), kept.ofDay(carbsFloor = 54.0))
    }
}
