// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

/** The space that holds two words together on one line. */
internal const val NO_BREAK = '\u00A0'

// The places a run held together breaks at, in the order they are taken: a place is taken only where the ones before
// it leave a part of the run longer than a line.
/** Between two words. */
internal const val WORDS = 1

/** Between a word and the figure after it ("Dzień: 1850"), after an arrow ("→ 640"), before a word of one letter. */
internal const val FIGURE = 2

/** Between a figure and its unit ("2100 kcal"). */
internal const val UNIT = 3

/** A group of figures this long or shorter fits any line: it is never broken at a figure or its unit. */
private const val SHORT = 8

/**
 * A text whose lines, as laid out, end at [lineEnds] (where each line but the last ends), with a line ending inside a
 * word, or at one of its no-break spaces, because the run of words they hold together is longer than a whole line: the
 * no-break spaces of that run at places of [level] and the ones before it become plain ones, so that it breaks there
 * instead. A run breaks between its words first; a part still longer than a line, a group of figures longer than eight
 * characters, then between a word and its figure ("Dzień: | 1850"), after an arrow ("512 → | 640") or before a word of
 * one letter ("1850 | z 2100"); and only a part longer still between a figure and its unit ("2100 | kcal"). It never
 * breaks inside a number ("2 300"), before a sign ("kcal ·"), after a sign other than an arrow ("– 34"), or after a word
 * of one letter, which keeps the next ([holdLetters]). Null when no line ends so in such a run, or the run holds nothing
 * that may be let go at [level].
 */
fun loosenCutRuns(text: String, lineEnds: List<Int>, level: Int = WORDS): String? {
    val loose = BooleanArray(text.length)
    for (end in lineEnds) {
        if (end <= 0 || end >= text.length) continue
        // A line that ends between two letters or digits ends inside a word, at none of the line's own places to break;
        // one that ends at a no-break space breaks where the text holds. Either happens only to a run longer than a line.
        val inWord = text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
        if (!inWord && text[end - 1] != NO_BREAK && text[end] != NO_BREAK) continue
        var start = end
        while (start > 0 && !breaksAt(text[start - 1])) start--
        var stop = end
        while (stop < text.length && !breaksAt(text[stop])) stop++
        val short = stop - start <= SHORT
        for (at in start until stop) {
            if (text[at] != NO_BREAK) continue
            val place = placeAt(text, at)
            if (place in WORDS..level && (place == WORDS || !short)) loose[at] = true
        }
    }
    if (loose.none { it }) return null
    return String(CharArray(text.length) { if (loose[it]) ' ' else text[it] })
}

/** A place where a line may break of itself: a space of any kind but those that hold. */
private fun breaksAt(sign: Char): Boolean = sign.isWhitespace() && sign != NO_BREAK && sign != '\u202F' && sign != '\u2007'

/**
 * Whether [text] holds a no-break space that [loosenCutRuns] may let go: one between two words, or one at a figure in a
 * group of figures longer than eight characters. Only such a text is read as it is laid out.
 */
fun hasLoosenable(text: String): Boolean {
    var start = 0
    while (start < text.length) {
        var stop = start
        while (stop < text.length && !breaksAt(text[stop])) stop++
        for (at in start until stop) {
            if (text[at] != NO_BREAK) continue
            val place = placeAt(text, at)
            if (place == WORDS || (place != 0 && stop - start > SHORT)) return true
        }
        start = stop + 1
    }
    return false
}

/**
 * Which place the no-break space at [at] is ([WORDS], [FIGURE], [UNIT]), or 0 where the run never breaks: inside a
 * number, before a sign, after a sign other than an arrow, or after a word of one letter.
 */
internal fun placeAt(text: String, at: Int): Int {
    val before = text.getOrNull(at - 1) ?: return 0
    val after = text.getOrNull(at + 1) ?: return 0
    if (ONE_LETTER.matches(wordBefore(text, at))) return 0
    if (after.isLetter()) {
        if (before.isLetter() || before == '%' || before == '.') return WORDS
        if (before.isDigit()) return if (ONE_LETTER.matches(wordFrom(text, at + 1))) FIGURE else UNIT
        return 0
    }
    if (after.isDigit() && (before.isLetter() || before == ':' || before == '.' || before == '→')) return FIGURE
    return 0
}

/** The word of [text] that ends at [at]: from the last space before it, of any kind. */
private fun wordBefore(text: String, at: Int): String =
    text.substring((at - 1 downTo 0).firstOrNull { text[it].isWhitespace() }?.plus(1) ?: 0, at)

/** The word of [text] that starts at [at]: up to the next space, of any kind. */
private fun wordFrom(text: String, at: Int): String =
    text.substring(at, (at until text.length).firstOrNull { text[it].isWhitespace() } ?: text.length)
