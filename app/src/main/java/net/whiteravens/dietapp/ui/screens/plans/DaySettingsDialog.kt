// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DaySettingsPreview
import net.whiteravens.dietapp.domain.DaySettingsWeek
import net.whiteravens.dietapp.domain.DayShort
import net.whiteravens.dietapp.domain.MealFate
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.PlanWeek
import net.whiteravens.dietapp.ui.common.carbsTarget
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.numberProblem
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.Folded
import net.whiteravens.dietapp.ui.components.HowItWorks
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.screens.profiles.ChoiceField
import net.whiteravens.dietapp.ui.screens.profiles.FormField
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The window in which the settings of a day of a running plan are changed, as the web's: the day's
 * kind, its number of meals, a target of its own, a limit on cooking time and whether it uses up
 * what the pantry has to use up. What a change would do is said before anything is saved, as the
 * API works it out, with what it does to the average of the day's [week]: a change that leaves the
 * week off the plan's target is saved alone or with the week evened out, and a week that stands off
 * it can be evened out as it is. The plan with the settings saved goes to [onSaved]; a refusal that
 * may come of a plan changed under the window goes to [onStale].
 */
@Composable
fun DaySettingsDialog(
    planId: String,
    day: PlanDay,
    week: PlanWeek?,
    onSaved: (MealPlan, cause: String) -> Unit,
    onStale: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: DaySettingsViewModel = hiltViewModel(key = "settings-${day.id}"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(day.id) { viewModel.open(planId, day, week) }
    // The window's model outlives it: what the model holds now is read, so that a save of an
    // earlier opening on the same day is not handed back before the state on the screen catches up.
    LaunchedEffect(state.saved) { viewModel.state.value.let { now -> now.saved?.let { onSaved(it, now.savedCause) } } }
    LaunchedEffect(state.stale) { if (viewModel.state.value.stale) onStale() }

    ScreenDialog(onDismiss, holds = state.saving) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.plans_settings_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.title())
                    Text(formatDayDate(day.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onDismiss, enabled = !state.saving) { Text(stringResource(R.string.common_close)) }
            }
            val scroll = rememberScrollState()
            Column(Modifier.weight(1f).goesAlong(scroll).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceField(
                    label = stringResource(R.string.plans_settings_kind),
                    options = DaySettingsViewModel.KINDS,
                    selected = state.kind,
                    optionLabel = { kindLabel(it) },
                    onSelect = viewModel::setKind,
                )
                // What each kind does to the day's target: under the choice, for whoever asks.
                var kindsOpen by rememberSaveable { mutableStateOf(false) }
                HowItWorks(stringResource(R.string.plans_settings_kind_hint), kindsOpen) { kindsOpen = it }
                if (!state.skipped) {
                    ChoiceField(
                        label = stringResource(R.string.plans_settings_meal_count),
                        options = DaySettingsViewModel.MEAL_COUNTS,
                        selected = state.mealCount,
                        optionLabel = { pluralStringResource(R.plurals.plans_settings_meal_count_option, it, it) },
                        onSelect = viewModel::setMealCount,
                    )
                    FormField(
                        value = state.target,
                        onValueChange = viewModel::setTarget,
                        label = stringResource(R.string.plans_settings_own_target),
                        optional = true,
                        hint = stringResource(R.string.plans_settings_own_target_hint),
                        problem = numberProblem(state.targetNotWhole, state.refused[DaySettingsViewModel.TARGET]),
                        keyboardType = KeyboardType.Number,
                    )
                    FormField(
                        value = state.cookTime,
                        onValueChange = viewModel::setCookTime,
                        label = stringResource(R.string.plans_settings_cook_time),
                        optional = true,
                        hint = stringResource(R.string.plans_settings_cook_time_hint),
                        problem = numberProblem(state.cookTimeNotWhole, state.refused[DaySettingsViewModel.COOK_TIME]),
                        keyboardType = KeyboardType.Number,
                    )
                    CheckRow(
                        label = stringResource(R.string.plans_settings_use_up),
                        hint = stringResource(R.string.plans_settings_use_up_hint),
                        checked = state.useUpBy,
                        onChange = viewModel::setUseUpBy,
                    )
                }
                // What the change would do, said before it is made and read out as it changes.
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val preview = state.preview
                    when {
                        state.toCorrect -> Note(stringResource(R.string.plans_settings_fix_fields))
                        preview == null && state.previewError != null -> ErrorBanner(errorMessage(state.previewError!!))
                        preview == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        else -> Column(Modifier.alpha(if (state.current) 1f else 0.6f).saidByItself(preview), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val spreading = state.spread && (preview.short?.days ?: 0) > 0
                            Outcome(preview, state.skipped, state.week?.takeIf { it.uneven }, state.unit, spreading, carbsLessFibre = day.countedCarbs != null)
                            if (!preview.unchanged) CookingNote(preview.cooking, state.only, onOnly = viewModel::setOnly)
                            preview.short?.takeIf { it.days > 0 }?.let { short -> SpreadBox(short, state.spread, onSpread = viewModel::setSpread) }
                        }
                    }
                }
                state.inTheWay?.let { needed -> InTheWayBox(needed, busy = state.saving, onLetGiveWay = viewModel::letGiveWay, onCancel = onDismiss) }
                state.error?.let { ErrorBanner(errorMessage(it)) }
            }
            val cancel: @Composable (Modifier) -> Unit = { modifier ->
                TextButton(onClick = onDismiss, modifier = modifier, enabled = !state.saving) { Text(stringResource(R.string.common_cancel)) }
            }
            val save: @Composable (Modifier) -> Unit = { modifier ->
                Button(
                    onClick = { viewModel.save() },
                    modifier = modifier,
                    enabled = !state.saving && state.current && state.preview?.unchanged == false,
                ) {
                    Text(stringResource(if (state.twoWays) R.string.plans_settings_save_day else R.string.plans_settings_save))
                }
            }
            if (state.evenAlone || state.twoWays) {
                // Three buttons do not fit a phone's width in a row: they stand one under another, saving on top.
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    save(Modifier.fillMaxWidth())
                    if (state.evenAlone) {
                        OutlinedButton(onClick = viewModel::evenWeek, modifier = Modifier.fillMaxWidth(), enabled = !state.saving) {
                            Text(stringResource(R.string.plans_settings_even_week))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.save(evenWeek = true) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                        ) {
                            Text(stringResource(R.string.plans_settings_save_and_even))
                        }
                    }
                    cancel(Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cancel(Modifier)
                    save(Modifier)
                }
            }
        }
    }
}

