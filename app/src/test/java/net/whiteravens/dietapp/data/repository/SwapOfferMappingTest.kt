// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import net.whiteravens.dietapp.data.remote.AiMealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.MealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.SwapPreviewDto
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.ServingsMove
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.testing.fixture
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun `an offer says how many other meals take another portion with it, and nothing of them from an instance that does not say`() {
        val older = json.parseToJsonElement(fixture("meal-plan-swap-preview")).jsonObject
        assertNull(json.decodeFromJsonElement<MealSwapPreviewDto>(older).toDomain("plan", "meal", ask, emptyList()).otherMeals)

        val answer = JsonObject(older + ("otherMeals" to JsonPrimitive(2)))
        assertEquals(2, json.decodeFromJsonElement<MealSwapPreviewDto>(answer).toDomain("plan", "meal", ask, emptyList()).otherMeals)
        val asked = JsonObject(
            answer + ("aiMeta" to buildJsonObject {
                put("usedDeterministicFallback", true)
                put("fallbackReason", "NO_PROVIDER")
            }),
        )
        assertEquals(2, json.decodeFromJsonElement<AiMealSwapPreviewDto>(asked).toDomain("plan", "meal", ask, emptyList()).otherMeals)
    }

    @Test
    fun `an offer that changes other meals of its cooking says what it comes to on its day alone as well`() {
        val older = json.parseToJsonElement(fixture("meal-plan-swap-preview-packs")).jsonObject
        val offer = json.decodeFromJsonElement<MealSwapPreviewDto>(older).toDomain("plan", "meal", ask, emptyList())
        assertNull(offer.alone)

        val figures = """{"servings":1.2,"after":{"calories":192,"protein":11,"fat":7,"carbs":21},"otherMeals":1,"dayAfter":{"calories":2004,"protein":91,"fat":58,"carbs":245},"dayCountedCarbs":null,"packs":{"standing":"worsens","closed":[],"opened":[{"ingredientId":"i","name":"Spinach"}]}}"""
        val alone = json.decodeFromJsonElement<MealSwapPreviewDto>(JsonObject(older + ("alone" to json.parseToJsonElement(figures))))
            .toDomain("plan", "meal", ask, emptyList()).alone!!
        assertEquals(1.2, alone.servings, 0.0)
        assertEquals(192.0, alone.after.calories, 0.0)
        assertEquals(1, alone.otherMeals)
        assertEquals(2004.0, alone.dayAfter.calories, 0.0)
        assertTrue(alone.packsClosed.isEmpty())
        assertEquals(listOf("Spinach"), alone.packsOpened)
        // The dish and the meal are those of the offer.
        assertEquals(offer.recipeId, alone.recipeId)
        assertEquals(offer.before, alone.before)
    }

    @Test
    fun `what a substitution does says the portion its day moves and the rest of a pack that comes with it, and neither where there is none`() {
        val figures = """{"calories":500,"protein":20,"fat":25,"carbs":40}"""
        val line = """{"ingredientId":"chicken","name":"Chicken breast","quantity":37.2,"unit":"g","display":{"quantity":35,"unit":"g"}}"""
        fun said(more: String) = json.decodeFromString<SwapPreviewDto>(
            """{"before":$figures,"after":$figures,"from":$line,"to":$line,"sizing":"energy","merged":false,"violations":[],"moved":[],"valid":true$more}""",
        ).toDomain()

        val moved = said(""","servings":{"now":2,"then":1.47},"rest":$line""")
        assertEquals(ServingsMove(now = 2.0, then = 1.47), moved.servings)
        assertEquals("Chicken breast", moved.rest!!.name)
        assertEquals(35.0, moved.rest!!.quantity, 0.0)

        // Of an instance that says there is none, and of an older one that does not say.
        for (more in listOf(""","servings":null,"rest":null""", "")) {
            assertNull(said(more).servings)
            assertNull(said(more).rest)
        }
    }
}
