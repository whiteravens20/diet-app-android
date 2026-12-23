// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import net.whiteravens.dietapp.domain.FarAmount
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.domain.farBeyond
import kotlin.math.roundToLong

/**
 * The amount a field of a row holds, a comma being a decimal sign too: null for what is no number, for one under nothing,
 * and for one too large to be one, as a pasted `1e999` is, which no request can carry.
 */
fun amountTyped(field: String): Double? = field.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

/** A number somebody typed into a field of a row: nothing for an empty field, zero for what is no amount. */
fun typed(field: String): Double? = if (field.isBlank()) null else amountTyped(field) ?: 0.0

/** What was bought for a row beyond what is at home, as the API has it. */
fun boughtOf(item: ShoppingItem): Double = (item.have - item.atHome).coerceAtLeast(0.0)

/** What is left to buy of a row with [home] of it at home and [bought] bought. */
fun remainingOf(item: ShoppingItem, home: Double, bought: Double): Double = (item.totalQuantity - home - bought).coerceAtLeast(0.0)

/**
 * What a row sends for its two fields, [home] and [bought] as they are typed, and its box [loose]: what is at home where
 * it changed, sent alone, so that the server leaves what was bought beyond it as it was; where what was bought changed,
 * everything the user then has for the row, the part at home as the server counts it (no more than the need) and what
 * was bought; and of a row that may be bought by weight, whether it was, where the box says other than the server.
 */
fun rowChange(item: ShoppingItem, home: Double, bought: Double, loose: Boolean = item.boughtLooseOn != null): RowChange {
    val atHome = home.takeIf { it != item.atHome }
    val byWeight = loose.takeIf { item.byWeight && it != (item.boughtLooseOn != null) }
    if (bought == boughtOf(item)) return RowChange(atHome = atHome, loose = byWeight)
    return RowChange(atHome = atHome, have = minOf(home, item.totalQuantity) + bought, loose = byWeight)
}

/**
 * The packs of a row taken for bought: everything the user has for it is then what was at home and
 * what the packs give, which is the need at least, so the row is done.
 */
fun packsBought(item: ShoppingItem): RowChange? = item.packs?.let { RowChange(have = item.atHome + it.quantity, checked = true) }

/** The two amounts of a row the user types: what is at home, and what was bought beyond it. */
enum class RowField { HOME, BOUGHT }

/**
 * Of what a row sends for its fields [home] and [bought], the amounts far beyond what the row is for ([farBeyond]): what
 * is at home against what the row needs, what was bought against that or its packs, whichever gives more. Only an amount
 * counted in pieces that have a weight is asked about, which is where grams get typed in their place. Empty where the
 * change goes without a question.
 */
fun farAmounts(item: ShoppingItem, change: RowChange, home: Double, bought: Double): Map<RowField, FarAmount> {
    val grams = item.gramsPerPiece?.takeIf { item.unit == "piece" } ?: return emptyMap()
    val against = maxOf(item.totalQuantity, item.packs?.quantity ?: 0.0)
    return buildMap {
        if (change.atHome != null && farBeyond(home, item.totalQuantity)) put(RowField.HOME, FarAmount(home, home * grams))
        if (change.have != null && farBeyond(bought, against)) put(RowField.BOUGHT, FarAmount(bought, bought * grams))
    }
}

/** What a field typed in grams shows of [pieces] of [perPiece] grams each: whole grams, nothing for none. */
fun gramsField(pieces: Double, perPiece: Double): String = if (pieces <= 0.0) "" else (pieces * perPiece).roundToLong().toString()

/** The pieces of [perPiece] grams each that [grams] come to, to the hundredth: what the API keeps of grams typed. */
fun piecesOfGrams(grams: Double, perPiece: Double): Double = (grams / perPiece * 100).roundToLong() / 100.0

/**
 * The amount a field holds, in the row's unit: as the server has it ([kept]) while the [field] still shows it as it was
 * begun ([shown]), which rounds it, so that an amount nobody touched is not sent back rounded; else what was typed, in
 * grams where pieces of [perPiece] grams each are typed so.
 */
fun keptOrTyped(field: String, shown: String, kept: Double, perPiece: Double?): Double {
    if (field == shown) return kept
    val amount = typed(field) ?: 0.0
    return if (perPiece == null) amount else piecesOfGrams(amount, perPiece)
}
