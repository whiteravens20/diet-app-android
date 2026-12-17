// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun `a figure keeps the word before it`() {
        val text = "dziś\u00A0średnio\u00A02286"
        assertEquals("dziś średnio\u00A02286", loosenCutRuns(text, cut(text, "średnio", 3)))
    }

    @Test
    fun `a figure keeps its unit and its parts`() {
        val text = "2\u00A0300\u00A0kcal\u00A0dziennie"
        assertEquals("2\u00A0300\u00A0kcal dziennie", loosenCutRuns(text, cut(text, "dziennie", 4)))
        // A figure and its unit alone, too long for a line, have nothing to let go: as every line of figures holds them.
        val alone = "2\u00A0300\u00A0kcal"
        assertNull(loosenCutRuns(alone, cut(alone, "kcal", 2)))
    }

    @Test
    fun `a sign stays with the word it stands by`() {
        // A minus with its number.
        val minus = "dzień\u00A0–\u00A034\u00A0kcal\u00A0do\u00A0celu"
        assertEquals("dzień\u00A0–\u00A034\u00A0kcal do celu", loosenCutRuns(minus, cut(minus, "celu", 2)))
        // A dot with the word before it, as the app's lines of figures write it: a line may break after it.
        val dot = "deficyt\u00A0kaloryczny\u00A0· białko"
        assertEquals("deficyt kaloryczny\u00A0· białko", loosenCutRuns(dot, cut(dot, "kaloryczny", 4)))
    }

    @Test
    fun `only a text with something to let go is read as it is laid out`() {
        // Words of one letter and lines of figures hold nothing that may be let go.
        assertFalse(hasLoosenable("Kasza z\u00A0tofu i\u00A0pieczarkami"))
        assertFalse(hasLoosenable("Zapotrzebowanie 2848\u00A0kcal\u00A0· deficyt 550\u00A0kcal"))
        assertFalse(hasLoosenable("Bez twardych spacji"))
        // A phrase held together does.
        assertTrue(hasLoosenable("57%\u00A0ponownego\u00A0użycia\u00A0składników"))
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
