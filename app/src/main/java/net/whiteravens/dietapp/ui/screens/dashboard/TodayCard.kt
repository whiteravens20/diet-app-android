// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.ErrorLine
import net.whiteravens.dietapp.ui.components.FIGURE_PLACE
import net.whiteravens.dietapp.ui.components.LabelNotes
import net.whiteravens.dietapp.ui.components.Reading
import net.whiteravens.dietapp.ui.components.ScaleBar
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.dayScale
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.screens.diary.MacrosInSmall
import net.whiteravens.dietapp.ui.screens.diary.Note
import net.whiteravens.dietapp.ui.screens.diary.macrosEaten
import net.whiteravens.dietapp.ui.theme.LocalEatenColors
import kotlin.math.roundToInt

/**
 * What a profile ate today against the day's target, in a figure and on the day's scale, with how many changes that wait to
 * be sent it leaves out and the limits it crosses, the macronutrients in small print, the way to the window that adds an
 * entry ([onAdd]), to the camera ([onScan]) and to the diary ([onOpen]). Without a network, a day not kept on the phone
 * says so; adding works all the same.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EatenTodayCard(
    stats: DashboardViewModel.ProfileStats,
    leftOut: Int,
    offline: Boolean,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    /** Opens the camera; null where the instance offers no product, or there is no network to ask it. */
    onScan: (() -> Unit)?,
) {
    val day = stats.dayNow
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                day != null -> {
                    val tint = LocalEatenColors.current
                    val share = if (day.target.calories > 0) (day.eaten.calories / day.target.calories).coerceIn(0.0, 1.0).toFloat() else 0f
                    Column(Modifier.saidTogether(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Reading(
                            stringResource(R.string.dashboard_eaten_today, FIGURE_PLACE, formatNumber(day.target.calories.roundToInt())),
                            figure = formatNumber(day.eaten.calories.roundToInt()).let { if (day.estimated) "≈ $it" else it },
                            figureColor = tint.color,
                            wordsColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ScaleBar(dayScale(day.eaten.calories, day.target.calories), fill = tint.color, line = tint.line, thick = true, progress = share)
                    }
                    MacrosInSmall(macrosEaten(day))
                    LabelNotes(day.labelNotes)
                    if (leftOut > 0) Note(pluralStringResource(R.plurals.diary_sum_leaves_out, leftOut, leftOut))
                }
                stats.todayError != null -> ErrorLine(errorMessage(stats.todayError))
                offline || stats.keptOnly -> Note(stringResource(R.string.diary_not_on_the_phone))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onAdd) { Text(stringResource(R.string.diary_add)) }
                onScan?.let { scan -> TextButton(onClick = scan) { Text(stringResource(R.string.diary_product_scan)) } }
                TextButton(onClick = onOpen) { Text(stringResource(R.string.diary_open)) }
            }
        }
    }
}

/** What the day's target comes from: the expenditure, what the target takes from it or adds, and over how many meals. */
@Composable
internal fun TargetLine(stats: DashboardViewModel.ProfileStats) {
    val target = stats.target ?: return
    // A target that is the expenditure keeps the weight: said so, not as a deficit of nothing. Of a week with training or
    // rest days, the week's average: the day's figure follows its kind.
    val average = stats.profile.weekHasKinds
    val gap = when (val kept = targetGap(target.dailyDeficit)) {
        is TargetGap.Surplus -> stringResource(
            if (average) R.string.dashboard_figures_surplus_average else R.string.dashboard_figures_surplus,
            formatNumber(kept.kcal),
        )
        is TargetGap.Deficit -> stringResource(
            if (average) R.string.dashboard_figures_deficit_average else R.string.dashboard_figures_deficit,
            formatNumber(kept.kcal),
        )
        TargetGap.Keep -> stringResource(R.string.dashboard_figures_keep)
    }
    Text(
        stringResource(
            when {
                // A target the grams that stand come to says so; one typed beside them is typed.
                target.grams?.difference == 0 -> R.string.dashboard_figures_grams
                target.source == "manual_override" -> R.string.dashboard_figures_manual
                else -> R.string.dashboard_figures
            },
            formatNumber(target.maintenance.roundToInt()),
            gap,
            pluralStringResource(R.plurals.dashboard_figures_meals, stats.profile.mealCount, formatNumber(stats.profile.mealCount)),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What a profile's target takes from its expenditure, by the whole kcal: a deficit, a surplus, or the weight kept. */
internal sealed interface TargetGap {
    data class Deficit(val kcal: Int) : TargetGap
    data class Surplus(val kcal: Int) : TargetGap
    data object Keep : TargetGap
}

/** The gap of a target below its expenditure, [dailyDeficit] kcal a day: none once it rounds to nothing. */
internal fun targetGap(dailyDeficit: Double): TargetGap {
    val kcal = dailyDeficit.roundToInt()
    return when {
        kcal < 0 -> TargetGap.Surplus(-kcal)
        kcal == 0 -> TargetGap.Keep
        else -> TargetGap.Deficit(kcal)
    }
}
