// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fat beside a band of carbohydrate, as the preview and the dashboard say it. */
class FatRangeTest {
    private val plain: (Int) -> String = { it.toString() }

    @Test
    fun `is a range from the fat at the band's ceiling to the fat at its floor, the dash held to the number after it`() {
        assertEquals("126–⁠152", fatRange(126.0, 152.0, plain))
        assertEquals("127–⁠152", fatRange(126.7, 152.0, plain))
    }

    @Test
    fun `is the fat alone without a band, and where the two are the same in whole grams`() {
        assertEquals("126", fatRange(126.0, null, plain))
        assertEquals("126", fatRange(126.2, 125.9, plain))
    }
}