/**
 * What a change of a day's settings would do, line by line; [weekOff], the day's week where it stands off the plan's
 * target; [spreading], the next days take what the day falls short of, so that the line that they stay is left out.
 */
@Composable
private fun Outcome(
    preview: DaySettingsPreview,
    skipped: Boolean,
    weekOff: PlanWeek?,
    unit: WeightUnit,
    spreading: Boolean,
    /** The instance counts the day's carbohydrate less its fibre, as its own figure says (`PlanDay.countedCarbs`): its target is named so. */
    carbsLessFibre: Boolean,
) {
    if (preview.unchanged) {
        Note(stringResource(R.string.plans_settings_unchanged))
        val average = weekOff?.average
        if (weekOff != null && average != null) {
            Note(stringResource(R.string.plans_settings_week_average, formatNumber(average.roundToInt()), formatNumber(weekOff.target.roundToInt())))
            WeekMore { Note(stringResource(R.string.plans_settings_even_week_note)) }
        }
        ListNote(weekOff?.listOutOfDate == true, several = true)
        return
    }
    if (skipped) {
        Note(stringResource(R.string.plans_settings_skip_note), MaterialTheme.colorScheme.onSurface)
    } else {
        val now = formatNumber(preview.targetNow.roundToInt())
        val then = formatNumber(preview.targetThen.roundToInt())
        Text(
            if (now == then) stringResource(R.string.plans_settings_target_same, now) else stringResource(R.string.plans_settings_target_change, now, then),
            style = MaterialTheme.typography.titleSmall,
        )
        Note(
            stringResource(
                R.string.plans_settings_target_macros,
                formatNumber(preview.macrosThen.protein.roundToInt()),
                formatNumber(preview.macrosThen.fat.roundToInt()),
                carbsTarget(preview.macrosThen.carbs, preview.macrosThen.carbsFloor, carbsLessFibre),
            ),
        )
        if (preview.belowSafetyFloor) Note(stringResource(R.string.plans_settings_below_floor), MaterialTheme.colorScheme.error)
    }
    MealsTable(preview.meals, preview.added)
    if (preview.added.isNotEmpty() || preview.meals.any { it.fate == "redrawn" }) Note(stringResource(R.string.plans_settings_drawn_note))
    val kcal = preview.dayCalories
    val short = preview.short
    if (kcal != null && !skipped) {
        val shown = formatNumber(kcal.roundToInt())
        when {
            short != null -> Note(stringResource(R.string.plans_settings_day_short, shown, formatNumber(short.kcal.roundToInt())), MaterialTheme.colorScheme.tertiary)
            preview.fits == true -> Note(stringResource(R.string.plans_settings_day_calories, shown))
            else -> Note(stringResource(R.string.plans_settings_day_calories_off, shown), MaterialTheme.colorScheme.tertiary)
        }
    }
    // Why no day takes what the day falls short of, where none does.
    short?.none?.let { none ->
        val why = when (none) {
            "skipped" -> R.string.plans_settings_short_skipped_after
            "full" -> R.string.plans_settings_short_full
            else -> R.string.plans_settings_short_last_day
        }
        Note(stringResource(why, formatNumber(short.kcal.roundToInt())))
    }
    if (preview.listOutOfDate) Note(stringResource(R.string.plans_settings_list_out_of_date))
    preview.week?.let { WeekOutcome(it, unit) }
    if (preview.week?.unevenAlone != true && !spreading) Note(stringResource(R.string.plans_settings_other_days))
}

