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
        assertEquals(kinds.toSet() - "plate", Dish.entries.map { it.name.lowercase() }.toSet())
        assertEquals(Dish.entries.toSet(), (kinds - "plate").map(::dishOf).toSet())
    }

    @Test
    fun `a dish of no kind of its own, of one this version does not know or of an older server has the bowl of vegetables`() {
        assertEquals(Dish.SALAD, dishOf("plate"))
        assertEquals(Dish.SALAD, dishOf("dumplings"))
        assertEquals(Dish.SALAD, dishOf(null))
    }
}
