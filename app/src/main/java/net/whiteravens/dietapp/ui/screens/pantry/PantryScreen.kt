// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.pantry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.icu.text.ListFormatter
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.FROZEN_KEEPS_DAYS
import net.whiteravens.dietapp.domain.Freshness
import net.whiteravens.dietapp.domain.MAX_PORTIONS
import net.whiteravens.dietapp.domain.PantryChange
import net.whiteravens.dietapp.domain.PantryRow
import net.whiteravens.dietapp.domain.freshness
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.categoryLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.unitName
import net.whiteravens.dietapp.ui.components.FreezingTips
import net.whiteravens.dietapp.ui.components.GoingRow
import net.whiteravens.dietapp.ui.components.OpenedOf
import net.whiteravens.dietapp.ui.components.OpeningRow
import net.whiteravens.dietapp.ui.components.OpensSign
import net.whiteravens.dietapp.ui.components.ROW_SIDE
import net.whiteravens.dietapp.ui.components.RowAction
import net.whiteravens.dietapp.ui.components.RowSheet
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.SwipedAway
import net.whiteravens.dietapp.ui.components.rememberRowSheetState
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.RemovedBar
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.undoForMillis
import net.whiteravens.dietapp.ui.components.unsaid
import net.whiteravens.dietapp.ui.screens.profiles.ChoiceField
import net.whiteravens.dietapp.ui.screens.profiles.ProfilesViewModel
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.OutlinedField
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import net.whiteravens.dietapp.domain.FarAmount
import net.whiteravens.dietapp.domain.farFromPack
import net.whiteravens.dietapp.ui.common.FarBeyondDialog
import net.whiteravens.dietapp.ui.common.weightLabel
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title