/**
 * The choice to spread what the day falls short of over the next days of the plan: how many take part and what they
 * take, what is left, and, while it is chosen, the shopping list it puts out of date.
 */
@Composable
private fun SpreadBox(short: DayShort, spread: Boolean, onSpread: (Boolean) -> Unit) {
    val takes = pluralStringResource(R.plurals.plans_settings_spread_short_takes, short.days, short.days, formatNumber(short.takes.roundToInt()))
    val left = if (short.left > 0.0) stringResource(R.string.plans_settings_spread_short_left, formatNumber(short.left.roundToInt())) else null
    val list = if (spread && short.listOutOfDate) stringResource(R.string.plans_list_out_of_date_days) else null
    CheckRow(
        label = stringResource(R.string.plans_settings_spread_short, formatNumber(short.kcal.roundToInt())),
        hint = listOfNotNull(takes, left, list).joinToString(" "),
        checked = spread,
        onChange = onSpread,
    )
}

/** What the change does to the week of the day: its average against the plan's target and the pace that comes to, and what evening the week out would do. */
@Composable
private fun WeekOutcome(week: DaySettingsWeek, unit: WeightUnit) {
    val now = formatNumber(week.averageNow.roundToInt())
    val alone = formatNumber(week.averageAlone.roundToInt())
    val target = formatNumber(week.target.roundToInt())
    val average = if (now == alone) stringResource(R.string.plans_settings_week_average, now, target)
    else stringResource(R.string.plans_settings_week_average_change, now, alone, target)
    val pace = week.paceAlone
    val weight = "${formatNumber(abs(unit.shown(pace)), 2)}\u00A0${unit.code}"
    val paced = when {
        abs(pace) < 0.05 -> stringResource(R.string.plans_settings_week_pace_keep)
        pace > 0 -> stringResource(R.string.plans_settings_week_pace_loss, weight)
        else -> stringResource(R.string.plans_settings_week_pace_gain, weight)
    }
    Note(average, MaterialTheme.colorScheme.onSurface)
    WeekMore {
        Note(paced)
        if (week.unevenAlone) {
            Note(
                pluralStringResource(
                    R.plurals.plans_settings_week_even_note,
                    week.otherDays,
                    formatNumber(week.evenedTarget.roundToInt()),
                    week.otherDays,
                    formatNumber(week.averageEvened.roundToInt()),
                ),
            )
        }
    }
    if (week.unevenAlone) ListNote(week.listOutOfDate, several = true)
}

