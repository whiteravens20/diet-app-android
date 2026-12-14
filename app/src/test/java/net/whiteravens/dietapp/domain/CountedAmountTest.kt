// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An amount in a counted unit, held against what it is for before it is kept, as the web holds it. */
class CountedAmountTest {
    @Test
    fun `an amount is far beyond what it is held against only past three times it, and nothing is held against nothing`() {
        assertTrue(farBeyond(250.0, 13.0))
        assertFalse(farBeyond(39.0, 13.0))
        assertTrue(farBeyond(40.0, 13.0))
        assertFalse(farBeyond(5.0, 0.0))
    }

    @Test
    fun `an amount weighs its pieces where they have a weight, and nothing in grams, millilitres or for nothing typed`() {
        assertEquals(210.0, countedGrams(7.0, "piece", 30.0)!!, 1e-9)
        assertNull(countedGrams(250.0, "g", 30.0))
        assertNull(countedGrams(250.0, "ml", 30.0))
        assertNull(countedGrams(3.0, "piece", null))
        assertNull(countedGrams(null, "piece", 30.0))
        assertNull(countedGrams(0.0, "piece", 30.0))
    }

    @Test
    fun `an amount to cook with weighs what the server shows once it is kept, to 5 g above 10 g, as the web says it`() {
        // An egg of 57 g: half of one, one and a half, two and a half; halves go up, as the server rounds them.
        assertEquals(30.0, kitchenGrams(0.5 * 57), 0.0)
        assertEquals(85.0, kitchenGrams(1.5 * 57), 0.0)
        assertEquals(145.0, kitchenGrams(2.5 * 57), 0.0)
        assertEquals(7.0, kitchenGrams(7.4), 0.0)
        assertEquals(1.0, kitchenGrams(0.2), 0.0)
    }

    @Test
    fun `a pack counts in pieces as the food is sold, by weight through a piece or counted already`() {
        assertEquals(200.0 / 30.0, piecesInPack(200.0, 30.0, "g")!!, 1e-9)
        assertEquals(10.0, piecesInPack(10.0, 60.0, "piece")!!, 0.0)
        assertNull(piecesInPack(null, 30.0, "g"))
        assertNull(piecesInPack(500.0, null, "g"))
        assertNull(piecesInPack(1000.0, null, "ml"))
    }

    @Test
    fun `the pantry asks about pieces more than three packs come to, with what they weigh, and of nothing else`() {
        // Spinach by the handful of 30 g in bags of 200 g: three bags are 20 handfuls.
        val bag = 200.0 / 30.0
        assertEquals(FarAmount(250.0, 7500.0), farFromPack(250.0, "piece", 30.0, bag))
        assertNull(farFromPack(19.0, "piece", 30.0, bag))
        // Grams typed in grams, and a food of which no pack is known, are kept without a question.
        assertNull(farFromPack(250.0, "g", 30.0, bag))
        assertNull(farFromPack(250.0, "piece", 5.0, null))
        assertNull(farFromPack(250.0, "piece", null, bag))
    }
}
