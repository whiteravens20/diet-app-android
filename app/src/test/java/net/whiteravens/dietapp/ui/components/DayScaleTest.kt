// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayScaleTest {
    private val near = 1e-4f

    /** Where a value of [share] of what a bar is held against stands on the bar: the bar reaches a fifth past it. */
    private fun at(share: Double) = (share / 1.2).toFloat()

    @Test
    fun `the day's bar marks its target at five sixths and its bounds a tenth either side`() {
        val scale = dayScale(0.0, 2300.0)
        assertEquals(0f, scale.fill, near)
        assertEquals(at(1.0), scale.mark!!, near)
        assertEquals(5f / 6f, scale.mark!!, near)
        assertEquals(at(0.9), scale.within!!.start, near)
        assertEquals(at(1.1), scale.within!!.endInclusive, near)
    }

    @Test
    fun `what was eaten fills the bar to where it stands against the target`() {
        assertEquals(at(976.0 / 2298.0), dayScale(976.0, 2298.0).fill, near)
        // The day on its target ends at the mark, and one on the edge of its bounds at the edge of the field.
        assertEquals(dayScale(2300.0, 2300.0).mark!!, dayScale(2300.0, 2300.0).fill, near)
        assertEquals(dayScale(2530.0, 2300.0).within!!.endInclusive, dayScale(2530.0, 2300.0).fill, near)
        assertEquals(dayScale(2070.0, 2300.0).within!!.start, dayScale(2070.0, 2300.0).fill, near)
    }

    @Test
    fun `a day past the scale fills it whole and one of nothing leaves it empty`() {
        assertEquals(1f, dayScale(2900.0, 2300.0).fill, near)
        assertEquals(1f, dayScale(2760.0, 2300.0).fill, near)
        assertEquals(0f, dayScale(-50.0, 2300.0).fill, near)
    }

    @Test
    fun `a day without a target is a bare bar`() {
        assertEquals(Scale(0f, null, null), dayScale(1200.0, 0.0))
        assertEquals(Scale(0f, null, null), dayScale(1200.0, -1.0))
    }

    @Test
    fun `a macro is marked at the figure its words name`() {
        // An aim, a least and a most each name one figure: "z 144 g", "od 144 g", "do 77 g".
        val aim = macroScale(96.0, 144.0, null)
        assertEquals(at(96.0 / 144.0), aim.fill, near)
        assertEquals(5f / 6f, aim.mark!!, near)
        assertNull(aim.within)
        assertEquals(at(13.0 / 77.0), macroScale(13.0, 77.0, null).fill, near)
    }

    @Test
    fun `keto's ceiling is a mark and low-carb's band a field from its floor to its ceiling`() {
        val keto = macroScale(24.0, 29.0, 0.0)
        assertEquals(5f / 6f, keto.mark!!, near)
        assertNull(keto.within)
        val band = macroScale(90.0, 118.0, 59.0)
        assertNull(band.mark)
        assertEquals(at(59.0 / 118.0), band.within!!.start, near)
        assertEquals(5f / 6f, band.within!!.endInclusive, near)
        assertEquals(at(90.0 / 118.0), band.fill, near)
        assertEquals(1f, macroScale(160.0, 118.0, 59.0).fill, near)
    }

    @Test
    fun `a macro without a target is a bare bar`() {
        assertEquals(Scale(0f, null, null), macroScale(30.0, 0.0, null))
        assertEquals(Scale(0f, null, null), macroScale(30.0, 0.0, 10.0))
    }
}
