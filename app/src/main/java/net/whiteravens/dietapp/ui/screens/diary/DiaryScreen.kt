// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.DiaryEntry
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.EatenElsewhere
import net.whiteravens.dietapp.domain.FIRST_DIARY_DAY
import net.whiteravens.dietapp.domain.LAST_DIARY_DAY
import net.whiteravens.dietapp.domain.MOST_DIARY_ENTRIES
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.ProductSource
import net.whiteravens.dietapp.ui.common.CarbsStanding
import net.whiteravens.dietapp.ui.common.KindStanding
import net.whiteravens.dietapp.ui.common.aimOf
import net.whiteravens.dietapp.ui.common.carbsAim
import net.whiteravens.dietapp.ui.common.carbsName
import net.whiteravens.dietapp.ui.common.carbsAgainst
import net.whiteravens.dietapp.ui.common.carbsStanding
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.kindStanding
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.common.noteText
import net.whiteravens.dietapp.ui.common.ofDay
import net.whiteravens.dietapp.ui.components.EatenPantryDialog
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.LabelLegend
import net.whiteravens.dietapp.ui.components.LabelLine
import net.whiteravens.dietapp.ui.components.LabelNotes
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.HowItWorks
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.RemovedBar
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.undoForMillis
import net.whiteravens.dietapp.ui.screens.plans.RebalanceCard
import net.whiteravens.dietapp.ui.screens.products.OwnProductDialog
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.held
import net.whiteravens.dietapp.ui.components.WaterCard
import net.whiteravens.dietapp.ui.components.WeekSummaryCard
import net.whiteravens.dietapp.ui.components.calledWhereCut
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import net.whiteravens.dietapp.ui.screens.plans.DayHistoryDialog
import net.whiteravens.dietapp.domain.EffectList
import net.whiteravens.dietapp.domain.TargetNote
import net.whiteravens.dietapp.ui.screens.profiles.WarningBox
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.domain.DIARY_DAYS_BACK
import net.whiteravens.dietapp.domain.DayKind
import net.whiteravens.dietapp.domain.DaySetting
import net.whiteravens.dietapp.ui.common.Bound
import net.whiteravens.dietapp.ui.common.numberProblem
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.FIGURE_PLACE
import net.whiteravens.dietapp.ui.components.MacroName
import net.whiteravens.dietapp.ui.components.NamedButton
import net.whiteravens.dietapp.ui.components.Reading
import net.whiteravens.dietapp.ui.components.ScaleBar
import net.whiteravens.dietapp.ui.components.dayScale
import net.whiteravens.dietapp.ui.components.macroScale
import net.whiteravens.dietapp.ui.components.saidAs
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.screens.profiles.dayKindLabel
import net.whiteravens.dietapp.ui.theme.LocalEatenColors

