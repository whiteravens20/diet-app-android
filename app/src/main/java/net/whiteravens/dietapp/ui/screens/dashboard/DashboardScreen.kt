// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.notes
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.carbsAmount
import net.whiteravens.dietapp.ui.common.carbsName
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.fatTarget
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.noteText
import net.whiteravens.dietapp.ui.components.AccentChip
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppMark
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.ExpenditureCard
import net.whiteravens.dietapp.ui.components.KeepWeightCard
import net.whiteravens.dietapp.ui.components.MacroLegend
import net.whiteravens.dietapp.ui.components.MacroRing
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.UpdateCard
import net.whiteravens.dietapp.ui.components.UpdateViewModel
import net.whiteravens.dietapp.ui.components.WaterCard
import net.whiteravens.dietapp.ui.components.WeekSummaryCard
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.screens.notifications.NotificationsBell
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import kotlin.math.roundToInt

/**
 * A profile's day, its target, what its plan of the moment comes to, its water and its weights, one
 * profile at a time, picked by its chip — the web dashboard, whose favourite sets are made and changed
 * there, in the browser. Today's card opens the diary, and its window to add to it, on [onOpenDiary],
 * and the camera over that window on [onScan];
 * a plan opens on [onOpenPlan]; a plan is made for a profile on [onNewPlan]; the bell in the header
 * counts the notifications not read yet and opens them on [onOpenNotifications]. With [showWeightOf],
 * that profile is picked and its weights are brought into view, and [onWeightShown] says so; with
 * [showWaterOf], its water, and [onWaterShown] says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    onCreateProfile: () -> Unit,
    onOpenPlan: (planId: String) -> Unit,
    onNewPlan: (profileId: String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenDiary: (profileId: String, adding: Boolean) -> Unit,
    onScan: (profileId: String) -> Unit,
    showWeightOf: String? = null,
    onWeightShown: () -> Unit = {},
    showWaterOf: String? = null,
    onWaterShown: () -> Unit = {},
    onEditProfile: (profileId: String) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
    update: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val newer by update.available.collectAsStateWithLifecycle()
    // Read again on being shown again: a profile may have been made or changed in the meantime.
    WhenShownAgain(viewModel::shownAgain)
    val web = rememberWebPages()
    val list = rememberLazyListState()
    // The items before the profile's: the header, the offline line, a newer build's card and the chips where they show.
    val leading = 1 + (if (state.readAt != null && state.offline) 1 else 0) + (if (newer != null) 1 else 0) +
        (if (state.shown.size > 1) 1 else 0)
    // A reminder's profile is picked, its card composed first if it is out of sight, and its weights or its water then
    // brought into view.
    val shownOf = showWeightOf ?: showWaterOf
    LaunchedEffect(shownOf) { shownOf?.let(viewModel::pickProfile) }
    LaunchedEffect(shownOf, state.active?.profile?.id) {
        if (shownOf != null && state.active?.profile?.id == shownOf && list.layoutInfo.visibleItemsInfo.none { it.key == shownOf }) {
            list.scrollToItem(leading)
        }
    }

    PullToRead(state.pulled, viewModel::pull) {
        when {
            state.loading -> DashboardSkeleton()

            state.error != null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                ErrorBanner(errorMessage(state.error!!))
                Button(onClick = viewModel::load, modifier = Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.common_retry))
                }
            }

            state.profiles.isEmpty() -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                EmptyState(
                    icon = Icons.Default.Person,
                    title = stringResource(R.string.dashboard_welcome),
                    description = stringResource(R.string.dashboard_no_profiles),
                    cta = {
                        Button(onClick = onCreateProfile, shape = MaterialTheme.shapes.medium) {
                            Text(stringResource(R.string.dashboard_create_first_profile_cta))
                        }
                    },
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = list,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            // The application's home says whose it is, its mark and its name: the bar below names the tab.
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppMark(size = 32.dp)
                                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                                }
                                Text(
                                    pluralStringResource(R.plurals.dashboard_subtitle, state.profiles.size, state.profiles.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            NotificationsBell(state.shownUnread, onClick = onOpenNotifications)
                        }
                    }
                }
                if (newer != null) item(key = "update") { UpdateCard(viewModel = update) }
                state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }
                // The profiles to choose among, only where there are two or more: one is shown at a time.
                if (state.shown.size > 1) {
                    item(key = "profiles") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.shown.forEach { stats ->
                                FilterChip(
                                    selected = stats.profile.id == state.active?.profile?.id,
                                    onClick = { viewModel.pickProfile(stats.profile.id) },
                                    label = { Text(stats.profile.name) },
                                )
                            }
                        }
                    }
                }
                state.active?.let { stats ->
                    item(key = stats.profile.id) {
                        val today: @Composable () -> Unit = {
                            TodayCard(
                                stats,
                                leftOut = state.leftOut(stats),
                                offline = state.offline,
                                onOpen = { onOpenDiary(stats.profile.id, false) },
                                onAdd = { onOpenDiary(stats.profile.id, true) },
                                onScan = { onScan(stats.profile.id) }.takeIf { rules?.productsOffered == true && !state.offline },
                            )
                        }
                        // All that is known of it without a network, started so.
                        if (stats.keptOnly) return@item KeptSummary(stats, today)
                        ProfileSummary(
                            stats,
                            today,
                            onOpenPlan,
                            onNewPlan = { onNewPlan(stats.profile.id) },
                            onTargetChanged = { viewModel.targetChanged(stats.profile.id) },
                            carbsLessFibre = rules?.carbsLessFibre?.contains(stats.profile.dietType) == true,
                            unit = state.unit,
                            // The pace changed with the choice: the profile and its target are read again.
                            onProfileChanged = { viewModel.shownAgain(cameToTheFront = false) },
                            weight = {
                                val inView = remember { BringIntoViewRequester() }
                                if (stats.profile.id == showWeightOf) {
                                    LaunchedEffect(inView) {
                                        inView.bringIntoView()
                                        onWeightShown()
                                    }
                                }
                                Box(Modifier.bringIntoViewRequester(inView)) {
                                    WeightCard(
                                        stats,
                                        waiting = stats.weights?.firstOrNull()?.id in state.waitingEntries,
                                        unit = state.unit,
                                        log = state.weightLogs[stats.profile.id] ?: DashboardViewModel.WeightLog(),
                                        onType = { viewModel.typeWeight(stats.profile.id, it) },
                                        onLog = { viewModel.logWeight(stats.profile.id) },
                                        onRemoveLatest = { viewModel.removeLatestWeight(stats.profile.id) },
                                    )
                                }
                            },
                            water = water@{
                                // A profile that does not track water has no card of it, and a reminder of before that led here
                                // is done with, so that the card does not come into view by itself once water is tracked again.
                                if (!stats.profile.waterTracking) {
                                    if (stats.profile.id == showWaterOf) LaunchedEffect(Unit) { onWaterShown() }
                                    return@water
                                }
                                val inView = remember { BringIntoViewRequester() }
                                if (stats.profile.id == showWaterOf) {
                                    LaunchedEffect(inView) {
                                        inView.bringIntoView()
                                        onWaterShown()
                                    }
                                }
                                Box(Modifier.bringIntoViewRequester(inView)) {
                                    WaterCard(profileId = stats.profile.id, day = LocalDate.now(), onOpenProfile = { onEditProfile(stats.profile.id) })
                                }
                            },
                        ) {
                            FavoriteSetsInTheBrowser(onOpen = { web.open("dashboard") })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSummary(
    stats: DashboardViewModel.ProfileStats,
    today: @Composable () -> Unit,
    onOpenPlan: (planId: String) -> Unit,
    onNewPlan: () -> Unit,
    onTargetChanged: () -> Unit,
    /** The instance counts the profile's carbohydrate less its fibre (`InstanceRules.carbsLessFibre`): its target is named so. */
    carbsLessFibre: Boolean,
    unit: WeightUnit,
    onProfileChanged: () -> Unit,
    weight: @Composable () -> Unit,
    water: @Composable () -> Unit,
    sets: @Composable () -> Unit,
) {
    val profile = stats.profile
    val target = stats.target

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(profile.name, style = MaterialTheme.typography.titleMedium)
            AccentChip(dietTypeLabel(profile.dietType))
        }

        // What the day holds so far, with the target's figures in a line under it.
        today()

        stats.targetError?.let { ErrorBanner(errorMessage(it)) }

        val notes = target?.notes().orEmpty()
        if (notes.isNotEmpty()) {
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    notes.forEach { note ->
                        Text(
                            noteText(note, unit),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (note.strong) FontWeight.Medium else null,
                            color = if (note.strong) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        KeepWeightCard(profile = profile, unit = unit, onDecided = onProfileChanged)

        ExpenditureCard(profileId = profile.id, unit = unit, onDecided = onTargetChanged)

        if (!profile.diaryOnly) PlanOverviewCard(stats.overview, stats.overviewError, onOpen = onOpenPlan, onNewPlan = onNewPlan)

        water()

        weight()

        // Its name says what it holds: a profile that keeps the diary alone has no favourite sets under it.
        More(stringResource(if (profile.diaryOnly) R.string.dashboard_more_diary else R.string.dashboard_more)) {
            // The seven days, the split a day aims at and the favourite sets: looked at now and then.
            WeekSummaryCard(profileId = profile.id)

            if (target != null) {
                AppCard {
                    Text(
                        stringResource(R.string.dashboard_macro_split),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MacroRing(
                            nutrition = target.targetMacros,
                            centerLabel = stringResource(R.string.dashboard_kcal_per_day),
                        )
                        MacroLegend(
                            labels = listOf(
                                stringResource(R.string.macro_protein),
                                stringResource(R.string.macro_fat),
                                carbsName(R.string.macro_carbs, carbsLessFibre),
                            ),
                            grams = listOf(
                                target.targetMacros.protein,
                                target.targetMacros.fat,
                                target.targetMacros.carbs,
                            ),
                            // On a diet whose carbohydrate is a band: carbohydrate as the band, fat as the range it leaves.
                            amounts = listOf(
                                "${formatNumber(target.targetMacros.protein.roundToInt())}\u00A0g",
                                "${fatTarget(target.targetMacros.fat, target.targetMacros.fatCeiling)}\u00A0g",
                                carbsAmount(target.targetMacros.carbs, target.targetMacros.carbsFloor),
                            ),
                        )
                        // Protein per kilogram past a limit at the weight and the target of today: the split holds it there.
                        if (target.customSplitHeld) {
                            Text(
                                stringResource(R.string.calorie_preview_split_held),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            if (!profile.diaryOnly) sets()
        }
    }
}

/** What is looked at now and then, folded under "Więcej": composed only once it is opened. */
@Composable
private fun More(label: String, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = !open }
                .semantics { if (open) collapse { open = false; true } else expand { open = true; true } }
                .padding(vertical = 12.dp),
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) content()
    }
}

/** A profile as far as it is known without a network, started so: its name, and its day. */
@Composable
private fun KeptSummary(stats: DashboardViewModel.ProfileStats, today: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stats.profile.name, style = MaterialTheme.typography.titleMedium)
        today()
    }
}

/** A profile's favourite sets are made and changed in the web application; on the phone they go on a plan's days from its menu. */
@Composable
private fun FavoriteSetsInTheBrowser(onOpen: () -> Unit) {
    AppCard {
        Text(stringResource(R.string.favorite_sets_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.favorite_sets_in_the_browser),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        OutlinedButton(onClick = onOpen, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.web_open))
        }
    }
}

@Composable
private fun DashboardSkeleton() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Skeleton(Modifier.height(32.dp).fillMaxWidth(0.5f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Skeleton(Modifier.weight(1f).height(96.dp))
            Skeleton(Modifier.weight(1f).height(96.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Skeleton(Modifier.weight(1f).height(96.dp))
            Skeleton(Modifier.weight(1f).height(96.dp))
        }
        Skeleton(Modifier.fillMaxWidth().height(220.dp))
    }
}
