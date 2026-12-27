// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import java.time.LocalDate

/** The days of a week in sum. */
const val WEEK_DAYS = 7

/** The water of a week: the [counted] days that hold some, their average, the target a day, and how many reached it. */
data class WeekWater(val counted: Int, val averageMl: Int?, val target: Int?, val reached: Int)

/**
 * Where a profile's weights lead: the pace a week of the fitted line, the weight worked towards, the day it is reached
 * or that it is reached later than a day is named for ([targetOutOfSight]), the day the profile wants to weigh it by,
 * and how many weeks before that day the line gets there (negative after).
 */
data class WeightTrend(
    val kgPerWeek: Double?,
    val targetKg: Double?,
    val reachesTargetOn: LocalDate?,
    val targetOutOfSight: Boolean = false,
    val targetBy: LocalDate? = null,
    val weeksBeforeTargetBy: Int? = null,
)

/**
 * What the diary and the weights say of what a profile really uses ([estimate], kcal a day) against
 * the formula's [maintenance], and the [correction] of the target proposed or kept: [state] is
 * `too_little`, `too_fast`, `near`, `proposed`, `later` or `kept`.
 */
data class Expenditure(
    val state: String,
    val estimate: Int?,
    val maintenance: Int,
    val correction: Int?,
    val target: Int,
    val targetCorrected: Int?,
    /** The correction would take the target lower than the engine lets it go, and it stops there. */
    val held: Boolean = false,
    /** How much the fitted weight changed a week, in kg, falling below zero; null where none was fitted. */
    val kgPerWeek: Double? = null,
) {
    /** A correction is proposed, with what it comes of. */
    val proposed: Boolean get() = state == "proposed" && estimate != null && correction != null

    /** The weight changes too fast to go by: nothing is proposed, and the card says so. */
    val tooFast: Boolean get() = state == "too_fast" && kgPerWeek != null
}

/**
 * A profile's week in sum, [from] to [to]: what its [counted] days ate on average against their
 * targets, how many came within a tenth of them, the [empty] days no average counts, what the
 * days drank and where the weight leads.
 */
data class WeekSummary(
    val from: LocalDate,
    val to: LocalDate,
    val counted: Int,
    val empty: Int,
    val eaten: Nutrition?,
    /** The same days' carbohydrate as their diet counts it, on average. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val eatenCountedCarbs: Double? = null,
    val target: Nutrition?,
    /** How the macros are judged: the kinds of the week's last day; null for aims alone. */
    val kinds: MacroKinds? = null,
    val withinTarget: Int,
    /** What the days drank; null for a profile that does not track water. */
    val water: WeekWater?,
    val weight: WeightTrend,
)
