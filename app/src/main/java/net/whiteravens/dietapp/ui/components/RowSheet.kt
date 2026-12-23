// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What a row of a list opened from the bottom of the screen, while it is there. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
class RowSheetState internal constructor(internal val sheet: SheetState, private val scope: CoroutineScope, internal val onClosed: () -> Unit) {
    private var closing = false

    /** Does what a button of the sheet is for and lets the sheet go. A second press while it goes does nothing. */
    fun done(action: () -> Unit) {
        if (closing) return
        closing = true
        action()
        scope.launch { sheet.hide() }.invokeOnCompletion { onClosed() }
    }
}

/** The state of a sheet that opens as soon as it is shown; [onClosed] once it is gone, whichever way it was closed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberRowSheetState(onClosed: () -> Unit): RowSheetState {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val closed by rememberUpdatedState(onClosed)
    return remember(sheet, scope) { RowSheetState(sheet, scope) { closed() } }
}

/**
 * What a row of a list opens, from the bottom of the screen: the row's [title] with what is said [under] it, what can be
 * changed of it, and the buttons: what else can be done with the row ([actions]) at the start, and [save] at the end, on a
 * line of its own where they need it. The buttons stay in sight, over the keyboard too, while what is above them scrolls,
 * and the keyboard goes down together with a sheet that a press has closed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RowSheet(
    state: RowSheetState,
    title: String,
    under: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    save: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = state.onClosed, sheetState = state.sheet) {
        DoneWithTheKeyboard(goes = state.sheet.isAnimationRunning && state.sheet.targetValue == SheetValue.Hidden)
        // The sheet has the cards' colour: a small fill on it takes its tone as on a card.
        CompositionLocalProvider(LocalOnCard provides true) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        under?.invoke()
                    }
                    content()
                }
                FlowRow(Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
                    actions()
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { save() }
                }
            }
        }
    }
}

/**
 * Takes the focus from a field once a press lets its sheet go ([goes]): the keyboard would stay over the screen until the
 * sheet is gone. Not under a finger that draws the sheet down: with the keyboard goes the room for it, and a sheet that
 * grows shorter on such a way can stop at its new, lower place instead of going.
 */
@Composable
private fun DoneWithTheKeyboard(goes: Boolean) {
    val focus = LocalFocusManager.current
    LaunchedEffect(goes) { if (goes) focus.clearFocus() }
}

/** What a sheet does with its row besides saving, in words beside an [icon] that stands in line with what is above it. */
@Composable
fun RowAction(icon: ImageVector, label: String, color: Color = MaterialTheme.colorScheme.primary, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
        modifier = Modifier.offset(x = (-12).dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

/**
 * What is open of a list: the one of [items] opened by its [id], as the list has it now, given to [shown]. [items] are null
 * while the list is being read, and what is open waits for them. Once they no longer hold it, it is closed for good, rather
 * than opened again by itself should it come back.
 */
@Composable
fun <T : Any> OpenedOf(id: String?, items: List<T>?, idOf: (T) -> String, onClosed: () -> Unit, shown: @Composable (T) -> Unit) {
    if (id == null || items == null) return
    val item = items.firstOrNull { idOf(it) == id }
    if (item == null) LaunchedEffect(id) { onClosed() } else shown(item)
}