/**
 * What a profile has at home, as the web's page keeps it: something of the catalogue put in, with
 * how much of it and until when, and each row under its category, its amount and day changed or
 * the row taken out. The profiles are [onProfiles]. Beside the shopping list, in a wide window, it
 * has no way back ([onBack] null).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantryScreen(
    onBack: (() -> Unit)?,
    onProfiles: () -> Unit,
    viewModel: PantryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val removed by viewModel.removedLater.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val undoFor = undoForMillis()
    // A row removed is out of sight while it can be taken back, and until the server has its removal; its card goes with
    // the last of its rows.
    val groups = state.groups.filter { (_, rows) -> rows.any { it.id !in hidden } }
    // The row whose sheet is open, by its id.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    // Read again on being shown again: a shopping list ticked in the meantime changes the pantry too.
    WhenShownAgain(viewModel::shownAgain)

    AppScreen(title = stringResource(R.string.pantry_title), onBack = onBack, note = stringResource(R.string.pantry_subhead)) {
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }

                    when {
                        state.loadingProfiles -> item { Skeleton(Modifier.fillMaxWidth().height(160.dp)) }

                        state.profilesError != null -> item {
                            Column {
                                ErrorBanner(errorMessage(state.profilesError!!))
                                Button(onClick = viewModel::loadProfiles, modifier = Modifier.padding(top = 12.dp)) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }

                        state.profiles.isEmpty() -> item {
                            EmptyState(
                                icon = AppIcons.Inventory,
                                title = stringResource(R.string.pantry_no_profile),
                                description = stringResource(R.string.pantry_no_profile_body),
                                cta = { Button(onClick = onProfiles) { Text(stringResource(R.string.pantry_no_profile_cta)) } },
                            )
                        }

                        else -> {
                            // The profiles to choose among, only where there are two or more.
                            if (state.profiles.size > 1) {
                                item {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        state.profiles.forEach { profile ->
                                            ChoiceChip(
                                                selected = profile.id == state.profileId,
                                                onClick = { viewModel.pickProfile(profile.id) },
                                                enabled = !state.busy,
                                                label = { Text(profile.name) },
                                            )
                                        }
                                    }
                                }
                            }
                            // Something put in that did not go in is said in the window it was put in with.
                            state.failed?.takeUnless { (what, _) -> what == PantryViewModel.Failure.ADD && state.addWindow }?.let { (what, error) ->
                                item {
                                    val lead = stringResource(
                                        when (what) {
                                            PantryViewModel.Failure.ADD -> R.string.pantry_err_add
                                            PantryViewModel.Failure.CHANGE -> R.string.pantry_err_change
                                            PantryViewModel.Failure.REMOVE -> R.string.pantry_err_remove
                                            PantryViewModel.Failure.FREEZE -> R.string.pantry_err_freeze
                                        },
                                    )
                                    ErrorBanner("$lead ${errorMessage(error)}", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                }
                            }
                            // The rows first: what is put in is put in in a window over them.
                            item {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = viewModel::openAdd, enabled = state.profileId != null) {
                                        Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.pantry_add))
                                    }
                                    // Beside adding, where the instance clears a pantry at once, while the pantry shows
                                    // anything and the phone has the network the clearing needs.
                                    if (rules?.pantryClear == true && groups.isNotEmpty() && !state.offline && !state.loading) {
                                        OutlinedButton(onClick = viewModel::openClear, enabled = state.profileId != null) {
                                            Icon(AppIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.pantry_clear), color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }

                            when {
                                state.loading -> items(2) { Skeleton(Modifier.fillMaxWidth().height(96.dp)) }

                                state.error != null -> item {
                                    Column {
                                        ErrorBanner(errorMessage(state.error!!))
                                        Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 12.dp)) {
                                            Text(stringResource(R.string.common_retry))
                                        }
                                    }
                                }

                                groups.isEmpty() -> item {
                                    EmptyState(
                                        icon = AppIcons.Inventory,
                                        title = stringResource(R.string.pantry_empty_title),
                                        description = stringResource(R.string.pantry_empty_body),
                                        photo = R.drawable.empty_pantry,
                                    )
                                }

                                else -> items(groups, key = { (category, _) -> "group-$category" }) { (category, rows) -> RowMotion {
                                        AppCard(padding = PaddingValues(top = 12.dp, bottom = 4.dp)) {
                                            Text(
                                                categoryLabel(category),
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 4.dp).title(),
                                            )
                                            val first = rows.firstOrNull { it.id !in hidden }?.id
                                            rows.forEach { row ->
                                                key(row.id) {
                                                    GoingRow(here = row.id !in hidden) {
                                                        if (row.id != first) HorizontalDivider(Modifier.padding(horizontal = ROW_SIDE))
                                                        RowItem(
                                                            row = row,
                                                            number = state.packageNumbers[row.id],
                                                            waiting = row.id in state.waitingRows,
                                                            added = row.id in state.waitingAdditions,
                                                            enabled = !state.busy,
                                                            onOpen = { opened = row.id },
                                                            onRemove = { viewModel.remove(row, undoFor) },
                                                            online = !state.offline,
                                                            onKeep = { viewModel.openKeep(row) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            removed?.let { removal ->
                RemovedBar(removal.row.name, viewModel::keepRemoved, Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
    OpenedOf(opened, state.shownRows.takeUnless { state.loading || state.loadingProfiles }, PantryRow::id, onClosed = { opened = null }) { row ->
        PantryRowSheet(
            row = row,
            number = state.packageNumbers[row.id],
            added = row.id in state.waitingAdditions,
            enabled = !state.busy,
            onChange = { viewModel.change(row, it) },
            onRemove = { viewModel.remove(row, undoFor) },
            onFreeze = { viewModel.openFreeze(row) },
            onClosed = { opened = null },
        )
    }
    if (state.addWindow) AddWindow(state, viewModel)
    if (state.freezing != null) FreezeDialog(state, viewModel)
    state.clearing?.let { clearing ->
        ClearPantryDialog(
            profile = state.profiles.firstOrNull { it.id == state.profileId }?.name.orEmpty(),
            rows = state.shownRows.filter { it.id !in hidden },
            clearing = clearing,
            // A removal or a change still on its way goes first: nothing is cleared until it is through.
            waiting = state.busy || state.pantryWaits || hidden.isNotEmpty(),
            onFreezer = viewModel::clearFreezerToo,
            onClear = viewModel::clear,
            onDismiss = viewModel::closeClear,
        )
    }
    state.keeping?.let { row ->
        StillGoodDialog(
            row = row,
            day = state.keepDay,
            sending = state.keepSending,
            failure = state.keepFailure,
            onDay = viewModel::chooseKeepDay,
            onKeep = viewModel::keep,
            onDismiss = viewModel::closeKeep,
        )
    }
}

/**
 * The window something of the catalogue is put into the pantry in: found by a part of its name, as many of it as there
 * are in a unit it can be kept in, the day it is best eaten before where it has one, and whether it goes into the
 * freezer, in how many portions there. It stays open for the next until it is closed: once something went in, its
 * fields are empty again, the search has the focus, and a line says what went in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWindow(state: PantryViewModel.UiState, viewModel: PantryViewModel) {
    val form = state.form
    val picked = form.picked
    val enabled = !state.adding
    // A food the pantry holds fresh, found again: its row's amount and day stand in the window in the place of the form.
    val inWindow = state.inWindow
    val search = remember { FocusRequester() }
    // An amount far beyond a pack of the food, asked about before it goes in, and the way back to its field.
    var asking by remember { mutableStateOf<FarAmount?>(null) }
    var fixing by remember { mutableStateOf(false) }
    val quantityField = remember { FocusRequester() }
    LaunchedEffect(fixing) {
        if (!fixing) return@LaunchedEffect
        runCatching { quantityField.requestFocus() }
        fixing = false
    }
    // What the typed pieces weigh, said under the fields while they are typed.
    val typedGrams = form.amount?.let { amount -> picked?.gramsPerPiece?.takeIf { form.unit == "piece" }?.let { amount * it } }
    // The search has the focus when the window opens and once something went in: what is put in begins with what it is.
    LaunchedEffect(state.lastAdded) { if (picked == null) runCatching { search.requestFocus() } }
    // A window over the whole screen, as the diary's: the form is long, and an open keyboard leaves room for little of it.
    ScreenDialog(viewModel::closeAdd) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.pantry_add_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).title())
                TextButton(onClick = viewModel::closeAdd) { Text(stringResource(R.string.common_close)) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Read out as it comes: the focus is back in the search by then.
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    state.lastAdded?.let { added ->
                        Text(
                            addedLine(added),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (inWindow != null) {
                    Text(inWindow.name, style = MaterialTheme.typography.bodyLarge)
                    RowEditor(inWindow, inWindow.name, enabled = !state.busy, onSave = { change ->
                        viewModel.change(inWindow, change)
                        viewModel.backToSearch()
                    }) { fields, save ->
                        fields()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                            TextButton(onClick = viewModel::backToSearch) { Text(stringResource(R.string.common_cancel)) }
                            save()
                        }
                    }
                } else {
                    if (picked != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).saidTogether()) {
                                Text(
                                    stringResource(R.string.pantry_ingredient),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(picked.name, style = MaterialTheme.typography.bodyLarge)
                            }
                            TextButton(onClick = viewModel::unpick, enabled = enabled) { Text(stringResource(R.string.pantry_change_pick)) }
                        }
                    } else {
                        OutlinedField(
                            value = form.search,
                            onValueChange = viewModel::search,
                            label = { Text(stringResource(R.string.pantry_ingredient)) },
                            placeholder = { Text(stringResource(R.string.pantry_search_placeholder)) },
                            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                            singleLine = true,
                            enabled = enabled,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().focusRequester(search),
                        )
                        if (form.search.trim().length >= ProfilesViewModel.SEARCH_FROM) {
                            val offered = state.offered
                            if (offered.isNotEmpty()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = Color.Transparent,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column {
                                        offered.forEach { ingredient ->
                                            val held = state.heldFresh(ingredient.id)
                                            // Something put in that waits to be sent is changed once the server has it, as under its row: said, and not opened.
                                            val waits = held != null && held.id in state.waitingAdditions
                                            Column(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = enabled && !waits, role = Role.Button) {
                                                        if (held != null) viewModel.changeInWindow(held) else viewModel.pick(ingredient)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                            ) {
                                                Text(ingredient.name, style = MaterialTheme.typography.bodyMedium)
                                                // The amount alone, as the web says it: what the pieces weigh stands in the row's own line.
                                                held?.let { row ->
                                                    Text(
                                                        stringResource(
                                                            if (waits) R.string.pantry_held_waiting else R.string.pantry_held_fresh,
                                                            amountLabel(row.shown, row.shownUnit),
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (form.searched) {
                                Text(
                                    stringResource(R.string.pickers_no_matches),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AmountField(
                            label = stringResource(R.string.pantry_quantity),
                            value = form.quantity,
                            unit = null,
                            enabled = enabled,
                            onValue = viewModel::typeQuantity,
                            modifier = Modifier.weight(1f).focusRequester(quantityField),
                        )
                        // Only what the ingredient can be kept in: stock in any other unit would count as nothing.
                        ChoiceField(
                            label = stringResource(R.string.pantry_unit),
                            options = picked?.units ?: listOf("g", "ml", "piece"),
                            selected = form.unit,
                            optionLabel = { unit -> unitName(if (unit == "piece") picked?.pieceName ?: unit else unit) },
                            onSelect = viewModel::chooseUnit,
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val amount = form.amount
                    if (typedGrams != null && amount != null && picked != null) {
                        Text(
                            amountLabel(amount, picked.pieceName, typedGrams),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BestBefore(form.bestBefore, enabled, onDay = viewModel::chooseBestBefore)
                    CheckRow(
                        stringResource(R.string.pantry_frozen_box),
                        checked = form.frozen,
                        enabled = enabled,
                        onChange = { viewModel.freezeIt(it, LocalDate.now()) },
                    )
                    if (form.frozen) {
                        PortionsField(
                            value = form.portions,
                            count = form.portionCount,
                            parts = form.parts,
                            amountKnown = form.amount != null,
                            unit = form.unit,
                            shownUnit = if (form.unit == "piece") picked?.pieceName ?: "piece" else form.unit,
                            enabled = enabled,
                            onValue = viewModel::typePortions,
                        )
                    }
                    state.failed?.takeIf { (what, _) -> what == PantryViewModel.Failure.ADD }?.let { (_, error) ->
                        ErrorBanner(
                            "${stringResource(R.string.pantry_err_add)} ${errorMessage(error)}",
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            // The row in the window has its own buttons.
            if (inWindow == null) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(
                        onClick = {
                            val far = form.amount?.let { farFromPack(it, form.unit, picked?.gramsPerPiece, picked?.packPieces) }
                            if (far == null) viewModel.add() else asking = far
                        },
                        enabled = state.canAdd,
                    ) { Text(stringResource(R.string.pantry_add)) }
                }
            }
        }
    }
    asking?.let { far ->
        FarBeyondDialog(
            // A pack's weight is known wherever the question is asked: the food has a weight a piece and a pack.
            text = stringResource(
                R.string.far_beyond_pack,
                amountLabel(far.amount, picked?.pieceName ?: "piece"),
                weightLabel(far.grams),
                weightLabel((picked?.packPieces ?: 0.0) * (picked?.gramsPerPiece ?: 0.0)),
            ),
            onChange = {
                asking = null
                fixing = true
            },
            onSave = {
                asking = null
                viewModel.add()
            },
        )
    }
}

/** What went in last, as the window says it. */
@Composable
private fun addedLine(added: PantryViewModel.Added): String {
    val amount = amountLabel(added.amount, added.unit)
    return when {
        !added.frozen -> stringResource(R.string.pantry_added, added.name, amount)
        added.portions > 1 -> pluralStringResource(R.plurals.pantry_added_portions, added.portions, added.name, amount, added.portions)
        else -> stringResource(R.string.pantry_added_frozen, added.name, amount)
    }
}

