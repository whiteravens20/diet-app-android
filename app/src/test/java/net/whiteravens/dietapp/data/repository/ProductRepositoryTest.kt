// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.di.AppModule
import kotlinx.serialization.json.jsonObject
import net.whiteravens.dietapp.domain.NewOwnProduct
import net.whiteravens.dietapp.domain.OwnProductState
import net.whiteravens.dietapp.domain.ProductSource
import net.whiteravens.dietapp.testing.clientHeaders
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The products of the account's own, as they go to the API and come back. */
class ProductRepositoryTest {
    private val json = AppModule.json()
    private lateinit var server: MockWebServer

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        runCatching { server.shutdown() }
    }

    private fun repository(): ProductRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        return ProductRepository(AppModule.api(AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys()), json), json)
    }

    private fun answer(status: Int, body: String) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

    private val per100 = """{"calories":245,"protein":8,"fat":null,"carbs":45,"fiber":null,"sugars":null,"salt":null,"saturatedFat":null}"""

    private fun own(state: String = "own", reason: String? = null, code: String? = "5900512320359") =
        """{"id":"p","code":${code?.let { "\"$it\"" }},"source":"own","name":"Chleb","brand":null,"pack":null,"unit":"g","packAmount":null,""" +
            """"servingAmount":null,"per100":$per100,"energyWorkedOut":false,"doubtful":false,"changedAt":null,"state":"$state",""" +
            """"reason":${reason?.let { "\"$it\"" }},"sentAt":null,"updatedAt":"2026-11-02T10:00:00.000Z"}"""

    private val written = NewOwnProduct(
        code = null, name = "Chleb", brand = null, pack = null, unit = "g", packAmount = null, servingAmount = null,
        calories = 245.0, protein = 8.0, fat = null, saturatedFat = null, carbs = null, sugars = null, fiber = null, salt = null,
    )

    @Test
    fun `reads a list with what became of each, as the account's own`() {
        server.enqueue(answer(200, """{"items":[${own()},${own("sent")},${own("rejected", "Wrong.", code = null)}]}"""))

        val items = runBlocking { repository().mine() }

        assertEquals(listOf(OwnProductState.OWN, OwnProductState.SENT, OwnProductState.REJECTED), items.map { it.state })
        assertEquals(ProductSource.OWN, items[0].product.source)
        assertEquals(245.0, items[0].product.calories)
        assertEquals("Wrong.", items[2].reason)
        assertNull(items[2].product.code)
        assertEquals("/api/products/own", server.takeRequest().path)
    }

    @Test
    fun `writes only what is known, and what is left out the API reads as not known`() {
        server.enqueue(answer(201, own()))

        runBlocking { repository().write(written) }

        val asked = server.takeRequest()
        assertEquals("POST", asked.method)
        assertEquals("/api/products/own", asked.path)
        assertEquals(
            json.parseToJsonElement("""{"name":"Chleb","unit":"g","per100":{"calories":245.0,"protein":8.0}}"""),
            json.parseToJsonElement(asked.body.readUtf8()),
        )
    }

    @Test
    fun `sends the alcohol a product of one's own says`() {
        server.enqueue(answer(201, own()))

        runBlocking { repository().write(written.copy(alcoholByVolume = 5.0)) }

        assertEquals(
            json.parseToJsonElement("5.0"),
            json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["alcoholByVolume"],
        )
    }

    @Test
    fun `reads the alcohol a product of one's own says with it`() {
        server.enqueue(answer(200, """{"items":[${own().replace("\"energyWorkedOut\"", "\"alcoholByVolume\":5,\"energyWorkedOut\"")}]}"""))

        assertEquals(5.0, runBlocking { repository().mine() }.single().product.alcoholByVolume)
    }

    @Test
    fun `changes, sends, takes back and removes the product it is told to`() {
        repeat(3) { server.enqueue(answer(200, own())) }
        server.enqueue(MockResponse().setResponseCode(204))
        val products = repository()

        runBlocking {
            products.change("p", written)
            products.send("p")
            products.withdraw("p")
            products.remove("p")
        }

        val asked = List(4) { server.takeRequest().let { "${it.method} ${it.path}" } }
        assertEquals(
            listOf(
                "PATCH /api/products/own/p",
                "POST /api/products/own/p/send",
                "POST /api/products/own/p/withdraw",
                "DELETE /api/products/own/p",
            ),
            asked,
        )
    }

    @Test
    fun `reads a product written for a code the base holds as the account's correction of it`() {
        server.enqueue(
            answer(
                201,
                """{"id":"m","code":"5900512320359","source":"own","name":"Moje mleko","unit":"ml","per100":$per100,"energyWorkedOut":false,"doubtful":false,"correction":true,"state":"own"}""",
            ),
        )

        val saved = runBlocking { repository().write(written) }

        assertTrue(saved.product.correction)
        assertEquals(ProductSource.OWN, saved.product.source)
        assertEquals("POST /api/products/own", server.takeRequest().let { "${it.method} ${it.path}" })
    }

    @Test
    fun `keeps the file as the API gives it`() {
        val file = """{"license":"ODbL-1.0","products":[]}"""
        server.enqueue(answer(200, file))

        val text = runBlocking { repository().additions() }

        assertEquals(json.parseToJsonElement(file), json.parseToJsonElement(text))
        assertTrue(server.takeRequest().path!!.endsWith("/products/additions"))
    }
}
