// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.OverviewDay
import net.whiteravens.dietapp.domain.PlanOverview
import net.whiteravens.dietapp.domain.Share
import net.whiteravens.dietapp.ui.common.CarbsStanding
import net.whiteravens.dietapp.ui.common.KindStanding
import net.whiteravens.dietapp.ui.common.carbsName
import net.whiteravens.dietapp.ui.common.carbsStanding
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDates
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.formatPercent
import net.whiteravens.dietapp.ui.common.kindStanding
import net.whiteravens.dietapp.ui.common.ofDay
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.ErrorLine
import net.whiteravens.dietapp.ui.components.Folded
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.growingCard
import net.whiteravens.dietapp.ui.screens.plans.planSummary
import net.whiteravens.dietapp.ui.theme.LocalEatenColors
import java.time.LocalDate
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.fillApart
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.components.unsaid

/**
 * What the plan a profile is living by comes to, as the web's card says it, in what changes while it
 * runs: what a day of it holds against what it aims at, how much of what was due is eaten, how far the
 * shopping is, its macronutrients, and its days side by side where they differ. Read-only: every figure
 * is the API's. A profile with no plan is offered to make one ([onNewPlan]); a plan opens on [onOpen].
 */
@Composable
internal fun PlanOverviewCard(overview: PlanOverview?, failed: Throwable?, onOpen: (planId: String, card: GrowingCard?) -> Unit, onNewPlan: () -> Unit) {
    // The plan's card grows into the plan's screen that "Otwórz plan" opens, under the plan's name there: the card has none.
    val card = overview?.let { growingCard(it.planId, planSummary(it.durationDays, it.dietType)) }
    AppCard(grows = card) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                failed != null -> {
                    ErrorLine(stringResource(R.string.overview_failed), style = MaterialTheme.typography.bodyMedium)
                    Text(errorMessage(failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                overview == null -> {
                    Text(stringResource(R.string.overview_none), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
                    Text(stringResource(R.string.overview_none_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton(onClick = onNewPlan) { Text(stringResource(R.string.overview_none_cta)) }
                }
                else -> Overview(overview, onOpen = { onOpen(overview.planId, card) }, onNewPlan = onNewPlan)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Overview(overview: PlanOverview, onOpen: () -> Unit, onNewPlan: () -> Unit) {
    val first = LocalDate.parse(overview.startDate)
    val last = first.plusDays(overview.durationDays - 1L)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(
                when (overview.status) {
                    "upcoming" -> R.string.overview_title_upcoming
                    "past" -> R.string.overview_title_past
                    else -> R.string.overview_title_active
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.title(),
        )
        Text(
            stringResource(R.string.overview_span, formatDates(first.toString(), last.toString()), dietTypeLabel(overview.dietType)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val past = overview.status == "past"
    // Making a plan is here, where the plan stands: the next one first where this one has ended.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (past) FilledTonalButton(onClick = onNewPlan) { Text(stringResource(R.string.overview_none_cta)) }
        OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.overview_open)) }
        if (!past) TextButton(onClick = onNewPlan) { Text(stringResource(R.string.overview_new_plan)) }
    }
    // A plan ended with no other after it is folded to its line: its figures are the past's.
    if (past) {
        var unfolded by rememberSaveable { mutableStateOf(false) }
        Folded(stringResource(R.string.overview_details), open = unfolded, onOpen = { unfolded = it }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Details(overview) }
        }
    } else {
        Details(overview)
    }
}

/** What the plan comes to: its figures, its macronutrients and its days. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(overview: PlanOverview) {

    val shopping = overview.shoppingLists > 0
    Figures(
        listOf(
            Figure(
                stringResource(R.string.overview_energy),
                stringResource(R.string.overview_energy_value, formatNumber(overview.energy.roundToInt())),
                stringResource(R.string.overview_energy_hint, formatNumber(overview.energyTarget.roundToInt())),
            ),
            // Nothing was due before the first day of a plan: there is no share to name yet.
            if (overview.eaten.of == 0) Figure(stringResource(R.string.overview_eaten), "—", stringResource(R.string.overview_eaten_not_yet_hint), eaten = true)
            else Figure(stringResource(R.string.overview_eaten), formatPercent(overview.eaten.part), stringResource(R.string.overview_eaten_hint, formatNumber(overview.eaten.meals), meals(overview.eaten)), eaten = true),
            if (!shopping) Figure(stringResource(R.string.overview_shopping), "—", stringResource(R.string.overview_shopping_none_hint))
            else Figure(
                stringResource(R.string.overview_shopping),
                formatPercent(if (overview.shoppingEntries == 0) 0.0 else overview.shoppingTicked.toDouble() / overview.shoppingEntries),
                stringResource(
                    R.string.overview_shopping_hint,
                    formatNumber(overview.shoppingTicked),
                    pluralStringResource(R.plurals.overview_entries, overview.shoppingEntries, overview.shoppingEntries),
                ),
            ),
        ),
    )

    Text(stringResource(R.string.overview_macros), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
    // Each macro by its kind, as the profile keeps them now.
    val kinds = overview.macroKinds.ofDay(overview.macrosTarget.carbsFloor)
    listOf(
        Triple(R.string.macro_protein, overview.macros.protein, overview.macrosTarget.protein),
        Triple(R.string.macro_fat, overview.macros.fat, overview.macrosTarget.fat),
        // Against a diet's band, the carbohydrate it counts: less its fibre on keto and low-carb, named so; its bar too.
        Triple(R.string.macro_carbs, overview.countedCarbs ?: overview.macros.carbs, overview.macrosTarget.carbs),
    ).forEach { (name, planned, target) ->
        // On a diet whose carbohydrate is a ceiling, carbohydrate reads as the diet's band, its target as the ceiling.
        val floor = overview.macrosTarget.carbsFloor.takeIf { name == R.string.macro_carbs }
        val share = if (target <= 0.0) 0f else (planned / target).toFloat().coerceIn(0f, 1f)
        // Read out as one: the macronutrient and its amount against its target.
        Column(Modifier.saidTogether(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // The name at the start and its amount at the end; where a large font leaves no room beside it, the amount
            // goes under the name, so that neither is squeezed into a column that cuts its words.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (name == R.string.macro_carbs) carbsName(name, lessFibre = overview.countedCarbs != null) else stringResource(name),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    when {
                        floor == null -> {
                            val kind = when (name) {
                                R.string.macro_protein -> kinds.protein
                                R.string.macro_fat -> kinds.fat
                                else -> kinds.carbs
                            }
                            val standing = kindStanding(planned, target, kind)
                            stringResource(
                                when {
                                    kind == MacroKinds.LEAST && standing == KindStanding.UNDER -> R.string.overview_macro_least_under
                                    kind == MacroKinds.LEAST -> R.string.overview_macro_least
                                    kind == MacroKinds.MOST && standing == KindStanding.OVER -> R.string.overview_macro_ceiling_over
                                    kind == MacroKinds.MOST -> R.string.overview_macro_ceiling
                                    else -> R.string.overview_macro_value
                                },
                                formatNumber(planned.roundToInt()),
                                formatNumber(target.roundToInt()),
                            )
                        }
                        floor > 0 -> stringResource(
                            when (carbsStanding(planned, target, floor)) {
                                CarbsStanding.OVER -> R.string.overview_macro_band_over
                                CarbsStanding.UNDER -> R.string.overview_macro_band_under
                                CarbsStanding.IN -> R.string.overview_macro_band
                            },
                            formatNumber(planned.roundToInt()),
                            formatNumber(floor.roundToInt()),
                            formatNumber(target.roundToInt()),
                        )
                        else -> stringResource(
                            if (carbsStanding(planned, target, floor) == CarbsStanding.OVER) R.string.overview_macro_ceiling_over else R.string.overview_macro_ceiling,
                            formatNumber(planned.roundToInt()),
                            formatNumber(target.roundToInt()),
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The bar is full at the target, or at the ceiling with the band drawn under it; what the plan holds beyond it does
            // not make it longer. It says nothing of its own: full, it would name a share less than the plan holds.
            if (floor == null) {
                LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().unsaid())
            } else {
                BandBar(share = share, from = if (target <= 0.0) 0f else (floor / target).toFloat().coerceIn(0f, 1f))
            }
        }
    }

    // A chart of days that hold the same says nothing: drawn where they differ, set apart from the macronutrients above
    // it by a line.
    if (daysDiffer(overview.days)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(R.string.overview_days), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
        DaysChart(overview.days)
    }
}

/**
 * Whether a plan's days differ enough for a chart of them to say something: a day skipped, targets of their own, or
 * what the days hold apart by a twentieth of the target they aim at on average.
 */
internal fun daysDiffer(days: List<OverviewDay>): Boolean {
    if (days.any { it.skipped }) return true
    if (days.map { it.target }.distinct().size > 1) return true
    if (days.size < 2) return false
    val held = days.map { it.calories }
    return held.max() - held.min() >= days.sumOf { it.target } / days.size / 20
}

/** A bar full at a ceiling, [share] of it filled, with the band of a diet from [from] of it up to the ceiling drawn under the fill. */
@Composable
private fun BandBar(share: Float, from: Float) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(shape)
            .background(fillApart()),
    ) {
        Box(Modifier.fillMaxWidth(1f - from).fillMaxHeight().align(Alignment.CenterEnd).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
        Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.primary))
    }
}

/**
 * A figure of the plan's card: what it is, what it comes to and how to read it; an [eaten] one, what of the plan is
 * eaten, its figure in the colour of the day's eaten.
 */
private data class Figure(val label: String, val value: String, val hint: String, val eaten: Boolean = false)

/**
 * The figures one under another, each in a box of its own as wide as the card: three of them two to a row
 * left the last alone in its row (as the web on a phone).
 */
@Composable
private fun Figures(figures: List<Figure>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        figures.forEach { figure ->
            val tint = LocalEatenColors.current
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().saidTogether(),
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(figure.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        figure.value,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (figure.eaten) tint.color else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(figure.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** How many meals a share is of, counted in the language's own forms. */
@Composable
private fun meals(share: Share): String = pluralStringResource(R.plurals.overview_meals, share.of, share.of)

/**
 * The days of a plan side by side: what each holds as a bar, and what each aims at as a dashed line
 * across it; a skipped day is a gap. The same days are said in words to whoever does not see it.
 */
@Composable
private fun DaysChart(days: List<OverviewDay>) {
    if (days.isEmpty()) return
    val bar = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    val base = MaterialTheme.colorScheme.outlineVariant
    val skipped = stringResource(R.string.plans_skipped)
    val said = days.map { day ->
        "${formatDayDate(day.date)}: " +
            if (day.skipped) skipped else stringResource(R.string.overview_day_of, formatNumber(day.calories.roundToInt()), formatNumber(day.target.roundToInt()))
    }.joinToString("; ")
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = said },
    ) {
        val top = days.filterNot { it.skipped }.maxOfOrNull { maxOf(it.calories, it.target) }?.times(1.1) ?: return@Canvas
        if (top <= 0.0) return@Canvas
        val slot = size.width / days.size
        val width = (slot * 0.6f).coerceAtMost(36.dp.toPx())
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
        drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
        days.forEachIndexed { index, day ->
            if (day.skipped) return@forEachIndexed
            val left = index * slot
            val height = (day.calories / top * size.height).toFloat()
            drawRoundRect(bar, topLeft = Offset(left + (slot - width) / 2, size.height - height), size = Size(width, height), cornerRadius = CornerRadius(3.dp.toPx()))
            val y = (size.height - day.target / top * size.height).toFloat()
            drawLine(line, Offset(left, y), Offset(left + slot, y), strokeWidth = 2.dp.toPx(), pathEffect = dash)
        }
    }
    // The chart says its days itself: its ends and its keys are for the eye.
    Row(Modifier.unsaid()) {
        Text(formatDayDate(days.first().date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (days.size > 1) Text(formatDayDate(days.last().date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(Modifier.unsaid(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Key(bar, stringResource(R.string.overview_series_planned), dashed = false)
        Key(line, stringResource(R.string.overview_series_target), dashed = true)
    }
}

/** A key of the chart: what a colour, or a dashed line, stands for. */
@Composable
private fun Key(color: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(width = 14.dp, height = 10.dp)) {
            Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
                if (dashed) drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
                else drawRect(color)
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
