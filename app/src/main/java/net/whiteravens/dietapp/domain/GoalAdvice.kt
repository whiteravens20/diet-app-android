// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** The paces of loss, slowest first, as the preview gives what each comes to: none at all, then the four in kilograms a week. */
val PACES_OF_LOSS: List<String?> = listOf(null, "0.25", "0.5", "0.75", "1.0")

/**
 * What the day a profile wants to weigh its target weight by asks of its pace: the day gone ([Passed]); what a week has
 * to lose to get there, where the pace sets no target, a target typed by hand or grams that stand ([Needs]); the slowest
 * pace that gets there ([Pace]); or, where no pace a plan keeps gets there, the fastest of them and the day it reaches
 * the target weight around ([TooNear]), without what a week would have to lose for the day itself. `chosen` says that
 * the pace the form holds loses as much already: nothing is offered then.
 */
sealed interface GoalAdvice {
    data object Passed : GoalAdvice

    data class Needs(val neededKg: Double) : GoalAdvice

    data class Pace(val neededKg: Double, val pace: String, val lossKg: Double, val chosen: Boolean) : GoalAdvice

    data class TooNear(val neededKg: Double?, val pace: String, val lossKg: Double, val reachedOn: LocalDate, val chosen: Boolean) : GoalAdvice
}

/** What the hundredths of a kilogram a pace is said in leave aside. */
private const val ROUNDING_KG = 1e-9

/**
 * What the day of the target weight asks of the pace, as the form holds them: [paces] is what each pace of
 * [PACES_OF_LOSS] comes to for the body (the preview's, with every limit of a plan in it: a quarter of maintenance, 1 %
 * of the weight a week, the lowest target, the pace held from 65), null while it is not known; [paceSets] says whether
 * the pace sets the calorie target. Nothing where there is nothing to say: no day, no target weight under the weight, or
 * no pace that loses for this body (under 18, underweight, maintenance under the lowest target).
 */
fun goalAdvice(
    weightKg: Double?,
    targetKg: Double?,
    by: LocalDate?,
    today: LocalDate,
    paces: List<CalorieTarget>?,
    paceSets: Boolean,
    chosen: String?,
): GoalAdvice? {
    if (by == null || weightKg == null || targetKg == null || weightKg <= targetKg) return null
    val days = ChronoUnit.DAYS.between(today, by)
    if (days < 0) return GoalAdvice.Passed
    val toLose = weightKg - targetKg
    val neededKg = if (days > 0) toLose * 7 / days else null
    if (!paceSets) return neededKg?.let { GoalAdvice.Needs(it) }
    if (paces == null) return null
    // The paces that lose, slowest first.
    val losing = PACES_OF_LOSS.mapIndexedNotNull { index, pace ->
        val loss = paces.getOrNull(index)?.weeklyLossKg ?: 0.0
        if (pace != null && loss > 0) pace to loss else null
    }
    if (losing.isEmpty()) return null
    val chosenLoss = paces.getOrNull(PACES_OF_LOSS.indexOf(chosen))?.weeklyLossKg ?: 0.0
    val enough = neededKg?.let { needed -> losing.firstOrNull { (_, loss) -> loss + ROUNDING_KG >= needed } }
    if (enough != null && neededKg != null) {
        return GoalAdvice.Pace(neededKg, pace = enough.first, lossKg = enough.second, chosen = chosenLoss == enough.second)
    }
    // The fastest a plan keeps, as the slowest pace that loses as much: from 65 the faster ones count as it.
    val most = losing.maxOf { it.second }
    val fastest = losing.first { it.second == most }
    return GoalAdvice.TooNear(
        neededKg,
        pace = fastest.first,
        lossKg = most,
        reachedOn = today.plusDays(ceil(toLose / most * 7).toLong()),
        chosen = chosenLoss == most,
    )
}
