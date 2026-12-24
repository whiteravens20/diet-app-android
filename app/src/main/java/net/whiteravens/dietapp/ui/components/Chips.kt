// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * One of a few to choose among, exactly one of them [selected]: a profile, a day, a kind. A screen reader says it is an
 * option; Material's own chip is a box to tick, which fits where any number may be chosen.
 */
@Composable
fun ChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = Modifier.semantics { role = Role.RadioButton },
        enabled = enabled,
        leadingIcon = leadingIcon,
    )
}

/** Small rounded pill — meal slots, diet types, "off-diet", "from pantry"… */
@Composable
fun LabelChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = fillApart(),
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(999.dp), color = container) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** Primary-tinted chip (the web's `bg-primary/10 text-primary` accent). */
@Composable
fun AccentChip(text: String, modifier: Modifier = Modifier) {
    LabelChip(
        text,
        modifier,
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
    )
}
