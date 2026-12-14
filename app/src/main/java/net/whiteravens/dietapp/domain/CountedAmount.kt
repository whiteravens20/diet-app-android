// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

/*
 * An amount typed in a counted unit (handfuls, cloves, slices, the pieces of a food that has a weight) by somebody who
 * thinks in grams comes out about thirty times too large, and nothing says so: 250 "handfuls" of spinach for a bag of
 * 250 g. The fields of such an amount show its weight while it is typed, and ask before they keep one far beyond what
 * it is held against: what a shopping list's row needs or its packs give, a pack of the food in the pantry. The web's
 * lib/counted-amount.ts holds the same rules.
 */

/** How many times what it is held against an amount may come to before it is asked about. */
const val FAR_BEYOND = 3.0

/** What [quantity] weighs, in grams, where it is counted in pieces ([unit] `piece`) of [gramsPerPiece] grams; null otherwise, and for nothing. */
fun countedGrams(quantity: Double?, unit: String, gramsPerPiece: Double?): Double? =
    if (unit == "piece" && gramsPerPiece != null && gramsPerPiece > 0.0 && quantity != null && quantity > 0.0) quantity * gramsPerPiece else null

/**
 * [grams] as the server shows an amount to cook with: to 5 g above 10 g, to the gram up to it, and never none of what is
 * there. What a diary entry, a meal of one's own and a line of a recipe say of their pieces once they are kept.
 */
fun kitchenGrams(grams: Double): Double {
    val step = if (grams <= 10.0) 1.0 else 5.0
    // Half up, as the server rounds: kotlin.math.round would round a half to the even number.
    return maxOf(1.0, Math.round(grams / step) * step)
}

/** Whether [amount] is so far beyond [against] that it is asked about before it is kept. */
fun farBeyond(amount: Double, against: Double): Boolean = against > 0.0 && amount > FAR_BEYOND * against

/** An amount far beyond what it is held against, in pieces, and what it weighs. */
data class FarAmount(val amount: Double, val grams: Double)

/**
 * What a pack of a food comes to in its pieces, where it is counted so: [packSize] is in the food's own unit,
 * [canonicalUnit], pieces already for what is sold counted, grams for what is weighed. Null where no pack is known or
 * none converts.
 */
fun piecesInPack(packSize: Double?, gramsPerPiece: Double?, canonicalUnit: String): Double? = when {
    packSize == null || packSize <= 0.0 -> null
    canonicalUnit == "piece" -> packSize
    canonicalUnit == "g" && gramsPerPiece != null && gramsPerPiece > 0.0 -> packSize / gramsPerPiece
    else -> null
}

/**
 * Of [quantity] of a food in [unit], counted in pieces of [gramsPerPiece] grams and sold in packs of [packPieces] of
 * them: the amount and its weight where it is more than three packs, which the pantry asks about before it keeps it.
 * Null for an amount it keeps without asking, and for a food of which no pack is known: a pantry has no need to hold
 * an amount against.
 */
fun farFromPack(quantity: Double, unit: String, gramsPerPiece: Double?, packPieces: Double?): FarAmount? {
    if (unit != "piece" || gramsPerPiece == null || packPieces == null) return null
    return FarAmount(quantity, quantity * gramsPerPiece).takeIf { farBeyond(quantity, packPieces) }
}