/**
 * A row of the pantry: what it is, how much of it there is and until when, and how near that day is. A press opens what
 * can be done with it ([PantryRowSheet]); a swipe takes it out, which who hears the screen has as an action of the row. A
 * package in the freezer is told from the other packages of its food by its [number]. A row with a change [waiting] to be
 * sent says so. What is fresh and past its day is said here to be still good ([onKeep]): with a network ([online]), once
 * the server has the row (not only [added] and waiting), and while nothing else is being changed ([enabled]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RowItem(
    row: PantryRow,
    number: Int?,
    waiting: Boolean,
    added: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    online: Boolean = true,
    onKeep: () -> Unit = {},
) {
    // A package in the freezer has a row of its own beside the fresh one and the other packages: each control says which it is of.
    val name = rowName(row, number)
    val remove = stringResource(R.string.pantry_remove_of, name)
    SwipedAway(onRemove) {
        OpeningRow(
            opens = stringResource(R.string.pantry_change_of, name),
            onOpen = onOpen,
            modifier = Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction(remove) { onRemove(); true })
            },
        ) { RowLines(row, name, waiting, canKeep = enabled && online && !added, onKeep) }
    }
}

/** What a row of the pantry says, and the button of what is fresh and past its day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RowLines(row: PantryRow, name: String, waiting: Boolean, canKeep: Boolean, onKeep: () -> Unit) {
    // The amount goes under the name where the name needs the line, as with a large font.
    NameAndTrail(name = { Text(row.name, style = MaterialTheme.typography.bodyMedium) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(amountLabel(row.shown, row.shownUnit, row.shownGrams), style = MaterialTheme.typography.bodyMedium)
            OpensSign()
        }
    }
    // The day on a line of its own, the width of the row, so that a narrow screen does not break it, after the
    // mark of what is frozen.
    // Fresh stock past its day counts nowhere until it is said to be still good, and says so until it is.
    val pastFresh = !row.frozen && row.bestBefore?.let { freshness(it, LocalDate.now()) } == Freshness.PAST
    if (row.bestBefore != null || row.frozen || row.thawed) {
        val day = row.bestBefore
        val near = when (day?.let { freshness(it, LocalDate.now()) }) {
            Freshness.SOON -> R.string.pantry_expiring_soon
            Freshness.PAST -> R.string.pantry_past_date.takeUnless { pastFresh && row.keptPastDate }
            Freshness.FINE, null -> null
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (row.frozen || row.thawed) {
                FreezerMark(row, Modifier.align(Alignment.CenterVertically))
            }
            if (day != null) {
                Text(
                    stringResource(R.string.pantry_best_before_on, formatDate(day.toString())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            if (near != null) {
                LabelChip(
                    stringResource(near),
                    modifier = Modifier.align(Alignment.CenterVertically),
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (pastFresh && row.keptPastDate) {
                LabelChip(stringResource(R.string.pantry_kept_past_date), modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
    }
    if (pastFresh && !row.keptPastDate) {
        Text(
            stringResource(R.string.pantry_past_date_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        val label = stringResource(R.string.pantry_still_good_label, name)
        OutlinedButton(
            onClick = onKeep,
            enabled = canKeep,
            modifier = Modifier.padding(top = 4.dp).semantics { contentDescription = label },
        ) { Text(stringResource(R.string.pantry_still_good), Modifier.unsaid()) }
    }
    if (waiting) WaitingMark(Modifier.padding(top = 4.dp))
}

/** What a row is called where a control of it is named: its food, frozen, and the number of its package where there are more. */
@Composable
private fun rowName(row: PantryRow, number: Int?): String = when {
    !row.frozen -> row.name
    number != null -> stringResource(R.string.pantry_frozen_package_name, row.name, number)
    else -> stringResource(R.string.pantry_frozen_name, row.name)
}

