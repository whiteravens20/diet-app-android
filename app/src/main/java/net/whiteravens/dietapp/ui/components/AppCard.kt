// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.ui.theme.LocalEatenColors

/**
 * The web design system's card: `bg-card` surface, 1dp `border`, large radius,
 * whisper of elevation. All screen content sits on these. An [eaten] card says what the day has
 * eaten: tinted apart from the plan's, as the web's `bg-eaten-soft` with its `border-eaten-line`.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    eaten: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val tint = LocalEatenColors.current
    val color = if (eaten) tint.soft else MaterialTheme.colorScheme.surfaceContainer
    val border = BorderStroke(1.dp, if (eaten) tint.line else MaterialTheme.colorScheme.outlineVariant)
    val inner: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(12.dp), content = content)
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
            shadowElevation = 1.dp,
        ) { inner() }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
            shadowElevation = 1.dp,
        ) { inner() }
    }
}
