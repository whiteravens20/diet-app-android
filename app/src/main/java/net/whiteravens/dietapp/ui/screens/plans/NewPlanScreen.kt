// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

@file:OptIn(ExperimentalMaterial3Api::class)

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.inGiveWayOrder
import net.whiteravens.dietapp.domain.SupplyLevel
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.common.numberProblem
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.FieldRow
import net.whiteravens.dietapp.ui.components.ReadFailed
import net.whiteravens.dietapp.ui.components.SideBySide
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.screens.profiles.ChoiceField
import net.whiteravens.dietapp.ui.screens.profiles.FormField
import net.whiteravens.dietapp.ui.screens.profiles.OwnFault
import net.whiteravens.dietapp.ui.screens.profiles.OwnTargetsFields
import net.whiteravens.dietapp.ui.screens.profiles.ProfileChoices
import net.whiteravens.dietapp.ui.screens.profiles.SupplyNote
import java.time.LocalDate
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.BreakfastChoices
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.LocalOnCard
import net.whiteravens.dietapp.ui.components.fillApart
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title

/** When a plan begins and for how long: the width both need side by side at the font's usual size, the date taking more. */
internal val DATE_AND_LENGTH = FieldRow(296.dp, 3f, 2f)

/**
 * A new plan for a profile: from a day, for some days, with what it is made for where that differs
 * from the profile, the preferences it applies, and in the advanced options each day's own. A plan
 * that could only be filled outside its limits names what stands in the way, and is made once the
 * user lets those limits give way.
 */
