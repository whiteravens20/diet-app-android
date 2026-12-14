// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.common.thawWords
import net.whiteravens.dietapp.ui.components.Text

/**
 * What a day of the plan says of what comes out of the freezer ([note]), and its answers, as the web's page says them:
 * the packages still to take out with "Wyjęte", "Wybierz paczki" and "Nic nie wyjmuję" ([onThaw]; none where the plan
 * cannot be changed), those taken out, and "Cofnij" ([onUndo]) until the day of the meal; a day of nothing taken out
 * says only that, on the day before.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThawNote(
    note: ThawNoteOf,
    today: String,
    onThaw: ((String, List<Pair<ThawFood, ThawParcel>>?) -> Unit)?,
    onUndo: ((String) -> Unit)?,
) {
    val resources = LocalResources.current
    val day = note.day
    val part = { out: Boolean ->
        day.foods.map { food -> thawPartOf(food, food.parcels.filter { it.out == out }) }.filter { it.parcels.isNotEmpty() }
    }
    val pending = part(false)
    val out = part(true)
    val undo = onUndo?.takeIf { today < day.date }
    var picking by rememberSaveable(day.date) { mutableStateOf(false) }
    val small = MaterialTheme.typography.bodySmall
    if (day.quiet) {
        if (note.tomorrow) {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plans_thaw_quiet), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                undo?.let { TextButton(onClick = { it(day.date) }) { Text(stringResource(R.string.plans_thaw_undo)) } }
            }
        }
        return
    }
    Column(Modifier.padding(top = 4.dp)) {
        if (out.isNotEmpty()) {
            Text(
                stringResource(if (note.tomorrow) R.string.plans_thaw_out else R.string.plans_thaw_out_today, thawWords(resources, out)),
                style = small,
            )
            undo?.let { TextButton(onClick = { it(day.date) }) { Text(stringResource(R.string.plans_thaw_undo)) } }
        }
        if (pending.isNotEmpty()) {
            Text(
                stringResource(if (note.tomorrow) R.string.plans_thaw_tomorrow else R.string.plans_thaw_today, thawWords(resources, pending)),
                style = small,
            )
            onThaw?.let { answer ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { answer(day.date, pending.flatMap { food -> food.parcels.map { food to it } }) }) {
                        Text(stringResource(R.string.notifications_thaw_taken))
                    }
                    OutlinedButton(onClick = { picking = true }) { Text(stringResource(R.string.notifications_thaw_pick)) }
                    OutlinedButton(onClick = { answer(day.date, null) }) { Text(stringResource(R.string.notifications_thaw_none)) }
                }
            }
        }
    }
    if (picking && onThaw != null) {
        ThawPicker(pending, onDismiss = { picking = false }) { taken ->
            picking = false
            onThaw(day.date, taken)
        }
    }
}

/**
 * "Wybierz paczki": the packages a day still takes out of the freezer ([pending]), each with the meal it is for, to
 * tick those taken out; what is saved is what was ticked, and the rest stays frozen for later.
 */
@Composable
private fun ThawPicker(
    pending: List<ThawFood>,
    onDismiss: () -> Unit,
    onSave: (List<Pair<ThawFood, ThawParcel>>) -> Unit,
) {
    val rows = pending.flatMap { food -> food.parcels.map { food to it } }
    var ticked by remember { mutableStateOf(setOf<Int>()) }
    var empty by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plans_thaw_pick_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.plans_thaw_pick_hint), style = MaterialTheme.typography.bodySmall)
                rows.forEachIndexed { at, (food, one) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = at in ticked, role = Role.Checkbox) { on ->
                                empty = false
                                ticked = if (on) ticked + at else ticked - at
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = at in ticked, onCheckedChange = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(stringResource(R.string.plans_thaw_pick_row, food.name, amountLabel(one.amount.toDouble(), food.unit)))
                            one.mealType?.let { meal ->
                                Text(
                                    stringResource(
                                        R.string.plans_thaw_pick_for,
                                        mealTypeLabel(meal),
                                        LocalDate.parse(one.date).dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (empty) {
                    Text(
                        stringResource(R.string.plans_thaw_pick_empty),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val taken = rows.filterIndexed { at, _ -> at in ticked }
                if (taken.isEmpty()) empty = true else onSave(taken)
            }) { Text(stringResource(R.string.plans_thaw_pick_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.plans_thaw_pick_cancel)) } },
    )
}