/** The rest of what a change does to its week, under its one line: the pace it comes to and what evening it out does. */
@Composable
private fun WeekMore(content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Folded(stringResource(R.string.plans_settings_week_more), open, onOpen = { open = it }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

/** Of a row of the table of meals: the share of its width the meal's name takes, and each of the two figures. */
private const val NAME_SHARE = 0.4f
private const val FIGURE_SHARE = 0.3f

/**
 * Each meal of the day in a row of a table: its portion and kcal before and after where the change gives it another
 * portion, what becomes of it otherwise, and the meals the day gains.
 */
@Composable
private fun MealsTable(meals: List<MealFate>, added: List<String>) {
    Column(Modifier.fillMaxWidth()) {
        TableLine(stringResource(R.string.plans_settings_table_meal), head = true) {
            TableFigure(stringResource(R.string.plans_settings_table_portion), head = true)
            TableFigure(stringResource(R.string.plans_settings_table_kcal), head = true)
        }
        meals.forEach { meal ->
            HorizontalDivider()
            val portion = meal.portion?.takeIf { meal.fate == "resized" }
            TableLine(mealTypeLabel(meal.slot)) {
                if (portion != null) {
                    TableFigure(moved(formatNumber(portion.servingsNow, fractionDigits = 2), formatNumber(portion.servingsThen, fractionDigits = 2)))
                    TableFigure(moved(formatNumber(portion.kcalNow.roundToInt()), formatNumber(portion.kcalThen.roundToInt())))
                } else {
                    TableWords(fateText(meal))
                }
            }
        }
        added.forEach { slot ->
            HorizontalDivider()
            TableLine(mealTypeLabel(slot)) { TableWords(stringResource(R.string.plans_fate_added)) }
        }
    }
}

/** A row of the table of meals: the meal's name, or the head of the column of names, then the rest of the row. */
@Composable
private fun TableLine(name: String, head: Boolean = false, rest: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).saidTogether(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            style = if (head) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(NAME_SHARE),
        )
        rest()
    }
}

/** A figure of the table, or the head of its column, at the end of its cell. */
@Composable
private fun RowScope.TableFigure(text: String, head: Boolean = false) {
    Text(
        text,
        style = if (head) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        color = if (head) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(FIGURE_SHARE),
    )
}

/** What becomes of a meal, in the place of both its figures. */
@Composable
private fun RowScope.TableWords(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(2 * FIGURE_SHARE))
}

/** A figure before and after, held on one line. */
private fun moved(now: String, then: String) = "$now\u00A0→\u00A0$then"


/** What becomes of a meal, in words: its fate, and why where there is more to it than the day's new target. */
@Composable
private fun fateText(meal: MealFate): String =
    stringResource(
        when (meal.fate) {
            "stays" -> when (meal.because) {
                "eaten" -> R.string.plans_fate_stays_eaten
                "own" -> R.string.plans_fate_stays_own
                "leftover" -> R.string.plans_fate_stays_leftover
                else -> R.string.plans_fate_stays
            }
            "resized" -> R.string.plans_fate_resized
            "redrawn" -> if (meal.because == "use_up") R.string.plans_fate_redrawn_use_up else R.string.plans_fate_redrawn_cook_time
            else -> if (meal.because == "skipped") R.string.plans_fate_removed_skipped else R.string.plans_fate_removed_fewer
        },
    )

/** The kind of a day as the window names it: `normal` | `training` | `rest` | `skip`. */
@Composable
private fun kindLabel(kind: String): String = stringResource(
    when (kind) {
        "training" -> R.string.plans_day_kind_training
        "rest" -> R.string.plans_day_kind_rest
        DaySettingsViewModel.SKIP -> R.string.plans_day_kind_skip
        else -> R.string.plans_day_kind_normal
    },
)


@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}
