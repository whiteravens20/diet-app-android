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
    /** The kinds of dish the API's contract says a recipe may be. */
    private val forms = Json.parseToJsonElement(
        File(checkNotNull(System.getProperty("contract.dir")) { "The build sets contract.dir" }, "openapi.json").readText(),
    ).jsonObject.getValue("components").jsonObject.getValue("schemas").jsonObject
        .getValue("RecipeForm").jsonObject.getValue("enum").jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun `each kind of dish the API's contract names has a drawing of its own`() {
        assertEquals(Dish.entries.size, forms.size)
        assertEquals(Dish.entries.toSet(), forms.map(::dishOf).toSet())
    }

    @Test
    fun `each kind is drawn as the web draws it`() {
        assertEquals(Dish.PLATE, dishOf("plate"))
        assertEquals(Dish.SOUP, dishOf("soup"))
        assertEquals(Dish.SALAD, dishOf("salad"))
        assertEquals(Dish.SANDWICH, dishOf("sandwich"))
        assertEquals(Dish.PORRIDGE_OR_DESSERT, dishOf("porridge_dessert"))
    }

    @Test
    fun `a recipe of no kind the server gives, or of one it does not know, is a plate`() {
        assertEquals(Dish.PLATE, dishOf(null))
        assertEquals(Dish.PLATE, dishOf("stew"))
    }
}
