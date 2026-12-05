// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A file of separated values as a spreadsheet of each language reads it: the rules the web's files keep too. */
class CsvTest {
    private val polish = CsvDialect.of("pl")
    private val english = CsvDialect.of("en")

    private fun lines(text: String) = text.removePrefix("\uFEFF").removeSuffix("\r\n").split("\r\n")

    @Test
    fun aPolishFilePartsBySemicolonsAndWritesDecimalCommasAnEnglishOneByCommasAndPoints() {
        val rows = listOf(listOf("Data", "kcal"), listOf("2026-12-04", 320.5), listOf("2026-12-05", 10.667))

        assertEquals(listOf("Data;kcal", "2026-12-04;320,5", "2026-12-05;10,67"), lines(csvOf(rows, polish)))
        assertEquals(listOf("Data,kcal", "2026-12-04,320.5", "2026-12-05,10.67"), lines(csvOf(rows, english)))
    }

    @Test
    fun theFileSaysItIsUtf8AndEndsEachLineAsSuchFilesDo() {
        val text = csvOf(listOf(listOf("Białko"), listOf(20)), polish)

        assertTrue(text.startsWith("\uFEFF"))
        assertEquals("\uFEFFBiałko\r\n20\r\n", text)
    }

    @Test
    fun aTypedNameThatLooksLikeAFormulaIsKeptAText() {
        val row = listOf("=SUM(A1:A9)", "+1", "-2", "@x", "\tTab")

        assertEquals(listOf("'=SUM(A1:A9)", "'+1", "'-2", "'@x", "'\tTab"), lines(csvOf(listOf(row), polish)).single().split(';'))
    }

    @Test
    fun aCellWithTheSeparatorAQuoteOrALineIsQuotedAndAHeldSpaceWrittenPlain() {
        assertEquals("\"a;b\";\"say \"\"hi\"\"\";\"two\nlines\";1 porcja", lines(csvOf(listOf(listOf("a;b", "say \"hi\"", "two\nlines", "1 porcja")), polish)).joinToString("\r\n"))
        assertEquals("\"a;b,c\"", lines(csvOf(listOf(listOf("a;b,c")), english)).single())
    }

    @Test
    fun nothingIsAnEmptyCellAndAWholeNumberHasNoDecimals() {
        assertEquals("2135;;80,4;0", lines(csvOf(listOf(listOf(2135.0, null, 80.4, -0.001)), polish)).single())
    }
}
