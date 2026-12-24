// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.theme.Motion

/**
 * A screen with its title in one row at the top: the way back before it ([onBack]), what stands before the title
 * ([leading], as the app's mark on its home), and the screen's [actions] after it. The title is the screen's heading
 * and takes as many lines as it needs, so that a long name, a recipe's or a plan's, stands whole beside the arrow at
 * any font; while the name is still being read, the row holds none ([title] blank). What the screen is for ([note])
 * stands behind the row's own "Jak to działa", before the actions, and opens under the title: the screen begins with
 * its own things, and the words stay one press away wherever the screen is scrolled to.
 *
 * Where [pinned], the row stays while what is under it scrolls. Otherwise it goes with what the screen shows as that
 * is read on, and comes back as soon as it is scrolled back, before anything else moves: a long name does not stand over
 * the rest while it is read, and the way back and the actions are one move away. Either has the ground's colour while
 * the screen is at its top, and a container's with a hairline at its edge once something has scrolled up past it, so
 * that the edge shows in the light colours too, whose container is barely a shade off the ground.
 *
 * Opened from a card, the screen grows out of it ([from]) and has the card's name for its title until its own is read.
 *
 * A screen reader says the title once the screen is up, and once its own name is read.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    pinned: Boolean = true,
    note: String? = null,
    from: GrowingCard? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = title.ifBlank { from?.name.orEmpty() }
    // The pinned behaviour only counts how far the content has scrolled. The other moves the row before the content, one
    // way or the other, and settles it whole or gone once the finger is off: the pull that reads a screen anew begins only
    // with the row back.
    val behavior = if (pinned) TopAppBarDefaults.pinnedScrollBehavior() else TopAppBarDefaults.enterAlwaysScrollBehavior()
    val scrolled = behavior.state.contentOffset < -0.5f
    val color by animateColorAsState(
        if (scrolled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background,
        Motion.fold(),
        label = "bar",
    )
    val edge = MaterialTheme.colorScheme.outlineVariant
    val line by animateColorAsState(if (scrolled) edge else edge.copy(alpha = 0f), Motion.fold(), label = "edge")
    // The screens' scaffold keeps the system's bars off already: this one keeps none.
    Scaffold(
        modifier = modifier
            .semantics { if (name.isNotBlank()) paneTitle = name }
            .grows(from, MaterialTheme.colorScheme.background)
            .nestedScroll(remember(behavior) { OnlyByWhatItMoves(behavior) }),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Surface(
                color = color,
                modifier = (if (pinned) Modifier else Modifier.leaving(behavior.state)).drawWithContent {
                    drawContent()
                    val y = size.height - 0.5.dp.toPx()
                    drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                },
            ) {
                Column {
                    // The way back and the buttons stand level with the title's first line, however many lines a long
                    // name takes: a title of one line is in the middle of the row, as it would be anyway.
                    val firstLine = with(LocalDensity.current) { MaterialTheme.typography.titleLarge.lineHeight.toPx().roundToInt() }
                    Row(Modifier.barOf(from).fillMaxWidth().padding(start = if (onBack != null) 4.dp else 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
                        if (onBack != null) {
                            IconButton(onClick = onBack, modifier = Modifier.alignBy { it.measuredHeight / 2 }) {
                                Icon(AppIcons.ArrowBack, contentDescription = stringResource(R.string.common_back))
                            }
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .padding(start = if (onBack != null) 4.dp else 0.dp)
                                .alignBy { if (it.measuredHeight < 2 * firstLine) it.measuredHeight / 2 else firstLine / 2 },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            leading?.invoke()
                            if (name.isNotBlank()) {
                                val style = MaterialTheme.typography.titleLarge
                                Text(name, style = style, modifier = Modifier.nameOf(from, style).title())
                            }
                        }
                        if (note != null) NoteButton(open, Modifier.alignBy { it.measuredHeight / 2 }) { open = it }
                        // A name on its way from its card has the width it will have: the room of the one button that
                        // comes once the screen is read is kept from the first moment.
                        Row(
                            Modifier.widthIn(min = if (from != null) 48.dp else 0.dp).alignBy { it.measuredHeight / 2 },
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                    // Under the title, from where the title begins.
                    if (note != null) {
                        FoldBody(open) {
                            Text(
                                note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = if (onBack != null) 56.dp else 16.dp, end = 16.dp, bottom = 12.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { padding -> Box(Modifier.padding(padding)) { content() } }
}

/**
 * A bar that goes and comes back, taking of a scroll what it moves by: Material's takes the whole of the scroll it moves
 * in. A finger's scrolls are short and lose little by it. A screen reader's, to the next page, comes in one step where the
 * phone's animations are off: the bar went, the list stayed where it was, and the reader took the list for read to its end.
 */
@OptIn(ExperimentalMaterial3Api::class)
private class OnlyByWhatItMoves(private val bar: TopAppBarScrollBehavior) : NestedScrollConnection by bar.nestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val before = bar.state.heightOffset
        bar.nestedScrollConnection.onPreScroll(available, source)
        return Offset(0f, bar.state.heightOffset - before)
    }
}

/**
 * The room around what a screen shows under its bar: at the sides and the end, and [under] more at the end where
 * something stands over the end of a list. None above: the lower half of the bar already stands between the title and
 * the first thing under it.
 */
fun screenPadding(under: Dp = 0.dp) = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp + under)

/**
 * Lays a bar out as tall as [state] leaves it, the rest of it gone above. The whole of its height is how far it can go,
 * whatever its title takes.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.leaving(state: TopAppBarState) = clipToBounds().layout { measurable, constraints ->
    val bar = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val whole = -bar.height.toFloat()
    if (state.heightOffsetLimit != whole) state.heightOffsetLimit = whole
    val left = (bar.height + state.heightOffset).roundToInt().coerceIn(0, bar.height)
    layout(bar.width, left) { bar.place(0, left - bar.height) }
}

/**
 * The bar's "Jak to działa": the sign of what something is about, in the primary colour while what it holds is open, and
 * said to be open or closed as every fold of the application is.
 */
@Composable
private fun NoteButton(open: Boolean, modifier: Modifier, onOpen: (Boolean) -> Unit) {
    IconButton(
        onClick = { onOpen(!open) },
        modifier = modifier.semantics { if (open) collapse { onOpen(false); true } else expand { onOpen(true); true } },
    ) {
        Icon(
            AppIcons.Info,
            contentDescription = stringResource(R.string.common_how_it_works),
            tint = if (open) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
}
