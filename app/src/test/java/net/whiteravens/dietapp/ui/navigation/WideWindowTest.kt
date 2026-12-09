// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.navigation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which windows are wide, the tabs in a rail at their side: a tablet held sideways is, a phone held either way is not. */
class WideWindowTest {
    @Test
    fun aTabletHeldSidewaysIsWide() {
        assertTrue(isWide(1280.dp, 800.dp))
        assertTrue(isWide(1280.dp, 900.dp))
    }

    @Test
    fun aWindowIsWideFrom840DpAcross() {
        assertTrue(isWide(840.dp, 900.dp))
        assertFalse(isWide(839.dp, 900.dp))
    }

    @Test
    fun aTabletHeldUprightIsNotWide() {
        assertFalse(isWide(800.dp, 1280.dp))
    }

    @Test
    fun aPhoneHeldSidewaysIsNotWideHoweverWideItIs() {
        // A phone of 1080 by 2400 pixels at 420 dpi, held sideways, and a window just too low.
        assertFalse(isWide(914.dp, 411.dp))
        assertFalse(isWide(1000.dp, 479.dp))
        assertTrue(isWide(1000.dp, 480.dp))
    }

    @Test
    fun aPhoneHeldUprightIsNotWide() {
        assertFalse(isWide(411.dp, 914.dp))
    }
}
