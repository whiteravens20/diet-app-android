// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * How a language's spreadsheets read a file of separated values: what stands between two cells, and the sign before
 * the decimals of a number. Where the decimal sign is a comma, cells are parted by a semicolon. The web writes its
 * files by the same rules (`lib/csv.ts`).
 */
data class CsvDialect(val separator: Char, val decimal: Char) {
    companion object {
        /** The dialect of a language: Polish parts by a semicolon and writes a decimal comma, the rest as English. */
        fun of(language: String): CsvDialect = if (language == "pl") CsvDialect(';', ',') else CsvDialect(',', '.')
    }
}

/** A text that a spreadsheet would take for a formula: it begins with a sign that starts one. */
private val STARTS_A_FORMULA = Regex("^[=+\\-@\t\r]")

/** One cell as the file holds it: a number to the hundredth in the dialect's decimals, a text kept a text. */
private fun written(cell: Any?, dialect: CsvDialect): String = when (cell) {
    null -> ""
    is Number -> {
        val value = cell.toDouble()
        if (!value.isFinite()) {
            ""
        } else {
            BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                .let { if (it == "-0") "0" else it }
                .replace('.', dialect.decimal)
        }
    }
    else -> {
        // A file of values is no narrow screen: what reads it next parts words at plain spaces.
        val plain = cell.toString().replace(' ', ' ')
        // A name somebody typed is text, whatever it begins with: with an apostrophe before it a spreadsheet does not work it out.
        val text = if (STARTS_A_FORMULA.containsMatchIn(plain)) "'$plain" else plain
        if (text.contains('"') || text.contains('\r') || text.contains('\n') || text.contains(dialect.separator) || text != text.trim()) {
            "\"" + text.replace("\"", "\"\"") + "\""
        } else {
            text
        }
    }
}

/**
 * A table as a file of separated values that a spreadsheet opens: one line a row, the lines ended as such files end
 * them, the whole preceded by the mark that says it is UTF-8 (without it a spreadsheet reads "ż" as two signs).
 */
fun csvOf(rows: List<List<Any?>>, dialect: CsvDialect): String =
    "\uFEFF" + rows.joinToString(separator = "\r\n", postfix = "\r\n") { row ->
        row.joinToString(dialect.separator.toString()) { written(it, dialect) }
    }
