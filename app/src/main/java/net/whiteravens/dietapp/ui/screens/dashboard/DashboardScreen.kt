// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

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
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.notes
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.carbsAmount
import net.whiteravens.dietapp.ui.common.carbsName
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.fatTarget
import net.whiteravens.dietapp.ui.common.formatDates
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.noteText
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.AppMark
import net.whiteravens.dietapp.ui.components.EatenPantryDialog
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.ExpenditureCard
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.KeepWeightCard
import net.whiteravens.dietapp.ui.components.MacroRingWithLegend
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.UpdateCard
import net.whiteravens.dietapp.ui.components.UpdateViewModel
import net.whiteravens.dietapp.ui.components.WaterCard
import net.whiteravens.dietapp.ui.components.WeekSummaryCard
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.screens.notifications.NotificationsBell
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title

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
    onOpenPlan: (planId: String, card: GrowingCard?) -> Unit,
    onNewPlan: (profileId: String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenDiary: (profileId: String, adding: Boolean) -> Unit,
    onScan: (profileId: String) -> Unit,
    showWeightOf: String? = null,
    onWeightShown: () -> Unit = {},
    showWaterOf: String? = null,
    onWaterShown: () -> Unit = {},
    onEditProfile: (profileId: String) -> Unit = {},
    onOpenMeal: (planId: String, day: String, mealId: String) -> Unit = { _, _, _ -> },
    viewModel: DashboardViewModel = hiltViewModel(),
    update: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val newer by update.available.collectAsStateWithLifecycle()
    // Taken off the pantry on a day no list covers, as from the diary, once the plan's meal is marked eaten.
    val pantryWindow by viewModel.pantryQuestions.window.collectAsStateWithLifecycle()
    pantryWindow?.let { EatenPantryDialog(it, viewModel.pantryQuestions::confirm, viewModel.pantryQuestions::removeOnly, viewModel.pantryQuestions::close) }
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

    // The plan the card shown opens is had at hand, so that its screen has it from its first moment.
    val plan = state.active?.overview?.planId
    LaunchedEffect(plan) { plan?.let { viewModel.makeReady(it) } }

    // The home's bar says whose it is, its mark and its name, with the bell of the notifications not read yet.
    AppScreen(
        title = stringResource(R.string.app_name),
        leading = { AppMark(size = 32.dp) },
        note = pluralStringResource(R.plurals.dashboard_subtitle, state.profiles.size, state.profiles.size),
        actions = {
            // The day, where the font leaves the name its line beside it.
            if (LocalDensity.current.fontScale < DAY_BESIDE_NAME) {
                Text(
                    formatDayDate(LocalDate.now().toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NotificationsBell(state.shownUnread, onClick = onOpenNotifications)
        },
    ) {
        PullToRead(state.pulled, viewModel::pull) {
            when {
                state.loading -> DashboardSkeleton()

                state.error != null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding())) {
                    ErrorBanner(errorMessage(state.error!!))
                    Button(onClick = viewModel::load, modifier = Modifier.padding(top = 12.dp)) {
                        Text(stringResource(R.string.common_retry))
                    }
                }

                state.profiles.isEmpty() -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyState(
                        icon = AppIcons.Person,
                        title = stringResource(R.string.dashboard_welcome),
                        description = stringResource(R.string.dashboard_no_profiles),
                        photo = R.drawable.empty_home,
                        cta = {
                            Button(onClick = onCreateProfile, shape = MaterialTheme.shapes.medium) {
                                Text(stringResource(R.string.dashboard_create_first_profile_cta))
                            }
                        },
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().goesAlong(list),
                    state = list,
                    contentPadding = screenPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (newer != null) item(key = "update") { UpdateCard(viewModel = update) }
                    state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }
                    // The profiles to choose among, only where there are two or more: one is shown at a time.
                    if (state.shown.size > 1) {
                        item(key = "profiles") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.shown.forEach { stats ->
                                    ChoiceChip(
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
                            // What was eaten of the day, then what its plan has for it.
                            val day: @Composable () -> Unit = {
                                EatenTodayCard(
                                    stats,
                                    leftOut = state.leftOut(stats),
                                    offline = state.offline,
                                    onOpen = { onOpenDiary(stats.profile.id, false) },
                                    onAdd = { onOpenDiary(stats.profile.id, true) },
                                    onScan = { onScan(stats.profile.id) }.takeIf { rules?.productsOffered == true && !state.offline },
                                )
                                PlanToday(
                                    stats,
                                    state,
                                    onEaten = { viewModel.markEaten(stats.profile.id, it) },
                                    onOpenMeal = onOpenMeal,
                                    onOpenPlan = { onOpenPlan(it, null) },
                                    onNewPlan = { onNewPlan(stats.profile.id) },
                                )
                            }
                            // All that is known of it without a network, started so.
                            if (stats.keptOnly) return@item KeptSummary(day)
                            ProfileSummary(
                                stats,
                                day,
                                onOpenPlan,
                                onNewPlan = { onNewPlan(stats.profile.id) },
                                onTargetChanged = { viewModel.targetChanged(stats.profile.id) },
                                weightsChanged = state.weightChanges[stats.profile.id],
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
                                            opened = stats.profile.id == showWeightOf,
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
                                        WaterCard(
                                            profileId = stats.profile.id,
                                            day = LocalDate.now(),
                                            onOpenProfile = { onEditProfile(stats.profile.id) },
                                            short = true,
                                            opened = stats.profile.id == showWaterOf,
                                        )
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
}

/**
 * What the plan of a profile ([stats]) has for today: the meal that is eaten next with the day's others, or that the plan
 * leaves the day out; where no plan holds the day, the way to make one. Nothing for a profile that keeps the diary alone,
 * and nothing before the day is known.
 */
@Composable
private fun PlanToday(
    stats: DashboardViewModel.ProfileStats,
    state: DashboardViewModel.UiState,
    onEaten: (DiaryPlanMeal) -> Unit,
    onOpenMeal: (planId: String, day: String, mealId: String) -> Unit,
    onOpenPlan: (planId: String) -> Unit,
    onNewPlan: () -> Unit,
) {
    val day = stats.dayNow
    if (stats.profile.diaryOnly || day == null) return
    val plan = day.plan
    val meals = state.mealsOf(stats)
    when {
        plan == null -> NoPlanToday(
            nextPlan = stats.overview?.takeIf { it.status == "upcoming" }?.let {
                val first = LocalDate.parse(it.startDate)
                stringResource(R.string.today_next_plan, formatDates(first.toString(), first.plusDays(it.durationDays - 1L).toString()))
            },
            onNewPlan = onNewPlan,
        )
        plan.skipped -> SkippedToday(onOpenPlan = { onOpenPlan(plan.id) })
        meals.isNotEmpty() -> TodaysMealsCards(
            todaysMeals(meals, timeNow()),
            marking = state.marking,
            waiting = state.waitingMeals,
            failed = state.markFailed,
            resized = state.resizedFor == stats.profile.id,
            onEaten = onEaten,
            onOpen = { onOpenMeal(plan.id, day.date, it.id) },
        )
    }
}

/** The size of text from which the day in the bar would break the name beside it. */
private const val DAY_BESIDE_NAME = 1.5f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSummary(
    stats: DashboardViewModel.ProfileStats,
    day: @Composable () -> Unit,
    onOpenPlan: (planId: String, card: GrowingCard?) -> Unit,
    onNewPlan: () -> Unit,
    onTargetChanged: () -> Unit,
    /** Changes with each change of the profile's weights the server has taken; null before the first. */
    weightsChanged: Int?,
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
        // The day: what is eaten of it, what is to be eaten next and what stands beside it.
        day()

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

        ExpenditureCard(profileId = profile.id, unit = unit, onDecided = onTargetChanged, changed = weightsChanged)

        water()

        weight()

        // Its name says what it holds: no plan before the first one is made, and of a profile that keeps the diary alone no favourite sets either.
        val hasPlan = !profile.diaryOnly && (stats.overview != null || stats.overviewError != null)
        val holds = when {
            profile.diaryOnly -> R.string.dashboard_more_diary
            hasPlan -> R.string.dashboard_more
            else -> R.string.dashboard_more_no_plan
        }
        More(stringResource(holds)) {
            // The plan's figures, the seven days, the split a day aims at and the favourite sets: looked at now and then.
            if (hasPlan) PlanOverviewCard(stats.overview, stats.overviewError, onOpen = onOpenPlan, onNewPlan = onNewPlan)

            WeekSummaryCard(profileId = profile.id, changed = weightsChanged)

            if (target != null) {
                AppCard {
                    Text(
                        stringResource(R.string.dashboard_macro_split),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 12.dp).title(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TargetLine(stats)
                        MacroRingWithLegend(
                            nutrition = target.targetMacros,
                            centerLabel = stringResource(R.string.dashboard_kcal_per_day),
                            labels = listOf(
                                stringResource(R.string.macro_protein),
                                stringResource(R.string.macro_fat),
                                carbsName(R.string.macro_carbs, carbsLessFibre),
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
                .folds(open) { open = it }
                .padding(vertical = 12.dp),
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            FoldArrow(open, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FoldBody(open, spacing = 8.dp, content = content)
    }
}

/** A profile as far as it is known without a network, started so: its day, the plan's meals and what was eaten. */
@Composable
private fun KeptSummary(day: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { day() }
}

/** A profile's favourite sets are made and changed in the web application; on the phone they go on a plan's days from its menu. */
@Composable
private fun FavoriteSetsInTheBrowser(onOpen: () -> Unit) {
    AppCard {
        Text(stringResource(R.string.favorite_sets_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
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
    Column(Modifier.fillMaxSize().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Skeleton(Modifier.fillMaxWidth().height(184.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { Skeleton(Modifier.weight(1f).height(148.dp)) }
        }
        Skeleton(Modifier.fillMaxWidth().height(132.dp))
        Skeleton(Modifier.fillMaxWidth().height(64.dp))
        Skeleton(Modifier.fillMaxWidth().height(64.dp))
    }
}
