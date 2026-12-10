// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import net.whiteravens.dietapp.data.remote.AiMealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.MealSwapPreviewDto
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.testing.fixture
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An offer of a swap and what taking it does to the plan's packs: the foods it uses up what is left of an opened pack
 * of, and those it leaves more than a fifth of one of, as a running backend answered; none from an instance that does
 * not say.
 */
class SwapOfferMappingTest {
    private val json = AppModule.json()
    private val ask = SwapAsk(strategy = "random")

    @Test
    fun `an offer names the foods whose packs taking it closes and those it leaves open`() {
        val answer = json.decodeFromString<MealSwapPreviewDto>(fixture("meal-plan-swap-preview-packs"))
        val packs = answer.packs!!
        assertTrue(packs.closed.isNotEmpty() || packs.opened.isNotEmpty())

        val offer = answer.toDomain("plan", "meal", ask, emptyList())

        assertEquals(packs.closed.map { it.name }, offer.packsClosed)
        assertEquals(packs.opened.map { it.name }, offer.packsOpened)
    }

    @Test
    fun `an offer a model was asked for names them as well`() {
        // The answer above with what an offer a model was asked for adds to it: who picked, here the engine.
        val plain = json.parseToJsonElement(fixture("meal-plan-swap-preview-packs")).jsonObject
        val asked = JsonObject(
            plain + ("aiMeta" to buildJsonObject {
                put("usedDeterministicFallback", true)
                put("fallbackReason", "NO_PROVIDER")
            }),
        )
        val answer = json.decodeFromJsonElement<AiMealSwapPreviewDto>(asked)
        val packs = answer.packs!!

        val offer = answer.toDomain("plan", "meal", ask, emptyList())

        assertEquals(packs.closed.map { it.name }, offer.packsClosed)
        assertEquals(packs.opened.map { it.name }, offer.packsOpened)
    }

    @Test
    fun `an offer of an instance that does not say what it does to the packs says nothing of them`() {
        val offer = json.decodeFromString<MealSwapPreviewDto>(fixture("meal-plan-swap-preview"))
            .toDomain("plan", "meal", ask, emptyList())

        assertTrue(offer.packsClosed.isEmpty())
        assertTrue(offer.packsOpened.isEmpty())
    }
}