@Composable
fun NewPlanScreen(onBack: () -> Unit, onMade: (String) -> Unit, viewModel: NewPlanViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    LaunchedEffect(state.made) { state.made?.let(onMade) }
    WhenShownAgain { viewModel.shownAgain() }
    val profile = state.profile

    AppScreen(title = profile?.let { stringResource(R.string.plans_generate_for, it.figures.name) } ?: stringResource(R.string.plans_generate), onBack = onBack) {
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .goesAlong(scroll)
                .verticalScroll(scroll)
                .padding(screenPadding()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                state.loading -> Skeleton(Modifier.fillMaxWidth().height(320.dp))

                profile == null -> {
                    state.error?.let { ErrorBanner(errorMessage(it)) }
                    Button(onClick = viewModel::load) { Text(stringResource(R.string.common_retry)) }
                }

                else -> {
                    val form = state.form
                    val problems = if (state.showProblems) form.problems() else emptySet()
                    val dayProblems = if (state.showProblems) form.dayProblems() else emptyMap()
                    val refusals = state.refusals
                    AppCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // When it begins and for how long, side by side where both fit at the font's size; one under the other where not.
                            SideBySide(DATE_AND_LENGTH) { place ->
                                DateField(
                                    stringResource(R.string.plans_start_date),
                                    form.startDate,
                                    onPick = { day -> viewModel.edit { it.copy(startDate = day) } },
                                    modifier = place(0),
                                )
                                FormField(
                                    value = form.durationDays,
                                    onValueChange = { typed -> viewModel.edit { it.copy(durationDays = typed) } },
                                    label = stringResource(R.string.plans_duration_days),
                                    modifier = place(1),
                                    problem = numberProblem(PlanField.DURATION in problems, refusals.plan[PlanField.DURATION]),
                                )
                            }
                            CheckRow(
                                label = stringResource(R.string.plans_meal_prep),
                                hint = stringResource(R.string.plans_meal_prep_hint),
                                checked = form.mealPrepFriendly,
                            ) { ticked -> viewModel.edit { it.copy(mealPrepFriendly = ticked) } }
                            if (form.cookAheadCannotPair) Hint(stringResource(R.string.plans_prep_cannot_pair), MaterialTheme.colorScheme.tertiary)
                            if (state.overlaps) Hint(stringResource(R.string.plans_overlap_note), MaterialTheme.colorScheme.tertiary)
                            // Another profile of the account the plan is made together with: each gets a plan, the times both have shared.
                            if (state.others.isNotEmpty()) {
                                ChoiceField(
                                    label = stringResource(R.string.plans_joint_plan_with),
                                    options = listOf<String?>(null) + state.others.map { it.first },
                                    selected = form.withProfileId,
                                    optionLabel = { id -> state.others.firstOrNull { it.first == id }?.second ?: stringResource(R.string.plans_joint_plan_none) },
                                    onSelect = { chosen -> viewModel.edit { it.copy(withProfileId = chosen) } },
                                )
                                Text(
                                    stringResource(R.string.plans_joint_plan_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                // Of a plan made together: the dishes both eat cooked each portion apart, unless unticked.
                                if (form.withProfileId != null) {
                                    CheckRow(
                                        label = stringResource(R.string.plans_joint_cook_apart),
                                        hint = stringResource(R.string.plans_joint_cook_apart_hint),
                                        checked = form.cookApart,
                                    ) { ticked -> viewModel.edit { it.copy(cookApart = ticked) } }
                                }
                            }

                            val custom = profile.figures.customMacroSplit
                            val perKg = profile.figures.customProteinPerKg
                            ChoiceField(
                                label = stringResource(R.string.plans_diet),
                                // The custom diet is named by the targets the profile keeps for it; without them the form asks for them.
                                options = listOf<String?>(null) + ProfileChoices.DIETS,
                                selected = form.dietType,
                                optionLabel = { diet ->
                                    when {
                                        diet == null -> stringResource(R.string.plans_as_in_profile, dietTypeLabel(profile.figures.dietType))
                                        diet == "custom" && custom != null && perKg != null ->
                                            stringResource(R.string.plans_diet_custom_per_kg, formatNumber(perKg, 1), custom.fat)
                                        diet == "custom" && custom != null -> stringResource(R.string.plans_diet_custom, custom.protein.toString(), custom.fat.toString(), custom.carbs.toString())
                                        else -> when (rules?.supplyOf(diet, state.planMealCount)?.level) {
                                            SupplyLevel.NONE -> stringResource(R.string.catalogue_diet_none, dietTypeLabel(diet))
                                            SupplyLevel.THIN -> stringResource(R.string.catalogue_diet_thin, dietTypeLabel(diet))
                                            else -> dietTypeLabel(diet)
                                        }
                                    }
                                },
                                onSelect = { chosen -> viewModel.edit { it.copy(dietType = chosen) } },
                            )
                            ChoiceField(
                                label = stringResource(R.string.plans_meals_a_day),
                                options = listOf<Int?>(null) + PlanChoices.MEAL_COUNTS.toList(),
                                selected = form.mealCount,
                                optionLabel = { count ->
                                    count?.toString() ?: stringResource(R.string.plans_as_in_profile, profile.figures.mealCount.toString())
                                },
                                onSelect = { chosen -> viewModel.edit { it.copy(mealCount = chosen) } },
                            )
                            FormField(
                                value = form.calorieTarget,
                                onValueChange = { typed -> viewModel.edit { it.copy(calorieTarget = typed) } },
                                label = stringResource(R.string.plans_calorie_target),
                                optional = true,
                                placeholder = state.profileTarget?.toString(),
                                problem = numberProblem(PlanField.CALORIE_TARGET in problems, refusals.plan[PlanField.CALORIE_TARGET]),
                            )
                            Text(
                                stringResource(if (state.asksTargets) R.string.plans_choices_hint_own_targets else R.string.plans_choices_hint) +
                                    (state.profileTarget?.let { " " + stringResource(R.string.plans_calorie_target_hint, formatNumber(it)) } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.heldAtPlan?.let { at ->
                                Hint(
                                    stringResource(
                                        R.string.plans_per_kg_held_at_plan,
                                        formatNumber(state.planTarget!!),
                                        formatNumber(at.protein / (profile.figures.weightKg), 1),
                                        formatNumber(at.keptGrams.roundToInt()),
                                    ),
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            if (state.asksTargets) {
                                // The targets are the profile's, so they are worked out at the profile's own target, as its form works them out.
                                OwnTargetsFields(
                                    own = form.own,
                                    target = state.profileTarget,
                                    weightKg = profile.figures.weightKg,
                                    notNumbers = if (state.showProblems) form.own.notNumbers else emptySet(),
                                    refusals = state.ownRefusals,
                                    onEdit = { change -> viewModel.edit { it.copy(own = change(it.own)) } },
                                    note = stringResource(R.string.plans_own_targets_saved),
                                )
                                state.ownFault?.let { fault ->
                                    ErrorBanner(
                                        stringResource(
                                            when (fault) {
                                                OwnFault.SUM -> R.string.refusal_split_sum
                                                OwnFault.LIMITS -> R.string.refusal_split_limits
                                                OwnFault.PER_KG -> R.string.refusal_per_kg
                                            },
                                        ),
                                    )
                                }
                                state.targetsFailed?.let { ErrorBanner(stringResource(R.string.plans_save_targets_failed)) }
                            }

                            Text(stringResource(R.string.plans_apply_prefs), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp).title())
                            Text(
                                stringResource(R.string.plans_apply_prefs_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CheckRow(stringResource(R.string.plans_honour_avoid), checked = form.respectExclusions) { ticked ->
                                viewModel.edit { it.copy(respectExclusions = ticked) }
                            }
                            CheckRow(stringResource(R.string.plans_prefer_favorites), checked = form.respectFavorites) { ticked ->
                                viewModel.edit { it.copy(respectFavorites = ticked) }
                            }
                            // A plan that wastes less counts the pantry: its box stays ticked while the plan is to waste less.
                            CheckRow(
                                stringResource(R.string.plans_prefer_inventory),
                                checked = form.respectInventory || form.wasteLevel.lessWaste,
                                enabled = !form.wasteLevel.lessWaste,
                            ) { ticked ->
                                viewModel.edit { it.copy(respectInventory = ticked) }
                            }
                            WasteLevelChoice(
                                less = rules?.lessWaste?.get(state.planDiet),
                                none = rules?.noWaste?.get(state.planDiet),
                                rules = rules?.waste,
                                repeats = state.profile?.let { Repeats.of(it.preferences) },
                                level = form.wasteLevel,
                            ) { level ->
                                viewModel.edit { it.copy(wasteLevel = level) }
                            }

                            AdvancedOptions(
                                form = form,
                                problems = problems,
                                dayProblems = dayProblems,
                                refusals = refusals,
                                liked = state.liked,
                                sets = state.sets,
                                favoritesFailed = state.favoritesFailed,
                                onReadFavorites = viewModel::readFavorites,
                                defaultMaxRepeats = rules?.maxRepeatsPerRecipe,
                                planMealCount = state.planMealCount,
                                mealSlots = rules?.mealSlots.orEmpty(),
                                relaxations = rules?.relaxations.orEmpty(),
                                onEdit = viewModel::edit,
                                onEditDay = viewModel::editDay,
                                breakfasts = Breakfasts(
                                    diet = state.planDiet,
                                    held = state.breakfasts,
                                    rules = rules,
                                    names = state.others.firstOrNull { it.first == form.withProfileId }?.let { state.profile?.figures?.name.orEmpty() to it.second },
                                    sweetForAll = state.sweetForAll,
                                ),
                            )
                            SupplyNote(rules, state.planDiet, state.planMealCount)
                            state.error?.let { ErrorBanner(errorMessage(it)) }
                            Button(
                                onClick = viewModel::generate,
                                enabled = !state.generating,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(if (state.generating) R.string.plans_generating else R.string.plans_generate_button))
                            }
                        }
                    }
                    state.inTheWay?.let { inTheWay ->
                        InTheWayBox(inTheWay.needed, busy = state.generating, onLetGiveWay = viewModel::letGiveWay, onCancel = viewModel::dismissInTheWay)
                    }
                }
            }
        }
    }
}

/**
 * The options of a plan beyond the usual ones, folded away until asked for: the most a recipe
 * repeats, the limits that may give way, and each day's own kind, meals, calories, cooking time,
 * food to use up, favourite set and locked meal.
 */
@Composable
private fun AdvancedOptions(
    form: NewPlanForm,
    problems: Set<PlanField>,
    dayProblems: Map<LocalDate, Set<DayField>>,
    refusals: PlanRefusals,
    liked: List<MarkedRecipe>,
    sets: List<FavoriteSet>,
    favoritesFailed: Throwable?,
    onReadFavorites: () -> Unit,
    defaultMaxRepeats: Int?,
    planMealCount: Int,
    mealSlots: Map<Int, List<String>>,
    relaxations: List<String>,
    onEdit: ((NewPlanForm) -> NewPlanForm) -> Unit,
    onEditDay: (LocalDate, (DayDraft) -> DayDraft) -> Unit,
    /** What the breakfasts of the whole plan are held to, as the form holds it. */
    breakfasts: Breakfasts,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    // A field inside that is marked keeps the options open.
    // A joint plan is made without settings of its days: each person changes their own after, in their plan.
    val withoutDays = form.withProfileId != null
    val marked = PlanField.MAX_REPEATS in problems || PlanField.MAX_REPEATS in refusals.plan ||
        (!withoutDays && (dayProblems.isNotEmpty() || refusals.days.isNotEmpty()))
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        CompositionLocalProvider(LocalOnCard provides true) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().folds(open || marked) { open = it }.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.plans_advanced_toggle), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    FoldArrow(open || marked)
                }
                FoldBody(open || marked) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(if (withoutDays) R.string.plans_advanced_per_day_joint else R.string.plans_advanced_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(shape = MaterialTheme.shapes.small, color = fillApart().copy(alpha = 0.4f)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(R.string.plans_advanced_legend_title), style = MaterialTheme.typography.labelMedium)
                                // Without settings of days the box explains only what the options hold.
                                if (!withoutDays) {
                                    listOf(
                                        R.string.plans_advanced_legend_day_kind,
                                        R.string.plans_advanced_legend_meals,
                                        R.string.plans_advanced_legend_calories,
                                        R.string.plans_advanced_legend_cook_time,
                                        R.string.plans_advanced_legend_use_up_by,
                                        R.string.plans_advanced_legend_set,
                                        R.string.plans_advanced_legend_lock,
                                    ).forEach { line -> Legend(stringResource(line)) }
                                }
                                if (breakfasts.rules?.meatlessBreakfasts != null) Legend(stringResource(R.string.plans_advanced_legend_meatless))
                                if (breakfasts.rules?.sweetBreakfasts != null) Legend(stringResource(R.string.plans_advanced_legend_sweet))
                                Legend(
                                    defaultMaxRepeats?.let { stringResource(R.string.plans_advanced_legend_variety_most, it.toString()) }
                                        ?: stringResource(R.string.plans_advanced_legend_variety_none),
                                )
                            }
                        }
                        BreakfastChoices(
                            diet = breakfasts.diet,
                            held = breakfasts.held,
                            meatlessHint = stringResource(if (withoutDays) R.string.meatless_plan_hint_joint else R.string.meatless_plan_hint),
                            sweetHint = breakfasts.names?.let { (own, other) -> stringResource(R.string.sweet_plan_hint_joint, own, other) }
                                ?: stringResource(R.string.sweet_plan_hint),
                            rules = breakfasts.rules,
                            sweetForAll = breakfasts.sweetForAll,
                            onMeatless = { ticked -> onEdit { it.copy(meatless = ticked) } },
                            onSweet = { ticked -> onEdit { it.copy(sweet = ticked) } },
                        )
                        FormField(
                            value = form.maxRepeats,
                            onValueChange = { typed -> onEdit { it.copy(maxRepeats = typed) } },
                            label = stringResource(R.string.plans_advanced_variety_floor),
                            optional = true,
                            placeholder = defaultMaxRepeats?.toString(),
                            hint = defaultMaxRepeats?.let { stringResource(R.string.plans_advanced_variety_floor_hint_most, it.toString()) }
                                ?: stringResource(R.string.plans_advanced_variety_floor_hint_none),
                            problem = numberProblem(PlanField.MAX_REPEATS in problems, refusals.plan[PlanField.MAX_REPEATS]),
                        )
                        Text(stringResource(R.string.plans_advanced_may_give_way), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
                        // The limits as the instance names them, in the order in which they give way.
                        relaxations.forEach { limit ->
                            // Each limit says where it is set: not all of them are set in this form.
                            CheckRow(limitName(limit), hint = limitWhere(limit), checked = limit in form.mayGiveWay) { ticked ->
                                onEdit { it.copy(mayGiveWay = inGiveWayOrder(relaxations, if (ticked) it.mayGiveWay + limit else it.mayGiveWay - limit)) }
                            }
                        }
                        Text(stringResource(R.string.plans_advanced_may_give_way_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!withoutDays) {
                            Text(stringResource(R.string.plans_advanced_per_day), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
                            // Favourites that could not be read are not none: said once, over the days they are chosen in.
                            favoritesFailed?.let { ReadFailed(it, onReadFavorites) }
                            form.dates.forEach { date ->
                                DayOptions(
                                    date,
                                    form.day(date),
                                    dayProblems[date].orEmpty(),
                                    refusals.days[date].orEmpty(),
                                    liked.takeIf { favoritesFailed == null || it.isNotEmpty() },
                                    sets,
                                    planMealCount,
                                    mealSlots,
                                ) { change -> onEditDay(date, change) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun dayKindLabel(kind: String): String = when (kind) {
    "rest" -> stringResource(R.string.plans_advanced_kind_rest)
    "training" -> stringResource(R.string.plans_advanced_kind_training)
    "skip" -> stringResource(R.string.plans_advanced_kind_skip)
    else -> stringResource(R.string.plans_advanced_kind_normal)
}

/** One day's own options, folded under its date; everything but its kind is meaningless on a skipped day. */
@Composable
private fun DayOptions(
    date: LocalDate,
    day: DayDraft,
    problems: Set<DayField>,
    refused: Map<DayField, FieldRefusal>,
    /** The recipes a meal can be locked to; null where they could not be read. */
    liked: List<MarkedRecipe>?,
    sets: List<FavoriteSet>,
    planMealCount: Int,
    mealSlots: Map<Int, List<String>>,
    onEdit: ((DayDraft) -> DayDraft) -> Unit,
) {
    var open by rememberSaveable(date.toString()) { mutableStateOf(false) }
    val marked = problems.isNotEmpty() || refused.isNotEmpty()
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        CompositionLocalProvider(LocalOnCard provides true) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().folds(open || marked) { open = it }.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(formatDayDate(date.toString()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (day != DayDraft()) {
                        Text(dayKindLabel(day.kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    FoldArrow(open || marked)
                }
                FoldBody(open || marked) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceField(
                            label = stringResource(R.string.plans_advanced_day_kind),
                            options = PlanChoices.DAY_KINDS,
                            selected = day.kind,
                            optionLabel = { dayKindLabel(it) },
                            onSelect = { kind -> onEdit { it.copy(kind = kind, kindChosen = true) } },
                        )
                        if (day.skipped) return@Column
                        ChoiceField(
                            label = stringResource(R.string.plans_advanced_meal_count),
                            options = listOf<Int?>(null) + PlanChoices.MEAL_COUNTS.toList(),
                            selected = day.mealCount,
                            optionLabel = { it?.toString() ?: stringResource(R.string.plans_advanced_use_default) },
                            // The meals the day has change, and with them the meal a recipe was locked to.
                            onSelect = { count -> onEdit { it.copy(mealCount = count, lockSlot = null, lockRecipeId = null) } },
                        )
                        FormField(
                            value = day.calorieTarget,
                            onValueChange = { typed -> onEdit { it.copy(calorieTarget = typed) } },
                            label = stringResource(R.string.plans_advanced_calories),
                            problem = numberProblem(DayField.CALORIE_TARGET in problems, refused[DayField.CALORIE_TARGET]),
                        )
                        FormField(
                            value = day.cookTime,
                            onValueChange = { typed -> onEdit { it.copy(cookTime = typed) } },
                            label = stringResource(R.string.plans_advanced_cook_time),
                            problem = numberProblem(DayField.COOK_TIME in problems, refused[DayField.COOK_TIME]),
                        )
                        CheckRow(stringResource(R.string.plans_advanced_use_up_by), checked = day.useUpBy) { ticked -> onEdit { it.copy(useUpBy = ticked) } }
                        if (sets.isNotEmpty()) {
                            ChoiceField(
                                label = stringResource(R.string.plans_advanced_favorite_set),
                                options = listOf<String?>(null) + sets.map { it.id },
                                selected = day.setId,
                                optionLabel = { id -> sets.find { it.id == id }?.label ?: stringResource(R.string.plans_advanced_favorite_set_none) },
                                onSelect = { id -> onEdit { it.copy(setId = id) } },
                            )
                        }
                        val slots = mealSlots[day.mealCount ?: planMealCount].orEmpty()
                        ChoiceField(
                            label = stringResource(R.string.plans_advanced_lock_slot),
                            options = listOf<String?>(null) + slots,
                            selected = day.lockSlot,
                            optionLabel = { slot -> slot?.let { mealTypeLabel(it) } ?: stringResource(R.string.plans_advanced_lock_none) },
                            onSelect = { slot -> onEdit { it.copy(lockSlot = slot, lockRecipeId = null) } },
                        )
                        val slot = day.lockSlot
                        if (slot != null && liked != null) {
                            val forSlot = liked.filter { slot in it.mealTypes }
                            if (forSlot.isEmpty()) {
                                Text(stringResource(R.string.plans_advanced_no_favorites_for_lock), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                ChoiceField(
                                    label = stringResource(R.string.plans_advanced_lock_recipe),
                                    options = listOf<String?>(null) + forSlot.map { it.recipeId },
                                    selected = day.lockRecipeId,
                                    optionLabel = { id -> forSlot.find { it.recipeId == id }?.title ?: stringResource(R.string.plans_advanced_lock_recipe_placeholder) },
                                    onSelect = { id -> onEdit { it.copy(lockRecipeId = id) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * What the breakfasts are held to in the form of a plan: its diet, what the form holds, and what the instance offers.
 * Of a plan made together, the two profiles' names ([names]), and whether the other's breakfasts are sweet as well.
 */
private data class Breakfasts(
    val diet: String,
    val held: BreakfastChoice,
    val rules: InstanceRules?,
    val names: Pair<String, String>?,
    val sweetForAll: Boolean,
)

