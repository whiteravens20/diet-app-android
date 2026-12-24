// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A button of a row, which stands under many others alike: its short word ([label]) for the eye, and for a screen reader
 * what it does and to what ([named]). That is said in the place of the short word, not before it.
 */
@Composable
fun NamedButton(
    label: String,
    named: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Color.Unspecified,
    icon: ImageVector? = null,
) {
    TextButton(onClick = onClick, modifier = modifier.semantics { contentDescription = named }, enabled = enabled) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(18.dp))
        Text(label, Modifier.unsaid(), color = color)
    }
}
