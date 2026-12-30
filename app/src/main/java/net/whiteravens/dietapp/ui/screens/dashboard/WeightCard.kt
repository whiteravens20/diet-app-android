// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.WeightPoint
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.refusalText
import net.whiteravens.dietapp.ui.common.weightLabel
import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.ErrorLine
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.LineOfFigures
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.components.TakeBackLast
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.unsaid
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.screens.dashboard.DashboardViewModel.WeightProblem
import net.whiteravens.dietapp.ui.screens.profiles.FormField
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import net.whiteravens.dietapp.ui.theme.ChartAmber
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The weights a profile logged, as the web's card keeps them: today's weight typed in the account's
 * unit and logged, the last one taken back once it is confirmed, and ninety days of them as a chart
 * with the mean of each seven days and a line at the weight the profile works towards, where it
 * names one. The API keeps kilograms, and says the days and their means. The last weight [waiting]
 * to be sent says so; the chart has it once it is sent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeightCard(
    stats: DashboardViewModel.ProfileStats,
    waiting: Boolean,
    unit: WeightUnit,
    log: DashboardViewModel.WeightLog,
    onType: (String) -> Unit,
    onLog: () -> Unit,
    onRemoveLatest: () -> Unit,
    /** The weight as it stands is a line, and the rest unfolds under it, unfolded at first where [opened]. */
    opened: Boolean = false,
) {
    val profile = stats.profile
    val zone = ZoneId.systemDefault()
    // The API answers the newest first, so the first is the one taken back.
    val latest = stats.weights?.firstOrNull()
    val latestWeight = latest?.let { weightLabel(it.kg, unit.code) }.orEmpty()
    val latestDate = latest?.let { formatDate(it.recordedAt.atZone(zone).toLocalDate().toString()) }.orEmpty()
    var confirming by rememberSaveable { mutableStateOf(false) }

    if (confirming && latest != null) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            text = { Text(stringResource(R.string.weight_remove_latest_confirm, latestWeight, latestDate)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onRemoveLatest()
                    },
                ) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    var open by rememberSaveable { mutableStateOf(opened) }
    // A reminder that leads here opens it, and it stays open once the reminder is done with.
    LaunchedEffect(opened) { if (opened) open = true }
    AppCard {
        val registered = weightLabel(profile.weightKg, unit.code)
        NameAndTrail(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).folds(open) { open = it },
            name = { LineOfFigures(stringResource(R.string.weight_line_title), latestWeight.ifEmpty { registered }) },
        ) { FoldArrow(open, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        FoldBody(open, spacing = 12.dp) {
            FormField(
                value = log.typed,
                onValueChange = onType,
                label = stringResource(R.string.weight_today, unit.code),
                placeholder = formatNumber(unit.shownToOne(profile.weightKg), 1),
                hint = profile.targetWeightKg?.let { stringResource(R.string.weight_target_hint, registered, weightLabel(it, unit.code)) }
                    ?: stringResource(R.string.weight_reference_hint, registered),
                problem = when (val problem = log.problem) {
                    WeightProblem.NotANumber -> stringResource(R.string.refusal_not_a_number)
                    is WeightProblem.Refused -> refusalText(problem.refusal, unit.refusalBound)
                    else -> null
                },
                keyboardType = KeyboardType.Decimal,
            )
            when (val problem = log.problem) {
                is WeightProblem.LogFailed -> Failure("${stringResource(R.string.weight_log_failed)} ${errorMessage(problem.error)}")
                is WeightProblem.RemoveFailed -> Failure("${stringResource(R.string.weight_remove_failed)} ${errorMessage(problem.error)}")
                else -> Unit
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = onLog, enabled = !log.logging && log.typed.isNotBlank()) {
                    Text(stringResource(if (log.logging) R.string.weight_logging else R.string.weight_log))
                }
                if (latest != null) {
                    TakeBackLast(
                        label = stringResource(R.string.weight_remove_latest),
                        which = stringResource(R.string.weight_remove_latest_label, latestWeight, latestDate),
                        onClick = { confirming = true },
                        enabled = !log.removing,
                        // The entry just written, which nothing else on the card names.
                        modifier = Modifier.saidAsItChanges(latestWeight to latestDate),
                    )
                    if (waiting) WaitingMark()
                }
            }

            val days = stats.days
            when {
                stats.weightsError != null -> {
                    ErrorLine(stringResource(R.string.weight_read_failed), style = MaterialTheme.typography.bodyMedium)
                    Text(errorMessage(stats.weightsError), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // A trend is drawn from two weights on: one is a point, which says nothing a line of words does not.
                days == null || days.size < 2 -> Text(
                    stringResource(R.string.weight_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> WeightChart(points = days, targetKg = profile.targetWeightKg, unit = unit)
            }
        }
    }
}

@Composable
private fun Failure(said: String) = ErrorLine(said)

/**
 * The weights in the account's unit, a day to a step: what was logged as a thin line with dots, the
 * mean of the seven days that end with each day as a thicker one, and a dashed line across at
 * [targetKg], the weight the profile works towards, where it names one. The same days are said in
 * words to whoever does not see the chart.
 */
@Composable
private fun WeightChart(points: List<WeightPoint>, targetKg: Double?, unit: WeightUnit) {
    val logged = MaterialTheme.colorScheme.onSurfaceVariant
    val mean = MaterialTheme.colorScheme.primary
    val line = ChartAmber
    val edge = MaterialTheme.colorScheme.outlineVariant
    val values = points.flatMap { listOf(unit.shown(it.kg), unit.shown(it.mean)) } + listOfNotNull(targetKg?.let { unit.shown(it) })
    // Room above and below the weights, whole units at both ends, so that a steady weight is not drawn along an edge.
    val room = maxOf((values.max() - values.min()) * 0.1, 0.5)
    val bottom = floor(values.min() - room)
    val top = ceil(values.max() + room)
    val said = points.map { point ->
        stringResource(R.string.weight_chart_point, formatDate(point.date.toString()), weightLabel(point.kg, unit.code), weightLabel(point.mean, unit.code))
    }.joinToString("; ")

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // The chart says its weights itself: its scale, its ends and its keys are for the eye.
        Column(Modifier.height(CHART_HEIGHT).unsaid(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(formatNumber(top), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatNumber(bottom), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(CHART_HEIGHT)
                .semantics { contentDescription = said },
        ) {
            val inset = 4.dp.toPx()
            val width = size.width - 2 * inset
            fun x(index: Int) = inset + if (points.size == 1) width / 2 else width * index / (points.size - 1)
            val span = top - bottom
            fun y(kg: Double): Float {
                val fromTop = top - unit.shown(kg)
                return (fromTop / span * size.height).toFloat()
            }
            drawLine(edge, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            drawLine(edge, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (targetKg != null) {
                drawLine(line, Offset(0f, y(targetKg)), Offset(size.width, y(targetKg)), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
            fun through(of: (WeightPoint) -> Double) = Path().apply {
                points.forEachIndexed { index, point -> if (index == 0) moveTo(x(index), y(of(point))) else lineTo(x(index), y(of(point))) }
            }
            drawPath(through { it.kg }, logged, style = Stroke(width = 1.dp.toPx()))
            points.forEachIndexed { index, point -> drawCircle(logged, radius = 2.dp.toPx(), center = Offset(x(index), y(point.kg))) }
            drawPath(through { it.mean }, mean, style = Stroke(width = 2.5.dp.toPx()))
        }
    }
    Row(Modifier.unsaid()) {
        Text(formatDate(points.first().date.toString()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (points.size > 1) Text(formatDate(points.last().date.toString()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FlowRow(Modifier.unsaid(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Key(logged, stringResource(R.string.weight_series_entry), thickness = 1, dashed = false)
        Key(mean, stringResource(R.string.weight_series_mean), thickness = 3, dashed = false)
        if (targetKg != null) Key(line, stringResource(R.string.weight_target_label), thickness = 2, dashed = true)
    }
}

/** A key of the chart: the line a colour, a thickness or a dash stands for. */
@Composable
private fun Key(color: Color, label: String, thickness: Int, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp)) {
            drawLine(
                color,
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                strokeWidth = thickness.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())) else null,
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val CHART_HEIGHT = 180.dp
