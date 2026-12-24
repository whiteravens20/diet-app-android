// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.screens.diary.DayFigures
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * What a profile ate today against the day's target, as the server worked it out, with how many
 * changes that wait to be sent it leaves out, what the target comes from in a line under it, the way to
 * the diary ([onOpen]) and to its window that adds an entry ([onAdd]). Without a network, a day not
 * kept on the phone says so; adding works all the same.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodayCard(
    stats: DashboardViewModel.ProfileStats,
    leftOut: Int,
    offline: Boolean,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    /** Opens the camera; null where the instance offers no product, or there is no network to ask it. */
    onScan: (() -> Unit)?,
) {
    // A day read before midnight is not today's, however long the application stays open.
    val day = stats.today?.takeIf { it.date == LocalDate.now().toString() }
    // A card as every card: what the day has eaten is told by its colour on the bar and the figures (DayFigures).
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.diary_today_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            when {
                day != null -> DayFigures(day, leftOut, labelLine = false, alcoholLine = false)
                stats.todayError != null -> Text(
                    errorMessage(stats.todayError),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                offline || stats.keptOnly -> Text(
                    stringResource(R.string.diary_not_on_the_phone),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The target itself stands once, as the day's figure above (a plan's day rounds it to tens, so the two would
            // differ beside each other); a target set by hand says so first.
            stats.target?.let { target ->
                // A target that is the expenditure keeps the weight: said so, not as a deficit of nothing. Of a week with
                // training or rest days, the week's average: the day's figure above follows its kind.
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAdd) { Text(stringResource(R.string.diary_add)) }
                onScan?.let { scan -> OutlinedButton(onClick = scan) { Text(stringResource(R.string.diary_product_scan)) } }
                OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.diary_open)) }
            }
        }
    }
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
