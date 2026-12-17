// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The name of a macronutrient under its figure, in a column of three. At a large font a long name ("Węglowodany")
 * shrinks until each of its words fits the column whole, rather than breaking inside a word, down to half its size,
 * which at the phone's largest font is about its usual size; at the usual size it stays as it is, and a name of several
 * words still breaks between them.
 */
@Composable
fun MacroName(name: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val style = MaterialTheme.typography.labelSmall
    Text(name, style = style, color = color, textAlign = TextAlign.Center, autoSize = remember(style.fontSize) { WholeWords(style.fontSize, style.fontSize * 0.5f) })
}

/**
 * The largest font size from [largest] down to [least], in quarter steps, at which every word of the text fits a line
 * of its own: a text that fits keeps [largest], its lines break only between words, and no word is cut. Words are
 * parted at spaces alone, as the layout parts them: a no-break space holds its words together.
 */
class WholeWords(private val largest: TextUnit, private val least: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val words = text.text.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || !constraints.hasBoundedWidth) return largest
        var size = largest.value
        while (size > least.value) {
            val widest = words.maxOf { word -> performLayout(Constraints(), AnnotatedString(word), size.sp).size.width }
            if (widest <= constraints.maxWidth) return size.sp
            size -= 0.25f
        }
        return least
    }

    override fun equals(other: Any?) = other is WholeWords && other.largest == largest && other.least == least

    override fun hashCode() = 31 * largest.hashCode() + least.hashCode()
}
