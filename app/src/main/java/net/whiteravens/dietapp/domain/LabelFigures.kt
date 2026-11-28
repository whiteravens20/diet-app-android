// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

/** Fibre, sugars, salt and saturated fat, in the order they are shown. */
enum class LabelNutrient(val code: String) {
    FIBER("fiber"),
    SUGARS("sugars"),
    SALT("salt"),
    SATURATED_FAT("saturatedFat");

    companion object {
        fun of(code: String): LabelNutrient? = entries.firstOrNull { it.code == code }
    }
}

/** A figure of one of them, in grams: [atLeast] where a part of what it sums gives none. */
data class LabelFigure(val grams: Double, val atLeast: Boolean)

/**
 * Fibre, sugars, salt and saturated fat of a serving, a meal or a day, as the API worked them out
 * and rounded them; null where nothing of it gives the figure.
 */
data class LabelTotals(
    val fiber: LabelFigure?,
    val sugars: LabelFigure?,
    val salt: LabelFigure?,
    val saturatedFat: LabelFigure?,
) {
    operator fun get(nutrient: LabelNutrient): LabelFigure? = when (nutrient) {
        LabelNutrient.FIBER -> fiber
        LabelNutrient.SUGARS -> sugars
        LabelNutrient.SALT -> salt
        LabelNutrient.SATURATED_FAT -> saturatedFat
    }

    /** A figure of [nutrients] that is at least so much: a part of what it sums gives none. */
    fun anyAtLeast(nutrients: List<LabelNutrient> = LabelNutrient.entries): Boolean = nutrients.any { this[it]?.atLeast == true }

    /** A figure of [nutrients] nothing of it gives. */
    fun anyUnknown(nutrients: List<LabelNutrient> = LabelNutrient.entries): Boolean = nutrients.any { this[it] == null }
}

/** What a profile allows or aims at of them, in grams a day; null where it sets nothing. */
data class LabelLimits(
    val saltAtMost: Double? = null,
    val fiberAtLeast: Double? = null,
    val saturatedFatAtMost: Double? = null,
    val sugarsAtMost: Double? = null,
) {
    operator fun get(limit: LabelLimit): Double? = when (limit) {
        LabelLimit.SALT_AT_MOST -> saltAtMost
        LabelLimit.FIBER_AT_LEAST -> fiberAtLeast
        LabelLimit.SATURATED_FAT_AT_MOST -> saturatedFatAtMost
        LabelLimit.SUGARS_AT_MOST -> sugarsAtMost
    }

    fun with(limit: LabelLimit, grams: Double?): LabelLimits = when (limit) {
        LabelLimit.SALT_AT_MOST -> copy(saltAtMost = grams)
        LabelLimit.FIBER_AT_LEAST -> copy(fiberAtLeast = grams)
        LabelLimit.SATURATED_FAT_AT_MOST -> copy(saturatedFatAtMost = grams)
        LabelLimit.SUGARS_AT_MOST -> copy(sugarsAtMost = grams)
    }
}

/**
 * A limit a profile can set, in the order the profile shows them, by its name in the API ([key]): where a turned-on one starts for
 * everybody (salt of the WHO, fibre of the EFSA, saturated fat and sugars of the reference intakes
 * on EU labels) and the least and the most the API takes, as packages/shared `LABEL_LIMIT_STARTS`
 * and `LABEL_LIMIT_BOUNDS` say. Saturated fat starts at a tenth of the profile's target where it is
 * known ([startFor]).
 */
enum class LabelLimit(val key: String, private val start: Double, val min: Double, val max: Double) {
    SALT_AT_MOST(key = "saltAtMost", start = 5.0, min = 1.0, max = 20.0),
    FIBER_AT_LEAST(key = "fiberAtLeast", start = 25.0, min = 5.0, max = 80.0),
    SATURATED_FAT_AT_MOST(key = "saturatedFatAtMost", start = 20.0, min = 5.0, max = 100.0),
    SUGARS_AT_MOST(key = "sugarsAtMost", start = 90.0, min = 10.0, max = 300.0),
    ;

    /**
     * Where this limit starts once turned on, for a profile whose daily target is [targetKcal], as
     * packages/shared `labelLimitStart` says: saturated fat at a tenth of the target's energy, as the
     * WHO advises, in whole grams inside its bounds; every other limit, and saturated fat where no
     * target is known, where it starts for everybody.
     */
    fun startFor(targetKcal: Double?): Double =
        if (this != SATURATED_FAT_AT_MOST || targetKcal == null || targetKcal <= 0) {
            start
        } else {
            Math.round(targetKcal * SATURATED_FAT_SHARE / KCAL_FAT).toDouble().coerceIn(min, max)
        }
}

/** The share of a day's energy the WHO advises saturated fat to stay under. */
private const val SATURATED_FAT_SHARE = 0.1

/** A limit of the profile that a day crosses: [atMost] for a most, else a least, and what the day comes to. */
data class LabelLimitNote(val nutrient: LabelNutrient, val atMost: Boolean, val limit: Double, val figure: LabelFigure)
