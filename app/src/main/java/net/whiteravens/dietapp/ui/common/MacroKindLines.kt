// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.MacroKinds
import kotlin.math.roundToInt

/** Where an amount of a macro stands against its target as its kind judges it: a least under it, a most over it, else in. */
internal enum class KindStanding { OVER, UNDER, IN }

/**
 * Where [amount] stands against [target] as [kind] judges it, in the whole grams they are shown in: a least under it,
 * a most over it, else in. An aim is judged by none of them: it reads as an amount of its target.
 */
internal fun kindStanding(amount: Double, target: Double, kind: String): KindStanding {
    val grams = amount.roundToInt()
    val aim = target.roundToInt()
    return when {
        kind == MacroKinds.LEAST && grams < aim -> KindStanding.UNDER
        kind == MacroKinds.MOST && grams > aim -> KindStanding.OVER
        else -> KindStanding.IN
    }
}

/**
 * The kind each macro of a day reads by: as the profile keeps them, an aim where it keeps none, and carbohydrate by its
 * diet's band where the diet holds one ([carbsFloor] not null), which rules it before any kind.
 */
internal fun MacroKinds?.ofDay(carbsFloor: Double?): MacroKinds = MacroKinds(
    protein = this?.protein ?: MacroKinds.AIM,
    fat = this?.fat ?: MacroKinds.AIM,
    carbs = if (carbsFloor == null) this?.carbs ?: MacroKinds.AIM else MacroKinds.AIM,
)

/**
 * [amount] of a macro against [target] as [kind] judges it, the macro's name left to the line around it: "120 z 140 g"
 * for an aim, "120 g, poniżej normy od 140 g" for a least, "80 g, ponad normę do 70 g" for a most.
 */
@Composable
internal fun amountAgainst(amount: Double, target: Double, kind: String): String {
    val grams = formatNumber(amount.roundToInt())
    val aim = formatNumber(target.roundToInt())
    val standing = kindStanding(amount, target, kind)
    return when (kind) {
        MacroKinds.LEAST -> stringResource(if (standing == KindStanding.UNDER) R.string.macro_amount_least_under else R.string.macro_amount_least_in, grams, aim)
        MacroKinds.MOST -> stringResource(if (standing == KindStanding.OVER) R.string.macro_amount_most_over else R.string.macro_amount_most_in, grams, aim)
        else -> stringResource(R.string.macro_amount_of, grams, aim)
    }
}

/**
 * What a day aims at of one macro, under its figure in a grid, as [kind] judges [amount]: "z 140 g" for an aim,
 * "poniżej normy od 140 g" or "w normie od 140 g" for a least, "ponad normę do 70 g" or "w normie do 70 g" for a most.
 */
@Composable
internal fun aimOf(amount: Double, target: Double, kind: String): String {
    val aim = formatNumber(target.roundToInt())
    val standing = kindStanding(amount, target, kind)
    return when (kind) {
        MacroKinds.LEAST -> stringResource(if (standing == KindStanding.UNDER) R.string.diary_of_least_under else R.string.diary_of_least_in, aim)
        MacroKinds.MOST -> stringResource(if (standing == KindStanding.OVER) R.string.diary_over_ceiling else R.string.diary_in_band_ceiling, aim)
        else -> stringResource(R.string.diary_of_target, aim)
    }
}
