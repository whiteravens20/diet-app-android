// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DishTest {
    /** The kinds of dish the API's contract may name. */
    private val kinds = Json.parseToJsonElement(
        File(checkNotNull(System.getProperty("contract.dir")) { "The build sets contract.dir" }, "openapi.json").readText(),
    ).jsonObject.getValue("components").jsonObject.getValue("schemas").jsonObject
        .getValue("DishKind").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun `each kind of dish the API's contract names has a drawing of its own, but a plate of none of the others`() {
        val drawn = Dish.entries.toSet() - Dish.OWN
        assertEquals(kinds.toSet() - "plate", drawn.map { it.name.lowercase() }.toSet())
        assertEquals(drawn, (kinds - "plate").map { dishOf(it) }.toSet())
    }

    @Test
    fun `a dish of no kind of its own, of one this version does not know or of an older server has the bowl of vegetables`() {
        assertEquals(Dish.SALAD, dishOf("plate"))
        assertEquals(Dish.SALAD, dishOf("dumplings"))
        assertEquals(Dish.SALAD, dishOf(null))
        assertEquals(Dish.SALAD, dishOf("own"))
    }

    @Test
    fun `a meal of no recipe, one's own, has a laid plate and no dish, one of a recipe its dish`() {
        assertEquals(Dish.OWN, dishOf(recipeId = null, kind = null))
        assertEquals(Dish.SOUP, dishOf(recipeId = "r", kind = "soup"))
        assertEquals(Dish.SALAD, dishOf(recipeId = "r", kind = null))
    }
}
