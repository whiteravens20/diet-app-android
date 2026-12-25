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
    fun `a word of one letter is let go last, where the long word after it is cut all the same`() {
        val text = "pomidor na grzance z\u00A0pełnoziarnistego chleba"
        val ends = cut(text, "pełnoziarnistego", 14)
        assertNull(loosenCutRuns(text, ends, UNIT))
        assertEquals("pomidor na grzance z pełnoziarnistego chleba", loosenCutRuns(text, ends, LETTER))
        // Only the one before the word that is cut.
        val two = "chleb i\u00A0z\u00A0pełnoziarnistego"
        assertEquals("chleb i\u00A0z pełnoziarnistego", loosenCutRuns(two, cut(two, "pełnoziarnistego", 14), LETTER))
        // A shorter one has its line with the next, and a figure is held as ever.
        val short = "Kasza z\u00A0pieczarkami"
        assertNull(loosenCutRuns(short, cut(short, "pieczarkami", 5), LETTER))
        val figure = "z\u00A02100\u00A0kilokaloriami"
        assertEquals("z\u00A02100 kilokaloriami", loosenCutRuns(figure, cut(figure, "kilokaloriami", 5), LETTER))
    }

    @Test
    fun `a figure keeps the word before it`() {
        val text = "dziś\u00A0średnio\u00A02286"
        assertEquals("dziś średnio\u00A02286", loosenCutRuns(text, cut(text, "średnio", 3)))
    }

    @Test
    fun `a figure keeps its unit and its parts while its part fits a line`() {
        val text = "2\u00A0300\u00A0kcal\u00A0dziennie"
        assertEquals("2\u00A0300\u00A0kcal dziennie", loosenCutRuns(text, cut(text, "dziennie", 4)))
        // A figure and its unit alone, too long for a line, have nothing to let go between words: they part only last,
        // and the figure's own parts never.
        val alone = "2\u00A0300\u00A0kcal"
        assertNull(loosenCutRuns(alone, cut(alone, "kcal", 2)))
        assertNull(loosenCutRuns(alone, cut(alone, "kcal", 2), FIGURE))
        assertEquals("2\u00A0300 kcal", loosenCutRuns(alone, cut(alone, "kcal", 2), UNIT))
    }

    @Test
    fun `a longer group breaks at a figure first, and between a figure and its unit only after that`() {
        val text = "Dzień:\u00A01850\u00A0z\u00A02100\u00A0kcal\u00A0· białko\u00A087\u00A0z\u00A0120\u00A0g"
        val ends = cut(text, "2100", 2)
        // Nothing between words: the cut run is let go at its figures, and the run after it is left held.
        assertNull(loosenCutRuns(text, ends))
        val figures = loosenCutRuns(text, ends, FIGURE)
        assertEquals("Dzień: 1850 z\u00A02100\u00A0kcal\u00A0· białko\u00A087\u00A0z\u00A0120\u00A0g", figures)
        // Its part still cut, at its unit: the figure parts from it then.
        val unit = loosenCutRuns(figures!!, cut(figures, "kcal", 2), UNIT)
        assertEquals("Dzień: 1850 z\u00A02100 kcal\u00A0· białko\u00A087\u00A0z\u00A0120\u00A0g", unit)
    }

    @Test
    fun `a run that a line breaks at one of its no-break spaces is let go as one cut inside a word`() {
        val text = "Dzień:\u00A01850\u00A0z\u00A02100\u00A0kcal\u00A0·"
        val loose = "Dzień: 1850 z\u00A02100\u00A0kcal\u00A0·"
        // The line ends before the space that holds the unit, or after it.
        assertEquals(loose, loosenCutRuns(text, listOf(text.indexOf("\u00A0kcal")), FIGURE))
        assertEquals(loose, loosenCutRuns(text, listOf(text.indexOf("kcal")), FIGURE))
        // A line that ends at a plain space breaks where it may.
        val plain = "Dzień:\u00A01850 białko"
        assertNull(loosenCutRuns(plain, listOf(plain.indexOf("białko")), FIGURE))
    }

    @Test
    fun `a run breaks after an arrow, never before it`() {
        val text = "Posiłek:\u00A0512\u00A0→\u00A0640\u00A0kcal\u00A0·"
        assertEquals("Posiłek: 512\u00A0→ 640\u00A0kcal\u00A0·", loosenCutRuns(text, cut(text, "640", 1), FIGURE))
    }

    @Test
    fun `a group of figures of at most eight characters is never broken`() {
        val short = "550\u00A0kcal"
        assertNull(loosenCutRuns(short, cut(short, "kcal", 2), UNIT))
        val label = "białko\u00A087"
        assertEquals("białko 87", loosenCutRuns(label, cut(label, "białko", 3), FIGURE))
    }

    @Test
    fun `a sign stays with the word it stands by`() {
        // A minus with its number, at every place.
        val minus = "dzień\u00A0–\u00A034\u00A0kcal\u00A0do\u00A0celu"
        assertEquals("dzień\u00A0–\u00A034\u00A0kcal do celu", loosenCutRuns(minus, cut(minus, "celu", 2)))
        assertEquals("dzień\u00A0–\u00A034 kcal do celu", loosenCutRuns(minus, cut(minus, "celu", 2), UNIT))
        // A dot with the word before it, as the app's lines of figures write it: a line may break after it.
        val dot = "deficyt\u00A0kaloryczny\u00A0· białko"
        assertEquals("deficyt kaloryczny\u00A0· białko", loosenCutRuns(dot, cut(dot, "kaloryczny", 4)))
    }

    @Test
    fun `only a text with something to let go is read as it is laid out`() {
        // Words of one letter and short groups of figures hold nothing that may be let go.
        assertFalse(hasLoosenable("Kasza z\u00A0tofu i\u00A0pieczarkami"))
        assertFalse(hasLoosenable("deficyt 550\u00A0kcal · 120\u00A0g\u00A0· Od\u00A018 gru"))
        assertFalse(hasLoosenable("Bez twardych spacji"))
        // A phrase held together does, and so does a group of figures longer than eight characters.
        assertTrue(hasLoosenable("57%\u00A0ponownego\u00A0użycia\u00A0składników"))
        assertTrue(hasLoosenable("Zapotrzebowanie 2848\u00A0kcal\u00A0· deficyt 550\u00A0kcal"))
        // So does a word of one letter before a long one.
        assertTrue(hasLoosenable("pomidor na grzance z\u00A0pełnoziarnistego chleba"))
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
