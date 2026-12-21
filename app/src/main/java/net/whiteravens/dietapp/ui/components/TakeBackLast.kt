// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * Takes back the last entry of a card: [label] and, smaller and in brackets, [which] entry it is, as one run of words.
 * A narrow card, or a large font, wraps the run as a line of text is wrapped; two texts side by side would each keep a
 * column of their own and break inside it.
 */
@Composable
fun TakeBackLast(label: String, which: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(AppIcons.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            buildAnnotatedString {
                append(label)
                append(' ')
                withStyle(MaterialTheme.typography.bodySmall.toSpanStyle()) { append("($which)") }
            },
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}
