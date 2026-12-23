// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** The number of a day stays on its month's line, and a line may break before the date's other parts. */
class HeldDayTest {
    private val before = Locale.getDefault()

    @After
    fun back() = Locale.setDefault(before)

    @Test
    fun `a date holds the number of its day to its month, in each language`() {
        Locale.setDefault(Locale.UK)
        assertEquals("5\u00A0Jan 2026", formatDate("2026-01-05"))
        assertEquals("5\u00A0Jan", formatDayMonth("2026-01-05"))
        assertEquals("Mon, 5\u00A0Jan", formatDayDate("2026-01-05"))

        Locale.setDefault(Locale.forLanguageTag("pl-PL"))
        assertEquals("5\u00A0sty 2026", formatDate("2026-01-05"))
        assertEquals("5\u00A0sty", formatDayMonth("2026-01-05"))
        assertEquals("pon., 5\u00A0sty", formatDayDate("2026-01-05"))
    }

    @Test
    fun `the days of a span, a moment and a month before its day are held the same way`() {
        assertEquals("29\u00A0gru 2025 – 4\u00A0sty 2026", heldDay("29 gru 2025 – 4 sty 2026"))
        assertEquals("15–21\u00A0Oct 2026", heldDay("15–21 Oct 2026"))
        assertEquals("17\u00A0paź 2026, 10:42", heldDay("17 paź 2026, 10:42"))
        assertEquals("December\u00A02", heldDay("December 2"))
        assertEquals("Dec\u00A029, 2025 – Jan\u00A04, 2026", heldDay("Dec 29, 2025 – Jan 4, 2026"))
        assertEquals("5.\u00A0Jan. 2026", heldDay("5. Jan. 2026"))
        assertEquals("January 2026", heldDay("January 2026"))
    }
}