/**
 * The diary, as the web's page keeps it: of a profile and a day, what was eaten against the day's
 * target, the meals of the day with what its plan has for them and what was written for them, and
 * another day to copy. Each entry is changed and taken out where it is shown. The profiles are
 * [onProfiles]; the plan that holds the day opens on [onOpenPlan].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    onProfiles: () -> Unit,
    onOpenPlan: (planId: String, day: String) -> Unit,
    /** A meal of the day's plan, opened in its window as the plan shows it. */
    onOpenMeal: (planId: String, day: String, mealId: String) -> Unit = { _, _, _ -> },
    onEditProfile: (profileId: String) -> Unit = {},
    onOpenList: (EffectList) -> Unit = {},
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val removed by viewModel.removedLater.collectAsStateWithLifecycle()
    // Whether the history of the plan's day of the date shown is open ("Historia dnia").
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    val historyPlan = state.day?.plan
    val historyDayId = historyPlan?.dayId
    if (historyOpen && historyPlan != null && historyDayId != null) {
        val today = LocalDate.now().toString()
        DayHistoryDialog(
            planId = historyPlan.id,
            dayId = historyDayId,
            date = state.date.toString(),
            resizes = historyPlan.resizes && state.date.toString() >= today,
            today = today,
            fromDiary = true,
            onOpenOther = { onOpenPlan(historyPlan.id, state.date.toString()) },
            onChanged = viewModel::changedElsewhere,
            onDismiss = { historyOpen = false },
        )
    }
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val undoFor = undoForMillis()
    // Read again on being shown again: a plan's page and a recipe change what a day shows.
    WhenShownAgain(viewModel::shownAgain)

    state.form?.let { form -> AddEntryDialog(form, state.date, state.window, viewModel.window) }
    state.edit?.let { edit -> EditEntryDialog(edit, state, viewModel) }
    // What eating does to the pantry, asked once the server has the entry or the mark; before an entry that took food goes.
    val pantryWindow by viewModel.pantryWindow.collectAsStateWithLifecycle()
    pantryWindow?.let { window ->
        EatenPantryDialog(
            window = window,
            onConfirm = viewModel::confirmPantry,
            onRemoveOnly = viewModel::removeWithoutGivingBack,
            onDismiss = viewModel::closePantry,
        )
    }
    if (state.copyOpen) CopyDay(state, onChoose = viewModel::chooseCopyFrom, onCopy = viewModel::copy, onClose = viewModel::closeCopy)
    if (state.settingOpen) state.day?.let { day -> DaySettingWindow(state, day, onSave = viewModel::saveSetting, onClose = viewModel::closeSetting) }
    // A correction of the product of the entry being changed, which the entry then goes on to.
    state.edit?.found?.takeIf { it.source != ProductSource.OWN }?.let { base ->
        OwnProductDialog(
            product = null,
            code = base.code.orEmpty(),
            from = base,
            onSaved = { saved -> viewModel.moveEditToOwn(saved.product) },
            onDismiss = viewModel::stopCorrecting,
        )
    }
    // A product of one's own being written, and the camera: over the window that adds an entry.
    EntryWindowOverlays(state.window, viewModel.window)

    // The card of a rebalance stands over the end of the list: the list ends that much higher, so
    // that nothing of it stays under the card.
    var cardHeight by remember { mutableIntStateOf(0) }
    val underCard = if (state.rebalance != null) with(LocalDensity.current) { cardHeight.toDp() + 16.dp } else 0.dp
    AppScreen(title = stringResource(R.string.diary_title), onBack = onBack, note = stringResource(R.string.diary_subhead)) {
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                val list = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier.fillMaxSize().goesAlong(list),
                    state = list,
                    contentPadding = screenPadding(underCard),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.offline) item { OfflineAsOf(state.readAt, works = R.string.offline_diary_works) }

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
                                icon = AppIcons.Diary,
                                title = stringResource(R.string.diary_title),
                                description = stringResource(R.string.diary_no_profile),
                                cta = { Button(onClick = onProfiles) { Text(stringResource(R.string.diary_no_profile_cta)) } },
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
                                                label = { Text(profile.name) },
                                            )
                                        }
                                    }
                                }
                            }
                            // Grams that stand whose protein the weight now takes out of bounds: said over the days, as on the dashboard.
                            state.gramsOutside?.let { grams ->
                                item(key = "grams-outside") {
                                    WarningBox {
                                        Text(
                                            noteText(TargetNote.GramsProteinOutside(grams.proteinPerKg, over = grams.proteinOutside == "over")),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                            item(key = "day") {
                                // Copying another day here is a thing done to this day: beside its date.
                                DayPicker(state.date, onPick = viewModel::pickDay, onCopy = viewModel::openCopy.takeIf { !state.ahead && !state.tooOld })
                            }
                            // What the last copy into this day came to, under its date, while the page stays on it.
                            state.copied?.let { copied ->
                                item(key = "copied") {
                                    Text(
                                        if (copied.count == 0) stringResource(R.string.diary_copied_nothing) else pluralStringResource(R.plurals.diary_copied, copied.count, copied.count),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.saidByItself(copied),
                                    )
                                }
                            }
                            state.failed?.let { (what, error) ->
                                item {
                                    val lead = stringResource(
                                        when (what) {
                                            DiaryViewModel.Failure.REMOVE -> R.string.diary_err_remove
                                            DiaryViewModel.Failure.EATEN -> R.string.diary_err_eaten
                                            DiaryViewModel.Failure.REBALANCE -> R.string.diary_err_rebalance
                                            DiaryViewModel.Failure.COPY -> R.string.diary_err_copy
                                        },
                                    )
                                    ErrorBanner("$lead ${errorMessage(error)}")
                                }
                            }
                            when {
                                state.loading -> item { Skeleton(Modifier.fillMaxWidth().height(220.dp)) }

                                state.error != null -> item {
                                    Column {
                                        ErrorBanner(errorMessage(state.error!!))
                                        Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 12.dp)) {
                                            Text(stringResource(R.string.common_retry))
                                        }
                                    }
                                }

                                else -> day(state, viewModel, onOpenPlan, onOpenMeal, onEditProfile, hidden, onHistory = { historyOpen = true }) {
                                    viewModel.remove(it, undoFor)
                                }
                            }
                        }
                    }
                }
            }
            if (state.rebalance != null || state.effects != null) {
                RebalanceCard(
                    rebalance = state.rebalance,
                    day = state.rebalancedDay,
                    notice = null,
                    busy = state.changing,
                    onUndo = viewModel::undoRebalance,
                    onRest = viewModel::spread,
                    onDismiss = viewModel::dismissRebalance,
                    effects = state.effects,
                    onOpenList = onOpenList,
                    onShowDay = { date -> state.rebalancedPlan?.let { onOpenPlan(it, date) } },
                    onHistory = { historyOpen = true }.takeIf { state.day?.plan?.dayId != null },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).onSizeChanged { cardHeight = it.height },
                )
            }
            removed?.let { removal ->
                RemovedBar(removal.entry.name, viewModel::keepRemoved, Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
}

/** A day: what was eaten, how something is added or why it is not, its meals, and another day to copy. */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.day(
    state: DiaryViewModel.UiState,
    viewModel: DiaryViewModel,
    onOpenPlan: (planId: String, day: String) -> Unit,
    onOpenMeal: (planId: String, day: String, mealId: String) -> Unit,
    onEditProfile: (profileId: String) -> Unit,
    hidden: Set<Any>,
    onHistory: () -> Unit,
    onRemove: (DiaryEntry) -> Unit,
) {
    item(key = "summary") {
        val day = state.day
        val rules by viewModel.rules.collectAsStateWithLifecycle()
        if (day != null) {
            // A day no plan holds, from a year back on, takes a kind or a target of its own where the instance names the week.
            val settable = rules?.weekKinds == true && !day.targetFromPlan && state.date >= state.today.minusDays(DIARY_DAYS_BACK)
            DaySummary(
                state,
                day,
                onResize = viewModel::resize,
                onOpenPlan = onOpenPlan,
                onHistory = onHistory,
                onSettings = if (settable) viewModel::openSetting else null,
            )
        } else if (state.offline) {
            // Without a network, a day not read on this phone before: what is written waits, and is said to.
            AppCard {
                Text(
                    stringResource(R.string.diary_not_on_the_phone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    item(key = "add") {
        val rules by viewModel.rules.collectAsStateWithLifecycle()
        when {
            state.ahead -> Note(stringResource(R.string.diary_ahead_note))
            state.tooOld -> Note(stringResource(R.string.diary_too_old_note))
            state.full -> Note(stringResource(R.string.diary_full_note, formatNumber(MOST_DIARY_ENTRIES)))
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::openWindowNow) {
                    Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.diary_add_title))
                }
                // The camera, as on the dashboard: where the instance offers products, and a network can look one up.
                if (rules?.productsOffered == true && !state.offline) {
                    OutlinedButton(onClick = viewModel::scanNow) {
                        Icon(AppIcons.Barcode, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.diary_product_scan))
                    }
                }
            }
        }
    }
    if (state.day != null && state.slots.isEmpty() && !state.ahead && !state.tooOld) {
        item(key = "empty") {
            EmptyState(icon = AppIcons.Diary, title = stringResource(R.string.diary_empty_title), description = stringResource(R.string.diary_empty_text))
        }
    }
    items(state.slots, key = { "meal-$it" }) { slot -> RowMotion {
            MealSection(
                slot = slot,
                meals = state.planMeals.filter { it.slot == slot },
                // What another plan of the profile had eaten at this time of the day counts as eaten too, and opens in its plan.
                others = state.day?.otherPlans.orEmpty().filter { it.meal.slot == slot },
                onOpenOther = { other -> onOpenMeal(other.planId, state.date.toString(), other.meal.id) },
                // An entry removed is not shown while it can be taken back, nor until the server has its removal.
                entries = state.entries.filter { it.slot == slot && it.id !in hidden },
                state = state,
                onAdd = { viewModel.openWindow(slot) },
                onEaten = viewModel::setEaten,
                // A meal of the plan opens in its window, as the plan shows it; one of one's own still waiting to be sent is
                // not on the server's plan yet.
                onOpen = state.day?.plan?.id?.let { planId -> { meal: DiaryPlanMeal -> onOpenMeal(planId, state.date.toString(), meal.id) } },
                onEdit = viewModel::openEdit,
                onRemove = onRemove,
            )
        }
    }
    // The day's water, after what was eaten, where the diary takes entries for it: not a day still to come, nor one
    // over a year back.
    val profileId = state.profileId
    val tracksWater = state.profiles.firstOrNull { it.id == profileId }?.waterTracking != false
    if (profileId != null && tracksWater && !state.ahead && !state.tooOld) {
        item(key = "water") { WaterCard(profileId = profileId, day = state.date, onOpenProfile = { onEditProfile(profileId) }) }
    }
    // The profile's weeks in sum, from the one before today back a week at a time, folded to one line; read again when
    // the day shown changes.
    if (profileId != null) {
        item(key = "week") { WeekSummaryCard(profileId = profileId, weeks = true, changed = state.day, folded = true) }
        // The diary of a span as files for a spreadsheet, folded at first.
        item(key = "files") { DiaryFilesCard(profileId = profileId, viewModel = viewModel) }
    }
}

/** What the day's name and its buttons ask of a line at the phone's usual size of text: with the copy, and without. */
private val DAY_LINE_WITH_COPY = 320.dp
private val DAY_LINE = 200.dp

/** The day shown, the days on either side of it, and today. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayPicker(date: LocalDate, onPick: (LocalDate) -> Unit, onCopy: (() -> Unit)?) {
    val today = LocalDate.now()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onPick(date.minusDays(1)) }, enabled = date > FIRST_DIARY_DAY) {
                Icon(AppIcons.KeyboardArrowLeft, contentDescription = stringResource(R.string.diary_previous_day))
            }
            DateField(
                label = stringResource(R.string.diary_day_label),
                day = date,
                onPick = onPick,
                modifier = Modifier.weight(1f),
                years = FIRST_DIARY_DAY.year..LAST_DIARY_DAY.year,
            )
            IconButton(onClick = { onPick(date.plusDays(1)) }, enabled = date < LAST_DIARY_DAY) {
                Icon(AppIcons.KeyboardArrowRight, contentDescription = stringResource(R.string.diary_next_day))
            }
        }
        val name: @Composable (Modifier) -> Unit = { modifier ->
            Text(formatDayDate(date.toString()), style = MaterialTheme.typography.titleSmall, modifier = modifier.padding(start = 12.dp).title().saidAsItChanges(date))
        }
        val buttons: @Composable () -> Unit = {
            onCopy?.let { copy -> TextButton(onClick = copy) { Text(stringResource(R.string.diary_copy_title)) } }
            TextButton(onClick = { onPick(today) }, enabled = date != today) { Text(stringResource(R.string.diary_today)) }
        }
        // The day's name beside its buttons where both fit at the font's size; at a larger font the buttons stand under it.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= (if (onCopy != null) DAY_LINE_WITH_COPY else DAY_LINE) * LocalDensity.current.fontScale) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    name(Modifier.weight(1f))
                    buttons()
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    name(Modifier)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { buttons() }
                }
            }
        }
    }
}

/** What was eaten against the day's target, whose target it is, and where the plan's day stands with the diary counted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySummary(
    state: DiaryViewModel.UiState,
    day: DiaryDay,
    onResize: () -> Unit,
    onOpenPlan: (planId: String, day: String) -> Unit,
    /** Opens the history of the plan's day ("Historia dnia"). */
    onHistory: () -> Unit,
    /** Opens "Ustawienia dnia", for a day no plan holds; null for any other. */
    onSettings: (() -> Unit)? = null,
) {
    val plan = day.plan
    // Where nothing is written, the plan's day stands as its own meals put it.
    val written = day.entries.isNotEmpty()
    // A meal from a recipe that is not eaten yet is all a rebalance moves, where the server says that would move one.
    val resizable = plan?.resizes == true && plan.meals.any { !it.eaten && it.recipeId != null }
    // A card as every card: what the day has eaten is told by its colour on the bar and the figures (DayFigures).
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.diary_eaten_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            DayFigures(day, state.leftOut)
            if (plan != null) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                if (!plan.skipped) {
                    val kcal = formatNumber(abs(plan.calorieDelta).roundToInt())
                    when (plan.offTarget) {
                        null -> Note(stringResource(if (written) R.string.diary_plan_on_target else R.string.diary_plan_on_target_plain))
                        else -> {
                            val over = plan.offTarget == "over"
                            LabelChip(
                                stringResource(if (over) R.string.diary_plan_over else R.string.diary_plan_under),
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Note(
                                stringResource(
                                    when {
                                        over && written -> R.string.diary_plan_over_note
                                        over -> R.string.diary_plan_over_plain
                                        written -> R.string.diary_plan_under_note
                                        else -> R.string.diary_plan_under_plain
                                    },
                                    kcal,
                                ),
                            )
                            when {
                                state.date < state.today -> Note(stringResource(R.string.diary_plan_past_note))
                                // What resizing does is said beside the button, before it is pressed.
                                resizable -> {
                                    OutlinedButton(onClick = onResize, enabled = !state.changing && !state.offline) { Text(stringResource(R.string.diary_rebalance)) }
                                    Note(stringResource(R.string.diary_rebalance_note))
                                }
                            }
                        }
                    }
                }
                // A press that changes nothing says so, or it looks as if it had not been heard.
                state.resizeLeft?.let { left ->
                    Text(
                        when {
                            left == 0.0 -> stringResource(R.string.plans_resize_nothing)
                            left > 0 -> stringResource(R.string.plans_rebalance_left_over, formatNumber(left.roundToInt()))
                            else -> stringResource(R.string.plans_rebalance_left_under, formatNumber(abs(left).roundToInt()))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.saidByItself(left),
                    )
                }
                FlowRow {
                    TextButton(onClick = { onOpenPlan(plan.id, day.date) }) { Text(stringResource(R.string.diary_open_plan)) }
                    if (plan.dayId != null) TextButton(onClick = onHistory) { Text(stringResource(R.string.plans_history_link)) }
                }
            }
            if (onSettings != null) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                shapedBy(day)?.let { Note(it) }
                OutlinedButton(onClick = onSettings, enabled = !state.offline) { Text(stringResource(R.string.diary_day_setting_open)) }
            }
            // Where the target comes from, what the bar's field, ≈ and the marks of the label mean: once, under the figures they explain.
            var explained by rememberSaveable { mutableStateOf(false) }
            HowItWorks(open = explained, onOpen = { explained = it }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Note(
                        stringResource(
                            when {
                                plan?.skipped == true -> R.string.diary_target_from_skipped
                                day.targetFromPlan -> R.string.diary_target_from_plan
                                else -> R.string.diary_target_from_profile
                            },
                        ),
                    )
                    // What the field around the bar's mark is: the week's "on target".
                    if (day.target.calories > 0) Note(stringResource(R.string.diary_scale_note))
                    if (day.estimated) Note(stringResource(R.string.diary_estimated_note))
                    if (day.eatenAlcohol != null) Note(stringResource(R.string.diary_alcohol_note))
                    day.eatenLabel?.let { LabelLegend(it) }
                }
            }
        }
    }
}

