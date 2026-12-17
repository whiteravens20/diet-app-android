// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LooseRunsTest {
    /** Where a line ends inside [word] of [text], [at] letters into it. */
    private fun cut(text: String, word: String, at: Int): List<Int> = listOf(text.indexOf(word) + at)

    @Test
    fun `a run held together that a line ends inside of breaks between its words instead`() {
        val text = "Od 1 gru · 57%\u00A0ponownego\u00A0użycia\u00A0składników"
        assertEquals("Od 1 gru · 57% ponownego użycia składników", loosenCutRuns(text, cut(text, "składników", 8)))
    }

    @Test
    fun `a line that ends where it may of itself cuts nothing`() {
        val text = "dwa słowa\u00A0razem"
        assertNull(loosenCutRuns(text, listOf(text.indexOf("słowa"))))
        val sign = "2286\u00A0kcal/dzień"
        assertNull(loosenCutRuns(sign, listOf(sign.indexOf("dzień"))))
        assertNull(loosenCutRuns(sign, emptyList()))
    }

    @Test
    fun `a word of one letter stays held to the next`() {
        val text = "chleb\u00A0i\u00A0masło\u00A0razem"
        assertEquals("chleb i\u00A0masło razem", loosenCutRuns(text, cut(text, "razem", 2)))
    }

    @Test
    fun `the parts of a number stay together`() {
        val text = "razem\u00A02\u00A0300\u00A0kcal\u00A0dziennie"
        assertEquals("razem 2\u00A0300 kcal dziennie", loosenCutRuns(text, cut(text, "dziennie", 4)))
    }

    @Test
    fun `a sign stays with the word it stands by`() {
        // A minus with its number.
        val minus = "dzień\u00A0–\u00A034\u00A0kcal\u00A0do\u00A0celu"
        assertEquals("dzień\u00A0–\u00A034 kcal do celu", loosenCutRuns(minus, cut(minus, "celu", 2)))
        // A dot with the word before it, as the app's lines of figures write it: a line may break after it.
        val dot = "Energia\u00A02300\u00A0kcal\u00A0· białko"
        assertEquals("Energia 2300 kcal\u00A0· białko", loosenCutRuns(dot, cut(dot, "kcal", 2)))
    }

    @Test
    fun `only the run that is cut is let go`() {
        val text = "pierwszy\u00A0ciąg drugi\u00A0ciąg\u00A0dłuższy"
        assertEquals("pierwszy\u00A0ciąg drugi ciąg dłuższy", loosenCutRuns(text, cut(text, "dłuższy", 3)))
    }

    @Test
    fun `a single word longer than the line has nothing to let go`() {
        val text = "Niskowęglowodanowa"
        assertNull(loosenCutRuns(text, cut(text, "Niskowęglowodanowa", 10)))
    }
}
