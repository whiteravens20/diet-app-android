// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import net.whiteravens.dietapp.domain.FarAmount
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.RowPacks
import net.whiteravens.dietapp.domain.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a row of a shopping list sends for what is typed into it, as the web's row sends it. */
class ShoppingRowsTest {
    /** 500 g of feta needed, 100 g of it at home, and 150 g bought beyond that: 250 g still to buy. */
    private val feta = ShoppingItem(
        id = "feta",
        name = "Feta",
        totalQuantity = 500.0,
        toBuyQuantity = 400.0,
        unit = "g",
        displayUnit = "g",
        atHome = 100.0,
        purchasedQuantity = 250.0,
        pantryBestBefore = null,
        estimatedCalories = 1300.0,
        packs = null,
        checked = false,
    )

    @Test
    fun `a field is nothing where it is empty, never under nothing, and takes a comma for the decimal sign`() {
        assertNull(typed(" "))
        assertEquals(1.5, typed("1,5")!!, 0.0)
        assertEquals(2.25, typed("2.25")!!, 0.0)
        assertEquals(0.0, typed("-3")!!, 0.0)
        assertEquals(0.0, typed("much")!!, 0.0)
    }

    @Test
    fun `a field holds an amount or nothing, and no number without an end, which only a paste can bring`() {
        assertEquals(12.5, amountTyped(" 12,5 ")!!, 0.0)
        assertEquals(0.0, amountTyped("0")!!, 0.0)
        listOf("", "-3", "much", "1e999", "Infinity", "NaN").forEach { assertNull(it, amountTyped(it)) }
        assertEquals(0.0, typed("1e999")!!, 0.0)
        assertEquals(0.0, keptOrTyped("Infinity", shown = "83", kept = 2.5, perPiece = null), 0.0)
    }

    @Test
    fun `what is at home is sent alone where only it changed, so that what was bought beyond it stays`() {
        assertEquals(150.0, boughtOf(feta), 0.0)
        assertEquals(RowChange(atHome = 200.0), rowChange(feta, home = 200.0, bought = 150.0))
        assertTrue(rowChange(feta, home = 100.0, bought = 150.0).isEmpty)
    }

    @Test
    fun `what was bought is sent as everything the user has, the part at home no more than the need`() {
        assertEquals(RowChange(have = 300.0), rowChange(feta, home = 100.0, bought = 200.0))
        assertEquals(RowChange(atHome = 600.0, have = 550.0), rowChange(feta, home = 600.0, bought = 50.0))
        // Nothing at home and nothing bought: what the user has is cleared.
        assertEquals(RowChange(atHome = 0.0, have = 0.0), rowChange(feta, home = 0.0, bought = 0.0))
    }

    @Test
    fun `a row of fresh meat sold in packs sends whether it was bought by weight where its box says other than the server`() {
        val chicken = feta.copy(id = "chicken", name = "Chicken breast", byWeight = true)

        assertEquals(RowChange(loose = true), rowChange(chicken, home = 100.0, bought = 150.0, loose = true))
        assertEquals(RowChange(have = 1100.0, loose = true), rowChange(chicken, home = 100.0, bought = 1000.0, loose = true))
        assertTrue(rowChange(chicken, home = 100.0, bought = 150.0, loose = false).isEmpty)
        val loose = chicken.copy(boughtLooseOn = "2026-11-24")
        assertTrue(rowChange(loose, home = 100.0, bought = 150.0).isEmpty)
        assertEquals(RowChange(loose = false), rowChange(loose, home = 100.0, bought = 150.0, loose = false))
        // Of any other row the box is none, whatever it says.
        assertTrue(rowChange(feta, home = 100.0, bought = 150.0, loose = true).isEmpty)
    }

    @Test
    fun `what is left to buy is the need less what is at home and what was bought, never under nothing`() {
        assertEquals(250.0, remainingOf(feta, home = 100.0, bought = 150.0), 0.0)
        assertEquals(500.0, remainingOf(feta, home = 0.0, bought = 0.0), 0.0)
        assertEquals(0.0, remainingOf(feta, home = 100.0, bought = 1000.0), 0.0)
    }

