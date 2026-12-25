// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale
import net.whiteravens.dietapp.ui.common.holdLetters
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import net.whiteravens.dietapp.ui.common.hasLoosenable
import net.whiteravens.dietapp.ui.common.loosenCutRuns
import net.whiteravens.dietapp.ui.common.LETTER

/** A title of a card, of a part of a screen or of a window: a screen reader goes from one to the next. */
fun Modifier.title(): Modifier = semantics { heading() }

/**
 * Has a screen reader say [words] in the place of a text written short for the room it has: nothing cut to a letter, and
 * no sign that is read out as one.
 */
fun Modifier.saidAs(words: String): Modifier = clearAndSetSemantics { text = AnnotatedString(words) }

/** Has a screen reader say in one go what means something only together: a figure and its name, a food and its amount, a step and its number. */
fun Modifier.saidTogether(): Modifier = semantics(mergeDescendants = true) {}

/** Has a screen reader pass over what is for the eye alone: a sign, a bar or a short word whose meaning is said beside it. */
fun Modifier.unsaid(): Modifier = clearAndSetSemantics {}

/**
 * The app's text: Material's, with its words of one letter held to the next in Polish ([holdLetters]), whatever the
 * text is: the app's own words, a name from the data, or a list joined on the screen. Every screen writes through it,
 * and a test of the sources sees that none writes through Material's own. A run of words held together that is longer
 * than a whole line breaks at its places rather than inside a word or a number ([loosenCutRuns]).
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
    /** A size fitted to the room, in place of the style's, where the text must not break inside a word (MacroName). */
    autoSize: TextAutoSize? = null,
) {
    val shown = holdLetters(text, LocalConfiguration.current.locales[0])
    val loose = rememberLoose(shown)
    // Read as laid out only where something may be let go, or the caller asks: a text read so leaves Compose's quicker
    // way of laying out a plain string.
    val loosenable = remember(shown) { hasLoosenable(shown) }
    MaterialText(
        text = loose.value?.text ?: shown,
        modifier = modifier,
        color = color,
        autoSize = autoSize,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = if (loosenable || onTextLayout != null) {
            { laid ->
                if (loosenable) loose.check(shown, laid)
                onTextLayout?.invoke(laid)
            }
        } else {
            null
        },
        style = style,
    )
}

/** [Text] of a text with styles of its parts, held the same way. */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    val shown = held(text, LocalConfiguration.current.locales[0])
    // A text with links or annotations of its own keeps them: it is let go nowhere.
    val loose = rememberLoose(shown.text)
    val plain = !shown.hasLinkAnnotations(0, shown.length) && shown.getStringAnnotations(0, shown.length).isEmpty() &&
        remember(shown.text) { hasLoosenable(shown.text) }
    MaterialText(
        text = loose.value?.takeIf { plain }?.let { AnnotatedString(it.text, shown.spanStyles, shown.paragraphStyles) } ?: shown,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = { laid ->
            if (plain) loose.check(shown.text, laid)
            onTextLayout(laid)
        },
        style = style,
    )
}

/** A text let go at its places up to [level] ([loosenCutRuns]) for the width it was laid out in. */
private class Loosened(val text: String, val width: Int, val level: Int)

/** What a text is let go to, if anything: read anew for each text shown. */
@Composable
private fun rememberLoose(shown: String): MutableState<Loosened?> = remember(shown) { mutableStateOf(null) }

/**
 * Lets the text go at the next of its places (between its words, then at a figure, then between a figure and its unit, and
 * last after a word of one letter) when a line of it, as just laid out, ends inside a word of a run held together, until none does or none is left; a
 * text laid out wider than it was let go for is shown held again and read anew, since a wider line may take the run
 * whole. A narrower line cannot, so the text stays let go: a layout that narrows a text once it is let go (a name
 * beside an amount, which takes the line once its longest word is shorter) would otherwise hold it and let it go
 * again without end.
 */
private fun MutableState<Loosened?>.check(shown: String, laid: TextLayoutResult) {
    val width = laid.layoutInput.constraints.maxWidth
    val now = value
    if (now != null && width > now.width) {
        value = null
        return
    }
    if (laid.lineCount < 2) return
    val text = now?.text ?: shown
    val ends = (0 until laid.lineCount - 1).map { laid.getLineEnd(it) }
    for (level in (now?.level ?: 0) + 1..LETTER) {
        loosenCutRuns(text, ends, level)?.let {
            value = Loosened(it, width, level)
            return
        }
    }
}

/**
 * A text with styles of its parts, held as [holdLetters] holds a plain one. A space becomes a no-break space, one
 * character for one, so every style keeps its place. A text with links or annotations of its own is left as it is:
 * the styles alone can be carried over.
 */
internal fun held(text: AnnotatedString, locale: Locale): AnnotatedString {
    val shown = holdLetters(text.text, locale)
    if (shown == text.text || text.hasLinkAnnotations(0, text.length) || text.getStringAnnotations(0, text.length).isNotEmpty()) {
        return text
    }
    return AnnotatedString(shown, text.spanStyles, text.paragraphStyles)
}