/**
 * What was eaten of a day against its target: the energy in figures and as a bar, with the alcohol it holds (where
 * [alcoholLine]: the diary's alone), each macronutrient as a figure against what the day aims at, on low-carb and
 * keto carbohydrate against the diet's band, the label's line (where [labelLine]; the dashboard leaves it to the
 * diary) and the limits it crosses, which hold the day's own figures, and how many changes that wait to be sent the
 * figures leave out.
 */
@Composable
internal fun DayFigures(day: DiaryDay, leftOut: Int, labelLine: Boolean = true, alcoholLine: Boolean = true) {
    val share = if (day.target.calories > 0) (day.eaten.calories / day.target.calories).coerceIn(0.0, 1.0).toFloat() else 0f
    // What was eaten is told by its colour, apart from the plan: the figures of what was eaten and the bars.
    val tint = LocalEatenColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val eaten = formatNumber(day.eaten.calories.roundToInt()).let { if (day.estimated) "≈ $it" else it }
        // The figures and their bar are read out as one: what was eaten of what, and the share it comes to.
        Column(Modifier.saidTogether(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Read as a scale reads: the figure of what was eaten large and in its colour, the words as the language puts
            // them a step down, wherever they place it.
            Reading(
                stringResource(R.string.diary_eaten_line, FIGURE_PLACE, formatNumber(day.target.calories.roundToInt())),
                figure = eaten,
                figureColor = tint.color,
                wordsColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The line above in a bar, as a kitchen scale draws it: the mark of the target, its bounds around it (the week's
            // "on target"), and a fifth past it, so that a day over them shows as one.
            ScaleBar(dayScale(day.eaten.calories, day.target.calories), fill = tint.color, line = tint.line, thick = true, progress = share)
        }
        // What of the day's energy is alcohol, from the labels that give it: in none of its macronutrients.
        if (alcoholLine) {
            day.eatenAlcohol?.let { alcohol ->
                Text(
                    stringResource(R.string.diary_eaten_alcohol, plainNumber(alcohol.grams), formatNumber(alcohol.calories.roundToInt())),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Each macro by its kind, as the profile kept it on the day; carbohydrate by the diet's band where there is one.
            val kinds = day.kinds.ofDay(day.target.carbsFloor)
            // A least under it warns only once the day is over: today and later it may still be eaten.
            val past = runCatching { LocalDate.parse(day.date) < LocalDate.now() }.getOrDefault(false)
            listOf(
                Triple(R.string.diary_protein, day.eaten.protein, aimOf(day.eaten.protein, day.target.protein, kinds.protein)),
                Triple(R.string.diary_fat, day.eaten.fat, aimOf(day.eaten.fat, day.target.fat, kinds.fat)),
                // Against a diet's band, the carbohydrate it counts: less its fibre on keto and low-carb, named so.
                Triple(
                    R.string.diary_carbs,
                    day.eatenCountedCarbs ?: day.eaten.carbs,
                    carbsAim(day.eaten.carbs, day.eatenCountedCarbs, day.target.carbs, day.target.carbsFloor, kinds.carbs),
                ),
            ).forEach { (name, grams, aim) ->
                // Over its band, or over a most, the day stays over: said in the colour of a warning, as its kcal over the
                // target are. Under a band the day goes on; under a least it warns once the day is over. The figure shown
                // is the one held against the band.
                val kind = when (name) {
                    R.string.diary_protein -> kinds.protein
                    R.string.diary_fat -> kinds.fat
                    else -> kinds.carbs
                }
                val target = when (name) {
                    R.string.diary_protein -> day.target.protein
                    R.string.diary_fat -> day.target.fat
                    else -> day.target.carbs
                }
                val over = (name == R.string.diary_carbs && day.target.carbsFloor != null &&
                    carbsStanding(grams, day.target.carbs, day.target.carbsFloor) == CarbsStanding.OVER) ||
                    kindStanding(grams, target, kind) == KindStanding.OVER ||
                    (past && kindStanding(grams, target, kind) == KindStanding.UNDER)
                val named = if (name == R.string.diary_carbs) carbsName(name, lessFibre = day.eatenCountedCarbs != null) else stringResource(name)
                val figure = "${formatNumber(grams.roundToInt())}\u00A0${stringResource(R.string.unit_g)}"
                // Read as one: its name, what was eaten of it and what the day aims at.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$named, $figure, $aim" },
                ) {
                    Text(figure, style = MaterialTheme.typography.titleMedium, color = tint.color)
                    // A mark where the words below name a figure, a diet's band as a field: in the warning's colour where
                    // they are, by the same standing, so that the bar and the words cannot differ.
                    ScaleBar(
                        macroScale(grams, target, day.target.carbsFloor.takeIf { name == R.string.diary_carbs }),
                        fill = if (over) MaterialTheme.colorScheme.tertiary else tint.color,
                        line = tint.line,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                    MacroName(named)
                    Text(
                        aim,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (over) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (labelLine) day.eatenLabel?.let { LabelLine(it) }
        LabelNotes(day.labelNotes)
        if (leftOut > 0) Note(pluralStringResource(R.plurals.diary_sum_leaves_out, leftOut, leftOut))
    }
}

/** A meal of the day: what its plan has for it, and what was written for it. */
@Composable
private fun MealSection(
    slot: String,
    meals: List<DiaryPlanMeal>,
    others: List<EatenElsewhere>,
    onOpenOther: (EatenElsewhere) -> Unit,
    entries: List<DiaryEntry>,
    state: DiaryViewModel.UiState,
    onAdd: () -> Unit,
    onEaten: (DiaryPlanMeal) -> Unit,
    onOpen: ((DiaryPlanMeal) -> Unit)?,
    onEdit: (DiaryEntry) -> Unit,
    onRemove: (DiaryEntry) -> Unit,
) {
    val name = mealTypeLabel(slot)
    // The meal's share of the day's target, where the profile shows the shares: what was eaten against it, "≈" where an
    // entry's figures are an estimate, as the day says it.
    val share = state.day?.meals?.firstOrNull { it.mealType == slot }?.target
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
                if (share != null) {
                    val eaten = entries.sumOf { it.calories ?: 0.0 } + others.sumOf { it.meal.calories ?: 0.0 }
                    val said = (if (entries.any { it.estimated }) "\u2248 " else "") + formatNumber(eaten.roundToInt().toDouble())
                    Text(
                        stringResource(R.string.diary_meal_share, said, share),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.canAdd) {
                NamedButton(stringResource(R.string.diary_add), stringResource(R.string.diary_add_to, name), onClick = onAdd)
            }
        }
        // A meal of the profile with nothing in it yet is its name and its button alone.
        if (meals.isNotEmpty() || others.isNotEmpty() || entries.isNotEmpty()) AppCard {
            meals.forEachIndexed { index, meal ->
                if (index > 0) HorizontalDivider()
                PlanMealRow(
                    meal,
                    waiting = meal.id in state.waitingMeals,
                    enabled = !state.changing && !state.ahead && meal.id !in state.waitingOwnMeals,
                    onEaten = { onEaten(meal) },
                    onOpen = onOpen?.takeIf { meal.id !in state.waitingOwnMeals }?.let { open -> { open(meal) } },
                )
            }
            others.forEachIndexed { index, other ->
                if (index > 0 || meals.isNotEmpty()) HorizontalDivider()
                OtherPlanMealRow(other.meal, onOpen = { onOpenOther(other) })
            }
            entries.forEachIndexed { index, entry ->
                if (index > 0 || meals.isNotEmpty() || others.isNotEmpty()) HorizontalDivider()
                EntryRow(
                    entry,
                    waiting = entry.id in state.waitingEntries,
                    added = entry.id in state.waitingAdditions,
                    enabled = !state.changing,
                    onEdit = { onEdit(entry) },
                    onRemove = { onRemove(entry) },
                )
            }
        }
    }
}

/** A meal of the plan: its name, that it is the plan's, what it comes to, and whether it was eaten; a press on it opens it. */
@Composable
private fun PlanMealRow(meal: DiaryPlanMeal, waiting: Boolean, enabled: Boolean, onEaten: () -> Unit, onOpen: (() -> Unit)?) {
    val eaten = stringResource(R.string.diary_eaten_of, meal.name)
    val opens = stringResource(R.string.diary_open_meal)
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // A press on what it is opens it as the plan shows it: its amounts, its steps, its label.
        Column(Modifier.weight(1f).then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = opens, onClick = onOpen).calledWhereCut(meal.name) else Modifier)) {
            // Green where it opens, as the app's text buttons and the web's names are.
            Text(meal.name, style = MaterialTheme.typography.bodyMedium, color = if (onOpen != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
            // A portion of a shared pot is the plan's, which a split by weight comes only near; its words hold its figure
            // to its unit themselves, and the rest of them may break as words do.
            val kcal = meal.calories?.let {
                if (meal.fromPot) stringResource(R.string.diary_meal_kcal_from_pot, formatNumber(it.roundToInt()))
                else held(stringResource(R.string.diary_meal_kcal, formatNumber(it.roundToInt())))
            }
            Note(listOfNotNull(stringResource(R.string.diary_from_plan), kcal).joinToString(DOT))
            // What was put on this person's plate beside the dish: counted in its figures above.
            meal.topping?.let { Note(stringResource(R.string.diary_meal_topping, it.name, amountLabel(it.quantity, it.unit, it.grams))) }
            if (waiting) WaitingMark(Modifier.padding(top = 4.dp))
        }
        val tint = LocalEatenColors.current
        Checkbox(
            checked = meal.eaten,
            onCheckedChange = { onEaten() },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = eaten },
            colors = CheckboxDefaults.colors(checkedColor = tint.color, checkmarkColor = tint.soft),
        )
    }
}

/** A meal eaten from another plan of the profile: its name, that it is another plan's, and what it comes to; a press on it opens it in its plan. */
@Composable
internal fun OtherPlanMealRow(meal: DiaryPlanMeal, onOpen: () -> Unit) {
    val opens = stringResource(R.string.diary_open_meal)
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = opens, onClick = onOpen).calledWhereCut(meal.name).padding(vertical = 4.dp)) {
        Text(meal.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        val kcal = meal.calories?.let {
            if (meal.fromPot) stringResource(R.string.diary_meal_kcal_from_pot, formatNumber(it.roundToInt()))
            else held(stringResource(R.string.diary_meal_kcal, formatNumber(it.roundToInt())))
        }
        Note(listOfNotNull(stringResource(R.string.diary_from_other_plan), kcal).joinToString(DOT))
        meal.topping?.let { Note(stringResource(R.string.diary_meal_topping, it.name, amountLabel(it.quantity, it.unit, it.grams))) }
    }
}

/**
 * An entry: what it is of, how much of it there was and what it comes to, each said where it is known
 * while it waits to be sent, and the ways to change it and take it out. One [added] and waiting is
 * changed once the server has it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryRow(entry: DiaryEntry, waiting: Boolean, added: Boolean, enabled: Boolean, onEdit: () -> Unit, onRemove: () -> Unit) {
    // Read as a whole before its buttons, which stand beside its name.
    Column(Modifier.padding(vertical = 4.dp).semantics { isTraversalGroup = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            val muted = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            val after = Modifier.semantics { traversalIndex = 1f }
            IconButton(onClick = onEdit, modifier = after, enabled = enabled && !added, colors = muted) {
                Icon(AppIcons.Edit, contentDescription = stringResource(R.string.diary_edit_label, entry.name))
            }
            IconButton(onClick = onRemove, modifier = after, enabled = enabled, colors = muted) {
                Icon(AppIcons.Delete, contentDescription = stringResource(R.string.diary_remove_label, entry.name))
            }
        }
        // The figures on a line of their own, the width of the row, so that a narrow screen does not break them.
        Note(entryLine(entry), Modifier.saidAs(entryLine(entry, inFull = true)))
        if (entry.kind == "product") {
            Note(
                stringResource(
                    when (entry.productSource) {
                        ProductSource.OWN -> R.string.diary_entry_source_own
                        ProductSource.INSTANCE -> R.string.diary_entry_source_instance
                        else -> R.string.diary_entry_source
                    },
                ),
            )
        }
        if (waiting || entry.estimated) {
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.estimated) LabelChip("≈ ${stringResource(R.string.diary_estimated)}")
                if (waiting) WaitingMark()
            }
        }
    }
}

/** How much of an entry there was and what it comes to: what is known of it, its macronutrients by a letter each, or [inFull]. */
@Composable
internal fun entryLine(entry: DiaryEntry, inFull: Boolean = false): String {
    val amount = entry.amount?.let { amountLabel(it.shown, it.shownUnit) } ?: servingsLabel(entry.servings ?: 1.0)
    val kcal = entry.calories?.let { stringResource(R.string.diary_meal_kcal, formatNumber(it.roundToInt())) }
    return listOfNotNull(held(amount), kcal?.let(::held), entry.macros?.let { entryMacros(it, inFull) }).joinToString(DOT)
}

/** What was eaten of each macronutrient, named by its letter as the line has room for, or [inFull] as it is read out. */
@Composable
internal fun entryMacros(macros: Macros, inFull: Boolean = false): String {
    val grams = listOf(macros.protein, macros.fat, macros.carbs).map { formatNumber(it.roundToInt()) }
    if (!inFull) return stringResource(R.string.diary_entry_macros, grams[0], grams[1], grams[2])
    val names = listOf(stringResource(R.string.macros_protein), stringResource(R.string.macros_fat), stringResource(R.string.macros_carbs))
    return names.zip(grams).joinToString(DOT) { (name, of) -> "$name $of\u00A0g" }
}

/** Servings as a person reads them: whole ones counted in the language's own forms, a part of one to the hundredth. */
@Composable
internal fun servingsLabel(servings: Double): String {
    val rounded = (servings * 100).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) {
        pluralStringResource(R.plurals.diary_servings, rounded.toInt(), rounded.toInt())
    } else {
        stringResource(R.string.diary_servings_part, formatNumber(rounded, fractionDigits = 2))
    }
}

/** What shapes the target of a day no plan holds: its own target, or a kind of its own or of its weekday in the week; null for a usual day. */
@Composable
private fun shapedBy(day: DiaryDay): String? {
    val kind = day.setting?.dayType ?: day.weekKind
    return when {
        day.setting?.calorieTarget != null -> stringResource(R.string.diary_day_setting_own_line)
        kind == DayKind.TRAINING -> stringResource(R.string.plans_settings_line_training)
        kind == DayKind.REST -> stringResource(R.string.plans_settings_line_rest)
        day.setting?.dayType == DayKind.NORMAL && day.weekKind != DayKind.NORMAL -> stringResource(R.string.diary_day_setting_normal_line)
        else -> null
    }
}

/** The choices of "Ustawienia dnia" besides the kinds: the kind of the weekday in the week, and a target of the day's own. */
private const val AS_THE_WEEK = "week"
private const val OWN_TARGET = "own"

/**
 * "Ustawienia dnia" of a day no plan holds: the kind of its weekday in the profile's week, a kind of its own or a
 * calorie target of its own, for that date alone. The other days of the week keep their targets, which the window says.
 */
@Composable
private fun DaySettingWindow(state: DiaryViewModel.UiState, day: DiaryDay, onSave: (DaySetting?) -> Unit, onClose: () -> Unit) {
    var choice by rememberSaveable {
        mutableStateOf(day.setting?.let { if (it.calorieTarget != null) OWN_TARGET else it.dayType } ?: AS_THE_WEEK)
    }
    var target by rememberSaveable { mutableStateOf(day.setting?.calorieTarget?.toString().orEmpty()) }
    val typed = target.trim().toIntOrNull()
    // The API says the least this body may type: a refusal of the target is said under its field.
    val refused = (state.settingError as? ApiException)?.fieldRefusals?.get("calorieTarget")
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                Text(stringResource(R.string.diary_day_setting_title))
                Text(formatDayDate(day.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                (listOf(AS_THE_WEEK) + DayKind.ALL + OWN_TARGET).forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = choice == option, onClick = { choice = option }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice == option, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (option) {
                                AS_THE_WEEK -> stringResource(R.string.diary_day_setting_week, dayKindLabel(day.weekKind ?: DayKind.NORMAL))
                                OWN_TARGET -> stringResource(R.string.diary_day_setting_own)
                                else -> dayKindLabel(option)
                            },
                        )
                    }
                }
                if (choice == OWN_TARGET) {
                    OutlinedField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text(stringResource(R.string.diary_day_setting_target)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = refused != null || (target.isNotBlank() && typed == null),
                        supportingText = numberProblem(target.isNotBlank() && typed == null, refused, Bound.Number(unit = "kcal"))?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Note(stringResource(R.string.diary_day_setting_note))
                state.settingError?.takeIf { refused == null }?.let { ErrorBanner(errorMessage(it)) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        when (choice) {
                            AS_THE_WEEK -> null
                            OWN_TARGET -> DaySetting(calorieTarget = typed)
                            else -> DaySetting(dayType = choice)
                        },
                    )
                },
                // Off while it is sent, and while a target of its own is no whole number.
                enabled = !state.settingSaving && !state.offline && (choice != OWN_TARGET || typed != null),
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The window that copies into the day shown what was eaten on another day before it or after it, up to
 * today. It closes once the copy is made, and the day says what came under its date.
 */
@Composable
private fun CopyDay(state: DiaryViewModel.UiState, onChoose: (LocalDate) -> Unit, onCopy: () -> Unit, onClose: () -> Unit) {
    val itself = state.copyFrom == state.date
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.diary_copy_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Note(stringResource(R.string.diary_copy_note))
                DateField(
                    label = stringResource(R.string.diary_copy_from),
                    day = state.copyFrom,
                    onPick = onChoose,
                    modifier = Modifier.fillMaxWidth(),
                    years = FIRST_DIARY_DAY.year..state.today.year,
                    latest = state.today,
                )
                if (itself) Note(stringResource(R.string.diary_copy_same_day))
                state.failed?.takeIf { it.first == DiaryViewModel.Failure.COPY }?.let { (_, e) -> ErrorBanner(errorMessage(e)) }
            }
        },
        // Off while the copy is sent: a quick double press would write it twice.
        confirmButton = {
            TextButton(onClick = onCopy, enabled = !state.copying && !itself && !state.offline) {
                Text(stringResource(R.string.diary_copy_button, formatDayDate(state.date.toString())))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** A small line of what there is to know, under what it is said of. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}
