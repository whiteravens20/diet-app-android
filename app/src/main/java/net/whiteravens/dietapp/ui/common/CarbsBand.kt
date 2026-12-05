// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import net.whiteravens.dietapp.R
import kotlin.math.roundToInt
import net.whiteravens.dietapp.domain.MacroKinds

/**
 * A day's [carbs] against what it aims at, as a line of its macronutrients says it: on a diet whose
 * carbohydrate is a ceiling (low-carb, keto; [floor] not null) against the diet's band, from [floor] up
 * to [ceiling], or below [ceiling] alone where the floor is none; elsewhere against its target [ceiling].
 * Where the instance counts the day's carbohydrate less its fibre ([counted]), that figure is held against
 * the band and named so; without it, as from an instance that does not say it, all of it under its own name.
 */
@Composable
internal fun carbsAgainst(carbs: Double, counted: Double?, ceiling: Double, floor: Double?, kind: String = MacroKinds.AIM): String {
    val shown = counted ?: carbs
    val grams = formatNumber(shown.roundToInt())
    val most = formatNumber(ceiling.roundToInt())
    val standing = carbsStanding(shown, ceiling, floor)
    val lessFibre = counted != null
    return when {
        // Without a band, a most the profile keeps judges it as a ceiling does: over it, or within it.
        floor == null && kind == MacroKinds.MOST -> stringResource(
            when {
                kindStanding(shown, ceiling, kind) != KindStanding.OVER -> if (lessFibre) R.string.macros_carbs_less_fibre_ceiling else R.string.macros_carbs_ceiling
                lessFibre -> R.string.macros_carbs_less_fibre_ceiling_over
                else -> R.string.macros_carbs_ceiling_over
            },
            grams,
            most,
        )
        floor == null -> stringResource(R.string.macros_carbs_of, grams, most)
        floor > 0 -> stringResource(
            when (standing) {
                CarbsStanding.OVER -> if (lessFibre) R.string.macros_carbs_less_fibre_band_over else R.string.macros_carbs_band_over
                CarbsStanding.UNDER -> if (lessFibre) R.string.macros_carbs_less_fibre_band_under else R.string.macros_carbs_band_under
                CarbsStanding.IN -> if (lessFibre) R.string.macros_carbs_less_fibre_band else R.string.macros_carbs_band
            },
            grams,
            formatNumber(floor.roundToInt()),
            most,
        )
        else -> stringResource(
            when {
                standing == CarbsStanding.OVER -> if (lessFibre) R.string.macros_carbs_less_fibre_ceiling_over else R.string.macros_carbs_ceiling_over
                else -> if (lessFibre) R.string.macros_carbs_less_fibre_ceiling else R.string.macros_carbs_ceiling
            },
            grams,
            most,
        )
    }
}

/**
 * The name of carbohydrate where its figure stands alone, in a grid or a legend: less its fibre where the figure
 * is ([lessFibre]), else the [name] it has there.
 */
@Composable
internal fun carbsName(name: Int, lessFibre: Boolean): String = stringResource(if (lessFibre) R.string.carbs_less_fibre else name)

/** Where an amount of carbohydrate stands against the band of its diet, in the whole grams it is shown in. */
internal enum class CarbsStanding { OVER, UNDER, IN }

/**
 * Whether [carbs] is over the band's [ceiling], under its [floor] or in it, rounded as they are shown; [IN][CarbsStanding.IN]
 * on a diet without a band ([floor] null), whose target is no band to stand against.
 */
internal fun carbsStanding(carbs: Double, ceiling: Double, floor: Double?): CarbsStanding {
    if (floor == null) return CarbsStanding.IN
    val grams = carbs.roundToInt()
    return when {
        grams > ceiling.roundToInt() -> CarbsStanding.OVER
        grams < floor.roundToInt() -> CarbsStanding.UNDER
        else -> CarbsStanding.IN
    }
}

/**
 * Fat beside a band of carbohydrate: from what protein and the band's ceiling leave ([fat]) up to what protein and its
 * floor leave ([fatCeiling]), where the two differ in whole grams, the dash held to the number after it; the fat alone
 * elsewhere. Numbers as [number] writes them.
 */
internal fun fatRange(fat: Double, fatCeiling: Double?, number: (Int) -> String): String {
    val low = fat.roundToInt()
    val high = fatCeiling?.roundToInt()
    return if (high != null && high > low) "${number(low)}\u2013\u2060${number(high)}" else number(low)
}

/** The same as the screen writes its numbers. */
@Composable
internal fun fatTarget(fat: Double, fatCeiling: Double?): String {
    val locale = LocalConfiguration.current.locales[0]
    return fatRange(fat, fatCeiling) { numberIn(locale, it) }
}

/** What a legend says of carbohydrate's grams: the diet's band, its ceiling alone on keto, else the grams. */
@Composable
internal fun carbsAmount(ceiling: Double, floor: Double?): String {
    val most = formatNumber(ceiling.roundToInt())
    return when {
        floor == null -> "$most\u00A0g"
        floor > 0 -> "${formatNumber(floor.roundToInt())}\u2013\u2060$most\u00A0g"
        else -> stringResource(R.string.macro_legend_at_most, most)
    }
}

/**
 * What a day aims at of carbohydrate alone: the diet's band, or its ceiling, on a diet whose carbohydrate is one, else
 * its grams. A target has no figure to tell how the instance counts it: [lessFibre] says the instance counts the
 * diet's carbohydrate less its fibre (`InstanceRules.carbsLessFibre`), and the target is named so.
 */
@Composable
internal fun carbsTarget(ceiling: Double, floor: Double?, lessFibre: Boolean): String {
    val most = formatNumber(ceiling.roundToInt())
    return when {
        floor == null -> stringResource(R.string.macros_carbs_target, most)
        floor > 0 -> stringResource(
            if (lessFibre) R.string.macros_carbs_less_fibre_target_band else R.string.macros_carbs_target_band,
            formatNumber(floor.roundToInt()),
            most,
        )
        else -> stringResource(if (lessFibre) R.string.macros_carbs_less_fibre_target_ceiling else R.string.macros_carbs_target_ceiling, most)
    }
}

/**
 * Under a figure of [carbs] in a grid, what it is held against and where it stands: the diet's band, or its ceiling,
 * else the target. The figure is [counted] where the instance counts it less its fibre, as [carbsAgainst] has it.
 */
@Composable
internal fun carbsAim(carbs: Double, counted: Double?, ceiling: Double, floor: Double?, kind: String = MacroKinds.AIM): String {
    val most = formatNumber(ceiling.roundToInt())
    val standing = carbsStanding(counted ?: carbs, ceiling, floor)
    return when {
        floor == null -> aimOf(counted ?: carbs, ceiling, kind)
        floor > 0 -> stringResource(
            when (standing) {
                CarbsStanding.OVER -> R.string.diary_over_band
                CarbsStanding.UNDER -> R.string.diary_under_band
                CarbsStanding.IN -> R.string.diary_in_band
            },
            formatNumber(floor.roundToInt()),
            most,
        )
        else -> stringResource(if (standing == CarbsStanding.OVER) R.string.diary_over_ceiling else R.string.diary_in_band_ceiling, most)
    }
}