/** Whether a row's food is in the freezer or was taken out of it. */
@Composable
private fun FreezerMark(row: PantryRow, modifier: Modifier = Modifier) = LabelChip(
    stringResource(if (row.frozen) R.string.pantry_frozen else R.string.pantry_thawed),
    modifier = modifier,
    container = MaterialTheme.colorScheme.secondaryContainer,
    content = MaterialTheme.colorScheme.onSecondaryContainer,
)

/**
 * What a row of the pantry opens: its amount and its day to change, the row to take out and, where it is fresh, to put
 * into the freezer. Something put in that waits to be sent ([added]) can only be taken out until the server has it. While
 * something else of the pantry is being changed (not [enabled]), what is typed waits to be saved.
 */
@Composable
internal fun PantryRowSheet(
    row: PantryRow,
    number: Int?,
    added: Boolean,
    enabled: Boolean,
    onChange: (PantryChange) -> Unit,
    onRemove: () -> Unit,
    onFreeze: () -> Unit,
    onClosed: () -> Unit,
) {
    val sheet = rememberRowSheetState(onClosed)
    val remove = @Composable {
        RowAction(AppIcons.Delete, stringResource(R.string.common_delete), MaterialTheme.colorScheme.error) { sheet.done(onRemove) }
    }
    if (added) {
        RowSheet(sheet, row.name, under = { WaitingMark() }, actions = remove) {
            Text(
                stringResource(R.string.pantry_changed_once_sent),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    RowEditor(row, rowName(row, number), enabled, onSave = { change -> sheet.done { onChange(change) } }) { fields, save ->
        RowSheet(
            sheet,
            row.name,
            under = if (row.frozen || row.thawed) ({ FreezerMark(row) }) else null,
            actions = {
                remove()
                // Food taken out of the freezer is eaten, never frozen again.
                if (!row.frozen && !row.thawed) {
                    RowAction(AppIcons.Snowflake, stringResource(R.string.pantry_freeze), enabled = enabled) { sheet.done(onFreeze) }
                }
            },
            save = save,
        ) { fields() }
    }
}

/**
 * A row's amount, in its own unit, and its day, as they are now until changed, and the button that saves them where they
 * change something, once nothing else of the pantry is being changed ([enabled]): the fields are typed in all the while,
 * as one that stops taking what is typed closes the keyboard. [placed] puts the fields and the button in their window.
 */
@Composable
private fun RowEditor(
    row: PantryRow,
    name: String,
    enabled: Boolean,
    onSave: (PantryChange) -> Unit,
    placed: @Composable (fields: @Composable () -> Unit, save: @Composable () -> Unit) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    // What the row holds now starts the fields again whenever the row changes.
    var typed by rememberSaveable(row.id, row.shown) { mutableStateOf(fieldOf(row.shown, locale)) }
    var day by rememberSaveable(row.id, row.bestBefore) { mutableStateOf(row.bestBefore) }
    val change = PantryViewModel.changeOf(row, typed, day)
    // An amount far beyond a pack of the food, asked about before it is saved, and the way back to its field.
    var asking by remember(row.id) { mutableStateOf<Pair<PantryChange, FarAmount>?>(null) }
    var fixing by remember(row.id) { mutableStateOf(false) }
    val amountField = remember { FocusRequester() }
    LaunchedEffect(fixing) {
        if (!fixing) return@LaunchedEffect
        runCatching { amountField.requestFocus() }
        fixing = false
    }
    // What the typed pieces weigh, said beside the field while they are typed.
    val typedGrams = PantryViewModel.amountOf(typed)?.takeIf { it > 0.0 }?.let { amount ->
        row.gramsPerPiece?.takeIf { row.unit == "piece" }?.let { amount * it }
    }
    placed(
        {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AmountField(
                    label = stringResource(R.string.pantry_quantity),
                    value = typed,
                    unit = row.shownUnit,
                    grams = typedGrams,
                    enabled = true,
                    onValue = { typed = it },
                    description = stringResource(R.string.pantry_quantity_of, name),
                    modifier = Modifier.fillMaxWidth().focusRequester(amountField),
                )
                BestBefore(day, enabled = true, onDay = { day = it })
            }
        },
        {
            Button(
                onClick = {
                    if (change != null) {
                        val far = change.quantity?.let { farFromPack(it, row.unit, row.gramsPerPiece, row.packPieces) }
                        if (far == null) onSave(change) else asking = change to far
                    }
                },
                enabled = enabled && change != null,
            ) { Text(stringResource(R.string.common_save)) }
        },
    )
    asking?.let { (saved, far) ->
        FarBeyondDialog(
            // A pack's weight is known wherever the question is asked: the food has a weight a piece and a pack.
            text = stringResource(
                R.string.far_beyond_pack,
                amountLabel(far.amount, row.shownUnit),
                weightLabel(far.grams),
                weightLabel((row.packPieces ?: 0.0) * (row.gramsPerPiece ?: 0.0)),
            ),
            onChange = {
                asking = null
                fixing = true
            },
            onSave = {
                asking = null
                onSave(saved)
            },
        )
    }
}

/**
 * "Wyczyść spiżarnię": a profile's pantry loses what is fresh and, where the box is ticked, the packages in its freezer.
 * It cannot be taken back, which the window says before, with what the lists and the plans do then. The box is shown
 * only where the freezer holds packages. The window sends the clearing itself, and closes once the pantry has it.
 */
@Composable
internal fun ClearPantryDialog(
    /** The name of the profile whose pantry it is. */
    profile: String,
    /** The rows the screen shows of the pantry: what is fresh, and the packages of the freezer. */
    rows: List<PantryRow>,
    clearing: PantryViewModel.Clearing,
    waiting: Boolean,
    onFreezer: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val packages = rows.count { it.frozen }
    val fresh = rows.size - packages
    // Nothing fresh and the freezer left as it is: there is nothing to clear.
    val nothing = fresh == 0 && !clearing.frozen
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pantry_clear_title, profile)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (fresh == 0) stringResource(R.string.pantry_clear_fresh_none) else pluralStringResource(R.plurals.pantry_clear_fresh, fresh, fresh),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (packages > 0) {
                    CheckRow(
                        label = pluralStringResource(R.plurals.pantry_clear_freezer, packages, packages),
                        checked = clearing.frozen,
                        enabled = !clearing.sending,
                        onChange = onFreezer,
                    )
                }
                Text(
                    stringResource(R.string.pantry_clear_warning) +
                        if (clearing.frozen) " " + stringResource(R.string.pantry_clear_warning_freezer) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                clearing.failure?.let { error ->
                    ErrorBanner(
                        "${stringResource(R.string.pantry_err_clear)} ${errorMessage(error)}",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onClear,
                enabled = !clearing.sending && !waiting && !nothing,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text(stringResource(R.string.pantry_clear_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !clearing.sending) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The window a fresh row goes into the freezer from: whole, or split into portions, each a package of its own dated as
 * the freezer keeps it. Why it could not be put in is said in the window.
 */
@Composable
private fun FreezeDialog(state: PantryViewModel.UiState, viewModel: PantryViewModel) {
    val row = state.freezing ?: return
    val sending = state.changing == row.id
    AlertDialog(
        onDismissRequest = viewModel::closeFreeze,
        title = {
            Column {
                Text(stringResource(R.string.pantry_freeze))
                Text(
                    stringResource(R.string.pantry_freeze_what, row.name, amountLabel(row.shown, row.shownUnit, row.shownGrams)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            // Scrolled where the rules unfolded make it longer than the screen.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    pluralStringResource(R.plurals.pantry_freeze_intro, FROZEN_KEEPS_DAYS, FROZEN_KEEPS_DAYS),
                    style = MaterialTheme.typography.bodyMedium,
                )
                // The size the profile's plans would take it out in, once the server has said it, and the rules.
                FreezingTips(
                    portionLine = state.freezeHint?.let { portion ->
                        val said = state.freezePortion?.unit ?: row.unit
                        // Pieces by the row's own name for them: slices of bread.
                        val unit = if (said == row.unit && row.unit == "piece") row.shownUnit else said
                        stringResource(R.string.freezing_portion_plans, amountLabel(portion.toDouble(), unit))
                    },
                    key = "pantry:${row.id}",
                )
                PortionsField(
                    value = state.freezePortions,
                    count = state.freezeCount,
                    parts = state.freezeParts,
                    amountKnown = true,
                    unit = row.unit,
                    shownUnit = row.shownUnit,
                    enabled = !sending,
                    onValue = viewModel::typeFreezePortions,
                )
                state.freezeFailure?.let { error ->
                    ErrorBanner(
                        "${stringResource(R.string.pantry_err_freeze)} ${errorMessage(error)}",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { viewModel.freeze(LocalDate.now()) }, enabled = !sending && state.freezeParts != null) {
                Text(stringResource(R.string.pantry_freeze))
            }
        },
        dismissButton = { TextButton(onClick = viewModel::closeFreeze) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The "Nadal dobre" window of fresh stock past its day: a new best-before day, or none, after which the stock counts
 * at home again, without a day until its day or amount changes. It needs the network.
 */
@Composable
internal fun StillGoodDialog(
    row: PantryRow,
    day: LocalDate?,
    sending: Boolean,
    failure: Throwable?,
    onDay: (LocalDate?) -> Unit,
    onKeep: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.pantry_still_good_title))
                Text(
                    "${row.name}, ${amountLabel(row.shown, row.shownUnit, row.shownGrams)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.pantry_still_good_intro), style = MaterialTheme.typography.bodyMedium)
                DateField(stringResource(R.string.pantry_still_good_date), day, onPick = onDay, enabled = !sending, onClear = { onDay(null) })
                failure?.let { error ->
                    ErrorBanner(
                        "${stringResource(R.string.pantry_err_still_good)} ${errorMessage(error)}",
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onKeep, enabled = !sending) { Text(stringResource(R.string.pantry_still_good)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * How many packages something goes into the freezer in, typed, and under it what each holds, as the pantry will show
 * each: [parts] of [unit], a piece called [shownUnit]. Under it too why nothing can go so: a number the freezer does not
 * take, or parts of less than one of the unit.
 */
@Composable
private fun PortionsField(
    value: String,
    count: Int?,
    parts: List<Double>?,
    amountKnown: Boolean,
    unit: String,
    shownUnit: String,
    enabled: Boolean,
    onValue: (String) -> Unit,
) {
    val line: Pair<String, Boolean>? = when {
        count == null -> pluralStringResource(R.plurals.pantry_portions_range, MAX_PORTIONS, MAX_PORTIONS) to true
        count < 2 || !amountKnown -> null
        parts == null -> stringResource(R.string.error_code_portions_too_many) to true
        else -> {
            // Pieces to the half, the rest to the gram or millilitre, as each package will stand on the list.
            val shown = parts.map { part -> amountLabel(if (unit == "piece") Math.round(part * 2) / 2.0 else Math.round(part).toDouble(), shownUnit) }
            val locale = LocalConfiguration.current.locales[0]
            (
                if (shown.toSet().size == 1) pluralStringResource(R.plurals.pantry_portions_each, count, count, shown.first())
                else stringResource(R.string.pantry_portions_list, ListFormatter.getInstance(locale).format(shown))
                ) to false
        }
    }
    OutlinedField(
        value = value,
        onValueChange = onValue,
        accept = { typed -> typed.takeIf { it.all(Char::isDigit) && it.length <= 2 } },
        label = { Text(stringResource(R.string.pantry_portions)) },
        supportingText = line?.let { (text, _) -> { Text(text) } },
        isError = line?.second == true,
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * An amount typed, [unit] beside it where it is not chosen next to the field, with what the typed pieces weigh where
 * they have a weight ([grams]); a number under nothing is not taken, an empty field is.
 */
@Composable
private fun AmountField(
    label: String,
    value: String,
    unit: String?,
    enabled: Boolean,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    grams: Double? = null,
    description: String? = null,
) {
    val suffix = unit?.let { named ->
        if (grams == null) unitName(named)
        else stringResource(R.string.amount_with_grams, unitName(named), stringResource(R.string.amount_g, formatNumber(grams, 0)))
    }
    OutlinedField(
        value = value,
        onValueChange = onValue,
        accept = { typedNow -> typedNow.takeIf { it.isBlank() || PantryViewModel.amountOf(it) != null } },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
    )
}

/** The day something is best eaten before, chosen in a calendar, and taken away where there is one. */
@Composable
private fun BestBefore(day: LocalDate?, enabled: Boolean, onDay: (LocalDate?) -> Unit) =
    DateField(stringResource(R.string.pantry_best_before), day, onPick = onDay, enabled = enabled, onClear = { onDay(null) })

/** An amount as a field holds it: the number in the language's own way, without grouping, to the hundredth. */
private fun fieldOf(amount: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(amount)
