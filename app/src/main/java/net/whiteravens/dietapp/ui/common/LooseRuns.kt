// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

/** The space that holds two words together on one line. */
internal const val NO_BREAK = '\u00A0'

/**
 * A text whose lines, as laid out, end at [lineEnds] (where each line but the last ends), with a line ending inside a
 * word because the run of words its no-break spaces hold together is longer than a whole line: the no-break spaces of
 * that run become plain ones, so that it breaks between its words instead. What else holds stays held: a word of one
 * letter to the next ([holdLetters]), the parts of a number ("2 300"), and a sign to the word it stands by: the dot of
 * a line of figures to the word before it ("kcal ·"), a minus to its number ("– 34"). Null when no line ends inside a
 * word of such a run, or the run holds nothing that may be let go.
 */
fun loosenCutRuns(text: String, lineEnds: List<Int>): String? {
    val loose = BooleanArray(text.length)
    for (end in lineEnds) {
        // A line that ends between two letters or digits ends inside a word, at none of the line's own places to break.
        if (end <= 0 || end >= text.length || !text[end - 1].isLetterOrDigit() || !text[end].isLetterOrDigit()) continue
        var start = end
        while (start > 0 && !breaksAt(text[start - 1])) start--
        var stop = end
        while (stop < text.length && !breaksAt(text[stop])) stop++
        for (at in start until stop) if (text[at] == NO_BREAK && mayLetGo(text, at)) loose[at] = true
    }
    if (loose.none { it }) return null
    return String(CharArray(text.length) { if (loose[it]) ' ' else text[it] })
}

/** A place where a line may break of itself: a space of any kind but those that hold. */
private fun breaksAt(sign: Char): Boolean = sign.isWhitespace() && sign != NO_BREAK && sign != '\u202F' && sign != '\u2007'

/**
 * Whether the no-break space at [at] may become a plain one: it stands between two words, not between the parts of a
 * number, and the word before it is longer than a letter.
 */
private fun mayLetGo(text: String, at: Int): Boolean {
    val before = text.getOrNull(at - 1) ?: return false
    val after = text.getOrNull(at + 1) ?: return false
    // A sign held to the word before it ("kcal ·") or after it ("– 34", "(", a quote) stays with it.
    if (!after.isLetterOrDigit() || !(before.isLetterOrDigit() || before == '%' || before == '.')) return false
    if (before.isDigit() && after.isDigit()) return false
    val word = text.substring((at - 1 downTo 0).firstOrNull { text[it].isWhitespace() }?.plus(1) ?: 0, at)
    return !ONE_LETTER.matches(word)
}
