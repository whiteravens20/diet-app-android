// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.theme.Motion

/** A line that opens to say [what]: how something on the screen works, for whoever asks. */
@Composable
internal fun HowItWorks(what: String, open: Boolean, onOpen: (Boolean) -> Unit) =
    HowItWorks(open, onOpen) { Text(what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

/** A line that opens to show [content], how something on the screen works, for whoever asks: the explanations stand behind it. */
@Composable
internal fun HowItWorks(open: Boolean, onOpen: (Boolean) -> Unit, content: @Composable () -> Unit) =
    Folded(stringResource(R.string.common_how_it_works), open, onOpen, content)

/** A line named [label] that opens to show [content]: what is there for whoever asks stands behind it. */
@Composable
internal fun Folded(label: String, open: Boolean, onOpen: (Boolean) -> Unit, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { onOpen(!open) }
                .semantics { if (open) collapse { onOpen(false); true } else expand { onOpen(true); true } },
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FoldArrow(open, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FoldBody(open, spacing = 2.dp, content = content)
    }
}

/**
 * What a fold holds, shown while [open]: it opens and closes in a short motion rather than jumping. The things it holds
 * stand one under another, [spacing] apart, as in the column the fold is in: the motion's own box would lay them over
 * each other.
 */
@Composable
internal fun FoldBody(open: Boolean, spacing: Dp = 0.dp, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = open,
        enter = expandVertically(Motion.fold()) + fadeIn(Motion.fold()),
        exit = shrinkVertically(Motion.fold()) + fadeOut(Motion.fold()),
    ) { Column(verticalArrangement = Arrangement.spacedBy(spacing)) { content() } }
}

/** The arrow of a fold: down while it is closed, turning up as it opens. */
@Composable
internal fun FoldArrow(open: Boolean, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    val turn by animateFloatAsState(if (open) 180f else 0f, Motion.fold(), label = "fold")
    Icon(AppIcons.KeyboardArrowDown, contentDescription = null, tint = tint, modifier = modifier.rotate(turn))
}

/** A fold's [content] laid out as a column, its items [spacing] apart, shown while [open] in the fold's motion. */
@Composable
internal fun FoldColumn(open: Boolean, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) =
    FoldBody(open) { Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content) }
