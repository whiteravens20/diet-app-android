// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DayWay
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.fallbackText
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.AiMark
import net.whiteravens.dietapp.ui.components.AiOffNote
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.ErrorLine
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.ScreenDialog
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.components.title

/**
 * The window that offers other ways to fill a day of a plan, as the web's: the day as it is to hold
 * them against, up to three ways with their meals and what they come to, a model's order and its
 * sentence on each where the user asks for it, and the way taken. The plan with the way taken goes
 * to [onTaken]; a refusal that may come of a plan changed under the offer goes to [onStale].
 */
@Composable
fun DayWaysDialog(
    planId: String,
    day: PlanDay,
    onTaken: (MealPlan) -> Unit,
    onStale: () -> Unit,
    onDismiss: () -> Unit,
    onTurnAiOn: () -> Unit,
    viewModel: DayWaysViewModel = hiltViewModel(key = "ways-${day.id}"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(day.id) { viewModel.open(planId, day.id) }
    // The window's model outlives it: what the model holds now is read, so that a way an earlier
    // opening on the same day took is not handed back before the state on the screen catches up.
    LaunchedEffect(state.taken) { viewModel.state.value.taken?.let(onTaken) }
    LaunchedEffect(state.stale) { if (viewModel.state.value.stale) onStale() }
    var only by rememberSaveable(day.id) { mutableStateOf(false) }

    ScreenDialog(onDismiss, holds = state.taking) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.plans_ways_title, formatDayDate(day.date)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).title(),
                )
                TextButton(onClick = onDismiss, enabled = !state.taking) { Text(stringResource(R.string.common_close)) }
            }
            Note(stringResource(R.string.plans_ways_intro))
            if (state.loading) {
                Note(stringResource(R.string.plans_ways_loading))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.error?.let { ErrorBanner(errorMessage(it)) }
            state.ways?.let { ways ->
                val target = formatNumber(ways.calorieTarget.roundToInt())
                Note(
                    stringResource(
                        R.string.plans_ways_now,
                        formatNumber(ways.now.calories.roundToInt()),
                        target,
                        if (ways.nowWasted == 0) stringResource(R.string.plans_ways_now_none)
                        else pluralStringResource(R.plurals.plans_ways_now_packs, ways.nowWasted, ways.nowWasted),
                    ),
                )
                ways.diary?.let { Note(stringResource(R.string.plans_ways_diary_counted, formatNumber(it.calories.roundToInt()))) }
                // Locked portions are replaced with the dishes of the way taken: said where the day holds one.
                if (day.holdsPortions) Note(stringResource(R.string.plans_ways_held))
                ListNote(day.listed)
                CookingNote(ways.cooking, only, onOnly = { only = it })
                if (ways.ways.isEmpty()) Text(stringResource(R.string.plans_ways_none), style = MaterialTheme.typography.bodyMedium)
                ways.ways.forEachIndexed { index, way ->
                    val failed = state.notTaken?.takeIf { (offer, _) -> offer == way.offer }?.second
                    Way(index, way, target, busy = state.busy, failed = failed) { viewModel.take(way.offer, together = !only && ways.cooking?.changes?.isNotEmpty() == true) }
                }

                // How asking a model went, said where the ways are and read out.
                Column(Modifier.saidAsItChanges(ways.weighed to ways.fallbackReason)) {
                    when {
                        ways.weighed -> Note(stringResource(R.string.weigh_weighed))
                        ways.fallbackReason != null -> fallbackText(ways.fallbackReason)?.let { Note(it, MaterialTheme.colorScheme.tertiary) }
                    }
                }
                if (ways.ways.isNotEmpty()) {
                    TextButton(onClick = viewModel::weigh, enabled = state.aiOn == true && !state.busy) {
                        Text(stringResource(if (state.weighing) R.string.weigh_asking else R.string.weigh_ask))
                    }
                    state.weighFailed?.let { ErrorLine(errorMessage(it)) }
                    if (state.aiOn == false) AiOffNote(onTurnAiOn) else Note(stringResource(R.string.weigh_tooltip))
                }
            }
        }
    }
}

/** One other way to fill the day: its meals, those that stay marked, what the day would hold, the packs the plan would leave, and a model's sentence on it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Way(index: Int, way: DayWay, target: String, busy: Boolean, failed: Throwable?, onTake: () -> Unit) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plans_ways_way, (index + 1).toString()), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).title())
                FilledTonalButton(onClick = onTake, enabled = !busy) { Text(stringResource(R.string.plans_ways_take)) }
            }
            // Under the button pressed: over the ways it would be out of sight.
            failed?.let { ErrorLine(errorMessage(it)) }
            way.reason?.let { AiMark(stringResource(R.string.ai_mark_weighed, it), spelledOut = true) }
            way.meals.forEach { meal ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${mealTypeLabel(meal.slot)}$DOT${meal.title}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.plans_ways_meal_energy, formatNumber(meal.calories.roundToInt())),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (meal.stays) LabelChip(stringResource(R.string.plans_ways_stays))
                }
            }
            Note(
                stringResource(
                    // On keto and low-carb, the carbohydrate the day's line says once the way is taken: less its fibre.
                    if (way.countedCarbs != null) R.string.plans_ways_day_line_less_fibre else R.string.plans_ways_day_line,
                    formatNumber(way.nutrition.calories.roundToInt()),
                    target,
                    formatNumber(way.nutrition.protein.roundToInt()),
                    formatNumber(way.nutrition.fat.roundToInt()),
                    formatNumber((way.countedCarbs ?: way.nutrition.carbs).roundToInt()),
                ),
            )
            Note(
                if (way.wasted == 0) stringResource(R.string.plans_ways_packs_none)
                else pluralStringResource(R.plurals.plans_ways_packs, way.wasted, way.wasted),
            )
        }
    }
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}
