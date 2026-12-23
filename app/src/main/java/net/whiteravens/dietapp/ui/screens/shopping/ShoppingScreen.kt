// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.ui.common.formatList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.JointPlan
import net.whiteravens.dietapp.domain.MealPlanSummary
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.domain.ShoppingList
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.categoryLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.formatDates
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.unitName
import net.whiteravens.dietapp.ui.components.menuScroll
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.HowItWorks
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.held
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.OutlinedField
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import net.whiteravens.dietapp.domain.FarAmount
import net.whiteravens.dietapp.ui.common.FarBeyondDialog
import net.whiteravens.dietapp.ui.common.weightLabel
import net.whiteravens.dietapp.ui.components.segmentColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import kotlin.math.roundToLong
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.platform.LocalHapticFeedback
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.toggled

/**
 * The shopping lists of a plan: made for the whole plan or for some of its days, grouped by aisle,
 * ticked off while shopping; a list the plan's menu changed under is made again, and a list is
 * deleted from its menu. What a list could do without leads to the plan at the day it concerns,
 * which [onOpenPlan] opens. An account of two profiles or more has its household lists under them:
 * one list of a plan of each profile for some days, whose part a plan's list says it is.
 */
@Composable
fun ShoppingScreen(
    onOpenPlan: (planId: String, day: String?) -> Unit,
    onTurnAiOn: () -> Unit,
    viewModel: ShoppingViewModel = hiltViewModel(),
    household: HouseholdViewModel = hiltViewModel(),
    countedInGrams: CountedInGramsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val households by household.state.collectAsStateWithLifecycle()
    // Whether the rows counted in pieces that have a weight are typed in grams, one choice for every list.
    val inGrams by countedInGrams.inGrams.collectAsStateWithLifecycle()
    // The household list to delete, while that waits for a yes.
    var deletingHousehold by rememberSaveable { mutableStateOf<String?>(null) }
    val rows = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The household list a plan made together proposes: both plans, for the plan's days, in the household card's form.
    val together = { plan: MealPlanSummary, joint: JointPlan ->
        val first = LocalDate.parse(plan.startDate)
        household.startForm(
            state.profiles,
            from = first,
            to = first.plusDays(plan.durationDays - 1L),
            chosen = state.profiles.associate { profile ->
                profile.id to when (profile.id) {
                    state.selectedProfileId -> plan.id
                    joint.profileId -> joint.planId
                    else -> null
                }
            },
        )
        scope.launch { rows.scrollToKey(HOUSEHOLD_CARD) }
    }
    // Asked for from the plan's own screen: proposed once, as soon as the plan is read.
    LaunchedEffect(state.togetherAsked, state.plan) {
        val plan = state.plan ?: return@LaunchedEffect
        if (!state.togetherAsked) return@LaunchedEffect
        viewModel.togetherProposed()
        plan.joint?.takeIf { state.profiles.size > 1 }?.let { together(plan, it) }
    }
    // A household list made or deleted changed the plans' own lists of its days; a plan's list made or
    // deleted may have taken a household list's part: each side is read again.
    LaunchedEffect(households.changed) { if (households.changed > 0) viewModel.retry() }
    var listsSeen by remember { mutableStateOf<List<String>?>(null) }
    val listIds = state.lists.map { it.id }
    LaunchedEffect(listIds) {
        if (listsSeen != null && listsSeen != listIds) household.load()
        listsSeen = listIds
    }
    // Read again on being shown again: a plan or a list may have been made, changed or deleted in the meantime.
    WhenShownAgain { cameToTheFront ->
        viewModel.shownAgain(cameToTheFront)
        household.load()
    }
    // The window that makes a list for some of the plan's days, while it is open.
    var choosingDays by rememberSaveable { mutableStateOf(false) }
    // The list to delete, while that waits for a yes.
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    // What somebody in a shop is looking for on the list: the entries whose name holds the words. The field opens behind
    // the magnifier of the list's heading, and stays while it holds words: a list is never cut down by a field not shown.
    var find by rememberSaveable { mutableStateOf("") }
    var findOpen by rememberSaveable { mutableStateOf(false) }
    val findShown = findOpen || find.isNotEmpty()
    // The field takes the focus when the magnifier opens it, and not again when the screen is shown anew.
    var focusFind by remember { mutableStateOf(false) }
    // What pressing the packs does, said under "How it works" once that is opened.
    var packsHow by rememberSaveable { mutableStateOf(false) }
    // The list taken out of the app as a text to send; as a table or on paper it is the web application's, opened in the browser.
    val context = LocalContext.current
    val chooser = stringResource(R.string.shopping_share_text)
    val web = rememberWebPages()

    if (state.loading) {
        AppScreen(title = stringResource(R.string.nav_shopping), note = stringResource(R.string.shopping_subtitle)) {
            Column(Modifier.fillMaxSize().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Skeleton(Modifier.height(32.dp).fillMaxWidth(0.5f))
                repeat(3) { Skeleton(Modifier.fillMaxWidth().height(96.dp)) }
            }
        }
        return
    }

    if (state.profiles.isEmpty() && state.readError == null) {
        AppScreen(title = stringResource(R.string.nav_shopping), note = stringResource(R.string.shopping_subtitle)) {
            PullToRead(state.pulled, viewModel::pull) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyState(
                        icon = AppIcons.ShoppingCart,
                        title = stringResource(R.string.shopping_no_profile),
                        description = stringResource(R.string.shopping_no_profile_body),
                    )
                }
            }
        }
        return
    }

    state.plan?.takeIf { choosingDays }?.let { plan ->
        ListDaysDialog(
            plan = plan,
            parts = state.lists.filter { it.household != null },
            onMake = { from, to ->
                choosingDays = false
                viewModel.generate(from, to)
            },
            onDismiss = { choosingDays = false },
        )
    }
    deleting?.let { listId ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(stringResource(R.string.shopping_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleting = null
                        viewModel.delete(listId)
                    },
                ) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    households.opened?.takeIf { it.id == deletingHousehold }?.let { list ->
        AlertDialog(
            onDismissRequest = { deletingHousehold = null },
            text = { Text(stringResource(R.string.household_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingHousehold = null
                        household.delete(list)
                    },
                ) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingHousehold = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    val busy = state.generating || state.deleting
    AppScreen(title = stringResource(R.string.nav_shopping), note = stringResource(R.string.shopping_subtitle)) {
        PullToRead(
            state.pulled,
            {
                viewModel.pull()
                household.load()
            },
        ) {
            LazyColumn(
                state = rows,
                modifier = Modifier.fillMaxSize(),
                contentPadding = screenPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The profiles to choose among, where there is more than one.
                if (state.profiles.size > 1) item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.profiles, key = { it.id }) { profile ->
                            FilterChip(
                                selected = profile.id == state.selectedProfileId,
                                onClick = { viewModel.selectProfile(profile.id) },
                                label = { Text(profile.name) },
                            )
                        }
                    }
                }
                if (state.plans.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.plans, key = { it.id }) { plan ->
                                FilterChip(
                                    selected = plan.id == state.selectedPlanId,
                                    onClick = { viewModel.selectPlan(plan.id) },
                                    label = { Text(pluralStringResource(R.plurals.plans_card_title, plan.durationDays, formatDate(plan.startDate), plan.durationDays)) },
                                )
                            }
                        }
                    }
                }
                // A plan made together buys a shared dish as one pot: its own list takes this person's plate alone.
                state.plan?.let { plan -> plan.joint?.takeIf { state.profiles.size > 1 && state.shown?.household == null }?.let { joint -> plan to joint } }
                    ?.let { (plan, joint) ->
                        item(key = "joint-note") { JointListNote(joint.profileName, enabled = !households.offline) { together(plan, joint) } }
                    }

                // What could not be read is read again on asking; what could not be done is done again by its own control.
                state.readError?.let { error ->
                    item {
                        Column {
                            ErrorBanner(errorMessage(error))
                            Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 12.dp)) {
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }
                state.error?.let { item { ErrorBanner(errorMessage(it)) } }
                if (state.offline) item { OfflineAsOf(state.readAt) }

                when {
                    state.plans.isEmpty() && state.selectedProfileId != null && state.readError == null -> item {
                        EmptyState(
                            icon = AppIcons.ShoppingCart,
                            title = stringResource(R.string.shopping_no_plans),
                            description = stringResource(R.string.shopping_no_plans_body),
                        )
                    }

                    state.listLoading && state.lists.isEmpty() -> items(2) {
                        Skeleton(Modifier.fillMaxWidth().height(120.dp))
                    }

                    state.lists.isEmpty() && state.selectedPlanId != null && state.readError == null -> item {
                        EmptyState(
                            icon = AppIcons.ShoppingCart,
                            title = stringResource(R.string.shopping_no_lists_title),
                            description = stringResource(R.string.shopping_no_lists),
                            cta = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Button(onClick = { viewModel.generate() }, enabled = !busy && !state.offline) {
                                        if (state.generating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        } else {
                                            Text(stringResource(R.string.shopping_make_list))
                                        }
                                    }
                                    TextButton(onClick = { choosingDays = true }, enabled = !busy && !state.offline) {
                                        Text(stringResource(R.string.shopping_generate_title))
                                    }
                                }
                            },
                        )
                    }

                    else -> state.shown?.let { list ->
                        if (state.lists.size > 1) {
                            item(key = "lists") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.lists, key = { it.id }) { other ->
                                        FilterChip(
                                            selected = other.id == list.id,
                                            onClick = { viewModel.selectList(other.id) },
                                            label = { Text(formatDates(other.fromDate, other.toDate)) },
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "list") {
                            val words = listWords(list)
                            ListHeader(
                                list,
                                findShown = findShown,
                                onFind = { open ->
                                    // Closed, it gives the whole list back.
                                    if (!open) find = ""
                                    findOpen = open
                                    focusFind = open
                                },
                                onShare = { shareText(context, words.title, listText(list, words), chooser) },
                                onTableAndPrint = { web.open("shopping-lists") },
                                onDelete = { deleting = list.id }.takeUnless { state.offline || busy },
                            )
                        }
                        if (findShown) {
                            item(key = "find") {
                                val field = remember { FocusRequester() }
                                // Opened by the magnifier to be typed in.
                                LaunchedEffect(focusFind) {
                                    if (focusFind) {
                                        runCatching { field.requestFocus() }
                                        focusFind = false
                                    }
                                }
                                OutlinedField(
                                    value = find,
                                    onValueChange = { find = it },
                                    label = { Text(stringResource(R.string.shopping_find_entry)) },
                                    placeholder = { Text(stringResource(R.string.shopping_find_entry_placeholder)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    modifier = Modifier.fillMaxWidth().focusRequester(field),
                                )
                            }
                        }
                        // A part of a household list says so, with the way to the whole list.
                        list.household?.let { part ->
                            item(key = "household-part") {
                                AppCard {
                                    Text(stringResource(R.string.shopping_part_of, formatList(part.profiles)), style = MaterialTheme.typography.bodyMedium)
                                    TextButton(
                                        onClick = {
                                            household.show(part.id)
                                            scope.launch { rows.scrollToKey(HOUSEHOLD_CARD) }
                                        },
                                    ) { Text(stringResource(R.string.shopping_open_household)) }
                                }
                            }
                        }
                        if (list.stale) {
                            item(key = "stale") {
                                AppCard {
                                    Text(stringResource(R.string.shopping_stale), style = MaterialTheme.typography.bodyMedium)
                                    if (!state.offline) {
                                        Text(
                                            stringResource(R.string.shopping_stale_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                        Button(
                                            onClick = { viewModel.update(list) },
                                            enabled = !busy,
                                            modifier = Modifier.padding(top = 8.dp),
                                        ) { Text(stringResource(R.string.shopping_stale_update)) }
                                    }
                                }
                            }
                        }
                        // Stock the list counts at home that has passed its day since: an updated list counts it no more.
                        if (list.groups.any { group -> group.items.any { it.pastInPantry } }) {
                            item(key = "past-in-pantry") {
                                PastInPantryBanner(
                                    onUpdate = { viewModel.update(list) }.takeIf { !state.offline && !list.stale },
                                    busy = busy,
                                )
                            }
                        }
                        val everyItem = list.groups.flatMap { it.items }
                        if (everyItem.any { it.packsStand }) {
                            item(key = "packs") { HowItWorks(stringResource(R.string.shopping_packs_hint), packsHow) { packsHow = it } }
                        }
                        val wanted = find.trim().lowercase()
                        val groups = if (wanted.isEmpty()) list.groups
                        else list.groups.map { group -> group.copy(items = group.items.filter { wanted in it.name.lowercase() }) }.filter { it.items.isNotEmpty() }
                        if (groups.isEmpty()) {
                            item(key = "none") {
                                Text(stringResource(R.string.shopping_find_entry_none, find.trim()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        groups.forEach { group ->
                            item(key = "header-${group.category}") {
                                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
                                    Text(categoryLabel(group.category), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    // What the whole aisle comes to, whatever part of it is looked for.
                                    val aisle = list.groups.first { it.category == group.category }
                                    Text(
                                        stringResource(R.string.shopping_aisle_energy, formatNumber(aisle.estimatedCalories.roundToInt())),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            item(key = "group-${group.category}") {
                                AppCard {
                                    group.items.forEach { item ->
                                        key(item.id) {
                                            ShoppingItemRow(
                                                item = item,
                                                busy = item.id in state.updating,
                                                // A row is changed without a network as well: the change waits to be sent.
                                                readOnly = busy,
                                                waiting = item.id in state.waitingItems,
                                                onChange = { change -> viewModel.change(item.id, change) },
                                                inGrams = inGrams,
                                                onInGrams = countedInGrams::choose,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        // Asked of the list once its rows are read: what it could do without, and the model's word on it.
                        item(key = "proposals") {
                            ListProposalsPanel(
                                found = state.shownProposals,
                                asking = state.askingProposals,
                                aiOn = state.aiOn,
                                enabled = !state.offline && !busy,
                                listFrom = list.fromDate,
                                onAsk = viewModel::findProposals,
                                onOpenPlanAt = { day -> onOpenPlan(list.planId, day) },
                                onTurnAiOn = onTurnAiOn,
                            )
                        }
                        // A list for some of the plan's days, under the rows: the rows are what the screen is for.
                        if (state.plan != null && !state.offline) {
                            item(key = "generate") {
                                TextButton(onClick = { choosingDays = true }, enabled = !busy) {
                                    Text(stringResource(if (state.generating) R.string.shopping_generating else R.string.shopping_generate_title))
                                }
                            }
                        }
                    }
                }
                // The household lists, under the plan's list: one list from the plans of several profiles, the one opened
                // under them.
                if (state.profiles.size > 1) {
                    item(key = HOUSEHOLD_CARD) { HouseholdCard(households, state.profiles, household) }
                    households.shown?.let { list ->
                        householdList(
                            list,
                            households,
                            onChange = household::change,
                            inGrams = inGrams,
                            onInGrams = countedInGrams::choose,
                            onUpdate = { household.update(list) },
                            onShare = { words -> shareText(context, words.title, householdText(list, words), chooser) },
                            onTableAndPrint = { web.open("shopping-lists") },
                            onDelete = { deletingHousehold = list.id }.takeUnless { households.offline || households.making || households.deleting },
                        )
                    }
                }
            }
        }
    }
}


/**
 * A list's days and how far it is ticked off, on one line with the magnifier that opens the field to look for an entry
 * with, [findShown] while it is open, and what can be done with the list behind one button.
 */
@Composable
private fun ListHeader(
    list: ShoppingList,
    findShown: Boolean,
    onFind: (Boolean) -> Unit,
    onShare: () -> Unit,
    onTableAndPrint: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(formatDates(list.fromDate, list.toDate), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.shopping_summary, formatNumber(list.ticked), formatNumber(list.rows), formatNumber(list.totalEstimatedCalories.roundToInt())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // It opens and closes the field as a fold is opened and closed.
        IconButton(
            onClick = { onFind(!findShown) },
            modifier = Modifier.semantics { if (findShown) collapse { onFind(false); true } else expand { onFind(true); true } },
        ) {
            Icon(AppIcons.Search, contentDescription = stringResource(R.string.shopping_find_entry))
        }
        ListActions(onShare, onTableAndPrint, onDelete)
    }
}

/** What can be done with a list as a whole: sent as a text, as a table or printed in the web application, or deleted. */
@Composable
internal fun ListActions(onShare: () -> Unit, onTableAndPrint: () -> Unit, onDelete: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(AppIcons.MoreVert, contentDescription = stringResource(R.string.shopping_list_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, scrollState = menuScroll(open)) {
            fun pick(action: () -> Unit) {
                open = false
                action()
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.shopping_share_text)) }, onClick = { pick(onShare) })
            DropdownMenuItem(text = { Text(stringResource(R.string.web_table_and_print)) }, onClick = { pick(onTableAndPrint) })
            DropdownMenuItem(text = { Text(stringResource(R.string.common_delete)) }, onClick = { onDelete?.let(::pick) }, enabled = onDelete != null)
        }
    }
}

/**
 * The days of [plan] a list is to be made for, the whole plan to begin with. A first day put after
 * the last moves the last with it, and the other way round.
 */
@Composable
private fun ListDaysDialog(plan: MealPlanSummary, parts: List<ShoppingList>, onMake: (from: String, to: String) -> Unit, onDismiss: () -> Unit) {
    val first = LocalDate.parse(plan.startDate)
    var from by rememberSaveable { mutableStateOf(first.toString()) }
    var to by rememberSaveable { mutableStateOf(first.plusDays(plan.durationDays - 1L).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shopping_generate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField(stringResource(R.string.shopping_from_date), LocalDate.parse(from), onPick = { day ->
                    from = day.toString()
                    if (from > to) to = from
                })
                DateField(stringResource(R.string.shopping_to_date), LocalDate.parse(to), onPick = { day ->
                    to = day.toString()
                    if (to < from) from = to
                })
                parts.firstOrNull { it.meets(from, to) }?.household?.let { part ->
                    Text(
                        stringResource(R.string.shopping_replaces_part, formatList(part.profiles)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onMake(from, to) }) { Text(stringResource(R.string.shopping_generate_button)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The note of a list that counts at home stock past its day nobody said is still good: an updated list counts it no
 * more, and [onUpdate] makes one where the list can be updated here (online, and not stale, whose own note offers it).
 */
@Composable
internal fun PastInPantryBanner(onUpdate: (() -> Unit)?, busy: Boolean) {
    AppCard {
        Text(stringResource(R.string.shopping_past_in_pantry_banner), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.shopping_past_in_pantry_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        onUpdate?.let {
            Button(onClick = it, enabled = !busy, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.shopping_stale_update))
            }
        }
    }
}

/**
 * A row of the list: what is still to be bought of it, ticked with a tap; the packs it takes, taken
 * for bought with a tap; and what is at home and what was bought, told in a part that opens under
 * it. The API keeps one number for everything the user has for a row; the row shows it as its two
 * parts, and sends the part that changed. What is at home starts at what the pantry had when the
 * list was made, and is the user's to correct: a pantry does not know everything in a kitchen. A
 * row whose change waits to be sent says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingItemRow(
    item: ShoppingItem,
    busy: Boolean,
    readOnly: Boolean,
    waiting: Boolean,
    onChange: (RowChange) -> Unit,
    inGrams: Boolean = false,
    onInGrams: (Boolean) -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    // A row counted in pieces that have a weight is typed in grams where the phone was last told so; the API keeps
    // pieces whatever the fields hold.
    val perPiece = item.gramsPerPiece?.takeIf { item.unit == "piece" }
    val grams = perPiece != null && inGrams
    /** What a field shows of [pieces] of the row: whole grams where it is typed in grams. */
    fun shown(pieces: Double, inG: Boolean): String = if (inG && perPiece != null) gramsField(pieces, perPiece) else fieldOf(pieces, locale)
    /** The row's pieces of what a field holds. */
    fun piecesOf(field: String, inG: Boolean): Double {
        val amount = typed(field) ?: 0.0
        return if (inG && perPiece != null) piecesOfGrams(amount, perPiece) else amount
    }
    // What the row keeps when the screen saves it (its card scrolled away, the phone turned) is named by the row, and the
    // fields by the row as the server has it too: a restored state is not checked against what it was begun from, so
    // without the names a card scrolled back after a new list took the old list's fields, and a row changed elsewhere
    // took its own old ones.
    var editing by rememberSaveable(item.id, key = "shopping-editing:${item.id}") { mutableStateOf(false) }
    // The two fields as typed, and the box of a purchase by weight, begun anew whenever the server's row changes.
    val server = listOf(item.atHome, item.purchasedQuantity, item.checked, item.boughtLooseOn)
    // The unit the fields hold now: it follows a change of the choice once the fields are turned into it.
    var typedIn by rememberSaveable(item.id, key = "shopping-typed-in:${item.id}") { mutableStateOf(grams) }
    var home by rememberSaveable(item.id, server, key = "shopping-home:${item.id}:$server") {
        mutableStateOf(shown(item.atHome, typedIn))
    }
    var bought by rememberSaveable(item.id, server, key = "shopping-bought:${item.id}:$server") {
        mutableStateOf(shown(boughtOf(item), typedIn))
    }
    // What the server has is shown in the new unit; a number typed and not saved stays as typed, now in the new unit,
    // for it was typed in the unit that was wrong for it: 250 typed for grams in a row of handfuls stays 250, in grams.
    LaunchedEffect(grams) {
        if (typedIn != grams) {
            if (home == shown(item.atHome, typedIn)) home = shown(item.atHome, grams)
            if (bought == shown(boughtOf(item), typedIn)) bought = shown(boughtOf(item), grams)
            typedIn = grams
        }
    }
    var loose by rememberSaveable(item.id, server, key = "shopping-loose:${item.id}:$server") {
        mutableStateOf(item.boughtLooseOn != null)
    }
    val homeNow = piecesOf(home, typedIn)
    val boughtNow = piecesOf(bought, typedIn)
    // What is left to buy follows the fields while they are typed in.
    val remaining = (item.totalQuantity - homeNow - boughtNow).coerceAtLeast(0.0)
    val pending = rowChange(item, homeNow, boughtNow, loose)
    // A change that would keep an amount far beyond what the row is for, asked about before it goes, with those amounts.
    var asking by remember(item.id) { mutableStateOf<Pair<RowChange, Map<RowField, FarAmount>>?>(null) }
    // The field "Popraw" goes back to, once the question is gone.
    var fixing by remember(item.id) { mutableStateOf<RowField?>(null) }
    val homeFocus = remember { FocusRequester() }
    val boughtFocus = remember { FocusRequester() }
    LaunchedEffect(fixing) {
        val field = fixing ?: return@LaunchedEffect
        runCatching { (if (field == RowField.HOME) homeFocus else boughtFocus).requestFocus() }
        fixing = null
    }
    /** Sends [change], after the question where it would keep an amount far beyond what the row is for; true where it went. */
    fun send(change: RowChange): Boolean {
        val far = farAmounts(item, change, homeNow, boughtNow)
        if (far.isNotEmpty()) {
            asking = change to far
            return false
        }
        onChange(change)
        return true
    }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The tick, and with it what the fields hold that the server does not have yet.
            val haptics = LocalHapticFeedback.current
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = item.checked,
                        enabled = !readOnly && !busy,
                        role = Role.Checkbox,
                        onValueChange = { checked ->
                            haptics.toggled(checked)
                            send(pending.copy(checked = checked))
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (busy) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                } else {
                    Checkbox(checked = item.checked, onCheckedChange = null, enabled = !readOnly, modifier = Modifier.size(48.dp))
                }
                // The amount goes under the name where the name needs the line, as with a large font.
                NameAndTrail(
                    Modifier.weight(1f).padding(start = 4.dp),
                    name = {
                        Column {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            if (homeNow > 0 || boughtNow > 0) {
                                Text(
                                    listOfNotNull(
                                        held("${stringResource(R.string.shopping_at_home)} ${amountLabel(homeNow, item.displayUnit)}").takeIf { homeNow > 0 },
                                        held(
                                            "${stringResource(if (item.boughtLooseOn != null) R.string.shopping_bought_loose else R.string.shopping_bought)} " +
                                                amountLabel(boughtNow, item.displayUnit),
                                        ).takeIf { boughtNow > 0 },
                                    ).joinToString(DOT),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            item.pantryBestBefore?.takeIf { item.atHome > 0 }?.let { day ->
                                LabelChip(stringResource(R.string.shopping_best_before, formatDate(day)), modifier = Modifier.padding(top = 2.dp))
                            }
                            if (item.pastInPantry) {
                                Text(
                                    stringResource(R.string.shopping_past_in_pantry),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            // On a household list, what each profile's plan needs of the row.
                            if (item.shares.isNotEmpty()) {
                                Text(sharesLine(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            // And whose pantry holds what is at home, as a part counting on another's does.
                            if (item.pantries.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.shopping_from_pantries, pantriesLine(item)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            // Fresh meat or fish for a later day: which of its packs to buy later, and from when.
                            laterLines(item).forEach { later ->
                                Text(later, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            // What the freezer keeps of the food that the row does not count: the plan leaves it there.
                            if (item.frozenKept > 0) {
                                Text(
                                    stringResource(R.string.shopping_frozen_kept, amountLabel(item.frozenKept, item.displayUnit, item.gramsOf(item.frozenKept))),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (waiting) WaitingMark(Modifier.padding(top = 2.dp))
                        }
                    },
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(amountLabel(remaining, item.displayUnit, item.gramsOf(remaining)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (homeNow > 0 || boughtNow > 0) {
                            // Of how much, by the number alone: it is in the unit said above it, and "z 3" fits any word counted.
                            Text(
                                stringResource(R.string.shopping_of_total, formatNumber(item.totalQuantity, 2)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { editing = !editing }, enabled = !readOnly) {
                Icon(AppIcons.Edit, contentDescription = stringResource(R.string.shopping_amounts_of, item.name), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The packs are counted by the server from what it knows is at home: while that is typed anew, they are not said.
        val packs = item.packs
        if (packs != null && item.packsStand && !editing) {
            val counted = packsText(packs)
            val said = stringResource(R.string.shopping_buy_packs, counted, item.name)
            AssistChip(
                onClick = { packsBought(item)?.let(onChange) },
                label = { Text(counted) },
                enabled = !readOnly && !busy,
                modifier = Modifier.padding(start = 52.dp).semantics { contentDescription = said },
            )
        }
        if (editing) {
            Column(Modifier.padding(start = 52.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Pieces that have a weight are typed in them or in grams, as the phone was last told.
                if (perPiece != null) {
                    SingleChoiceSegmentedButtonRow {
                        listOf(false, true).forEachIndexed { index, inG ->
                            SegmentedButton(
                                selected = grams == inG,
                                onClick = { onInGrams(inG) },
                                enabled = !readOnly && !busy,
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                                colors = segmentColors(),
                            ) { Text(unitName(if (inG) "g" else item.displayUnit)) }
                        }
                    }
                }
                AmountField(
                    stringResource(R.string.shopping_at_home),
                    home,
                    if (typedIn) "g" else item.displayUnit,
                    besideOf(homeNow, typedIn, perPiece, item.displayUnit),
                    enabled = !readOnly && !busy,
                    modifier = Modifier.focusRequester(homeFocus),
                ) { home = it }
                AmountField(
                    stringResource(R.string.shopping_bought),
                    bought,
                    if (typedIn) "g" else item.displayUnit,
                    besideOf(boughtNow, typedIn, perPiece, item.displayUnit),
                    enabled = !readOnly && !busy,
                    modifier = Modifier.focusRequester(boughtFocus),
                ) { bought = it }
                // Fresh meat or fish sold in packs, bought by weight this time: the plan says what to freeze of it.
                if (item.byWeight) {
                    CheckRow(
                        label = stringResource(R.string.shopping_bought_loose_box),
                        hint = stringResource(R.string.shopping_bought_loose_hint),
                        checked = loose,
                        enabled = !readOnly && !busy,
                    ) { loose = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            home = shown(item.atHome, typedIn)
                            bought = shown(boughtOf(item), typedIn)
                            loose = item.boughtLooseOn != null
                            editing = false
                        },
                    ) { Text(stringResource(R.string.common_cancel)) }
                    Button(
                        onClick = { if (send(pending)) editing = false },
                        enabled = !readOnly && !busy && !pending.isEmpty,
                    ) { Text(stringResource(R.string.common_save)) }
                }
            }
        }
    }
    asking?.let { (change, far) ->
        val need = amountLabel(item.totalQuantity, item.displayUnit, item.gramsOf(item.totalQuantity))
        FarBeyondDialog(
            text = far.values.map { amount ->
                stringResource(R.string.far_beyond_need, amountLabel(amount.amount, item.displayUnit), weightLabel(amount.grams), need)
            }.joinToString(" "),
            // Back to the first field asked about, opened where the tick asked with the row closed.
            onChange = {
                asking = null
                editing = true
                fixing = far.keys.first()
            },
            onSave = {
                asking = null
                onChange(change)
                editing = false
            },
        )
    }
}

/**
 * Beside a field of a row counted in pieces that have a weight: what its [pieces] weigh, "7500 g", or, typed in grams,
 * how many pieces they come to, "≈ 8,3 garści". Nothing for a row of another kind or an empty field.
 */
@Composable
private fun besideOf(pieces: Double, inGrams: Boolean, perPiece: Double?, unit: String): String? = when {
    perPiece == null || pieces <= 0.0 -> null
    inGrams -> "≈ ${amountLabel((pieces * 10).roundToLong() / 10.0, unit)}"
    else -> stringResource(R.string.amount_g, formatNumber(pieces * perPiece, 0))
}

/**
 * A field of a row's amount, in [unit], with [beside] after the unit where there is something to say beside it; a
 * number under nothing is not taken, an empty field is.
 */
@Composable
private fun AmountField(
    label: String,
    value: String,
    unit: String,
    beside: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onValue: (String) -> Unit,
) {
    val named = unitName(unit)
    val suffix = if (beside == null) named else stringResource(R.string.amount_with_grams, named, beside)
    OutlinedField(
        value = value,
        onValueChange = onValue,
        accept = { typedNow -> typedNow.takeIf { it.isBlank() || it.trim().replace(',', '.').toDoubleOrNull()?.let { amount -> amount >= 0 } == true } },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

/** A field's text for an amount: empty for none, the number in the language's own way otherwise, without grouping. */
private fun fieldOf(amount: Double, locale: Locale): String =
    if (amount <= 0.0) "" else NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(amount)

/**
 * What the list of one plan of a plan made together with [name] buys of a dish both eat, one plate of it, and the way to
 * the household list of both plans, which buys the whole pot.
 */
@Composable
internal fun JointListNote(name: String, enabled: Boolean, onHousehold: () -> Unit) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.shopping_joint_note, name), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onHousehold, enabled = enabled) { Text(stringResource(R.string.shopping_joint_household)) }
        }
    }
}

/** The key of the household card among the screen's items, under the plan's list. */
private const val HOUSEHOLD_CARD = "household"

/** How many screens down a list is looked through for an item before it is given up. */
private const val SCREENS_LOOKED_THROUGH = 50

/**
 * Scrolls until the item of [key] is in sight and then to it: a lazy list knows where an item is only once it has laid
 * it out, so it is looked for a screen at a time downwards.
 */
private suspend fun LazyListState.scrollToKey(key: Any) {
    repeat(SCREENS_LOOKED_THROUGH) {
        layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { found ->
            animateScrollToItem(found.index)
            return
        }
        if (!canScrollForward) return
        scrollBy(layoutInfo.viewportSize.height.toFloat())
    }
}