    @Test
    fun `an amount nobody touched stays what the server has, though its field shows it rounded`() {
        // Two packs of 400 g of spinach in handfuls of 30 g are 13⅓ of them, and two and a half onions of 33 g weigh 82.5 g.
        val handfuls = 400.0 / 30.0
        assertEquals(handfuls, keptOrTyped("13.33", shown = "13.33", kept = handfuls, perPiece = null), 0.0)
        assertEquals(2.5, keptOrTyped("83", shown = "83", kept = 2.5, perPiece = 33.0), 0.0)

        assertEquals(13.0, keptOrTyped("13", shown = "13.33", kept = handfuls, perPiece = null), 0.0)
        assertEquals(3.0, keptOrTyped("99", shown = "83", kept = 2.5, perPiece = 33.0), 0.0)
        assertEquals("a field emptied says there is none", 0.0, keptOrTyped("", shown = "83", kept = 2.5, perPiece = 33.0), 0.0)
        assertEquals(0.0, keptOrTyped("", shown = "", kept = 0.0, perPiece = null), 0.0)
    }

    @Test
    fun `packs taken for bought give the row what was at home and what the packs hold, and tick it`() {
        val inPacks = feta.copy(purchasedQuantity = null, packs = RowPacks(2, 200.0, "g", 400.0))

        assertTrue(inPacks.packsStand)
        assertEquals(RowChange(checked = true, have = 500.0), packsBought(inPacks))
        // Once a part of the rest was bought, the packs say nothing of what is left.
        assertTrue(!inPacks.copy(purchasedQuantity = 150.0).packsStand)
    }

    /** Spinach by the handful of 30 g: the list needs 7 handfuls, and the two bags of 200 g it takes give 13⅓. */
    private val spinach = feta.copy(
        id = "spinach",
        name = "Spinach",
        totalQuantity = 7.0,
        toBuyQuantity = 7.0,
        unit = "piece",
        displayUnit = "handful",
        atHome = 0.0,
        purchasedQuantity = null,
        packs = RowPacks(count = 2, size = 200.0, sizeUnit = "g", quantity = 400.0 / 30.0),
        gramsPerPiece = 30.0,
    )

    @Test
    fun `what was bought more than three times over what the packs give is asked about, with what it weighs`() {
        val change = rowChange(spinach, home = 0.0, bought = 250.0)

        assertEquals(mapOf(RowField.BOUGHT to FarAmount(250.0, 7500.0)), farAmounts(spinach, change, home = 0.0, bought = 250.0))
        // What the packs could give goes without a question.
        assertTrue(farAmounts(spinach, rowChange(spinach, home = 0.0, bought = 13.0), home = 0.0, bought = 13.0).isEmpty())
    }

    @Test
    fun `what is at home more than three times over what the row needs is asked about, first of the two`() {
        val change = rowChange(spinach, home = 50.0, bought = 250.0)

        val far = farAmounts(spinach, change, home = 50.0, bought = 250.0)

        assertEquals(listOf(RowField.HOME, RowField.BOUGHT), far.keys.toList())
        assertEquals(FarAmount(50.0, 1500.0), far[RowField.HOME])
    }

    @Test
    fun `an amount that does not change is not asked about, nor one of a row weighed, nor one of pieces without a weight`() {
        // Bought before, and only what is at home changes now.
        val bought = spinach.copy(purchasedQuantity = 250.0)
        assertTrue(farAmounts(bought, rowChange(bought, home = 1.0, bought = 250.0), home = 1.0, bought = 250.0).isEmpty())
        // Grams of feta, however many.
        assertTrue(farAmounts(feta, rowChange(feta, home = 100.0, bought = 5000.0), home = 100.0, bought = 5000.0).isEmpty())
        // Pieces whose weight the API does not know.
        val counted = spinach.copy(gramsPerPiece = null)
        assertTrue(farAmounts(counted, rowChange(counted, home = 0.0, bought = 250.0), home = 0.0, bought = 250.0).isEmpty())
    }

    @Test
    fun `grams typed for pieces that have a weight come to pieces to the hundredth, and pieces show as whole grams`() {
        assertEquals(8.33, piecesOfGrams(250.0, 30.0), 0.0)
        assertEquals(10.0, piecesOfGrams(300.0, 30.0), 0.0)
        assertEquals("250", gramsField(8.33, 30.0))
        assertEquals("7500", gramsField(250.0, 30.0))
        // Nothing is shown of nothing, as the field of pieces shows nothing.
        assertEquals("", gramsField(0.0, 30.0))
    }
}
