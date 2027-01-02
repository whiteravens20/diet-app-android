// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.Drained
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.PantryChange
import net.whiteravens.dietapp.domain.PantryRow
import net.whiteravens.dietapp.domain.StockableIngredient
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.testing.clientHeaders
import net.whiteravens.dietapp.testing.fixture
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * A profile's pantry read, something put in, a row changed and one taken out, without a network as
 * well, against a local server answering as the backend did.
 */
class PantryRepositoryTest {
    private val json = AppModule.json()
    private lateinit var server: MockWebServer

    private val profileId = "0c4b8a1e-5f43-4a52-9a43-3c1b2d0e7f61"
    // A clove of garlic weighs 5 g, and no pack of it is known; an egg weighs 55 g, and a pack of 550 g holds 10.
    private val garlic = PantryRow(
        "2823592c-99e3-4fa3-ac3d-e34e12f9f5e4", "2dad81f3-0d9d-44e1-9ef3-d275bc7782ee", "Garlic", "spices", 3.0, "clove", LocalDate.parse("2026-11-17"),
        unit = "piece", gramsPerPiece = 5.0,
    )
    private val egg = PantryRow(
        "e96344dd-d122-420f-a6f6-86fde556fb0d", "e8ca52e7-16a4-41fa-b861-966769b3944e", "Large egg", "dairy", 6.0, "piece", LocalDate.parse("2026-11-02"),
        gramsPerPiece = 55.0, packPieces = 10.0,
    )
    private val oats = PantryRow(
        "db4c9d12-5829-4bbc-88bb-54564b57cc45", "a0fb65dc-13be-471d-a952-7a43a14b19f1", "Rolled oats", "grains", 212.0, "g", LocalDate.parse("2027-05-16"),
        quantity = 212.4,
    )
    private val milk = PantryRow("bf795e4d-a979-40bd-8844-17c79108810d", "e37a806f-6e15-443b-982b-ee6957bc2729", "Whole milk", "dairy", 1000.0, "ml", null)

    /** The egg and the milk as the catalogue's search finds them. */
    private val eggs = StockableIngredient(egg.ingredientId, "Large egg", "dairy", listOf("piece"), "piece", "piece", gramsPerPiece = 55.0, packPieces = 10.0)
    private val milks = StockableIngredient(milk.ingredientId, "Whole milk", "dairy", listOf("ml", "g"), "ml", "piece")

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        runCatching { server.shutdown() }
    }

    private fun repository(queue: ChangeQueue = changeQueue()): PantryRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        return PantryRepository(AppModule.api(AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys()), json), json, queue)
    }

    private fun answer(status: Int, name: String) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(fixture(name))

    private fun sentBody() = json.parseToJsonElement(server.takeRequest().body.readUtf8())

    @Test
    fun `a profile's pantry is asked for by the profile, and its rows read in the API's order, as the API shows each`() {
        server.enqueue(answer(200, "pantry"))

        val rows = runBlocking { repository().rows(profileId) }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/inventory", asked.encodedPath)
        assertEquals(profileId, asked.queryParameter("profileId"))
        // The oats are kept to the tenth of a gram and shown to the gram; the garlic is kept in pieces and counted in cloves.
        assertEquals(listOf(egg, milk, oats, garlic), rows)
    }

    @Test
    fun `something put in is sent with its profile, amount, unit and day, under a key of its own, and read back as the row it is kept in`() {
        server.enqueue(answer(201, "pantry-row-added"))

        val kept = runBlocking { repository().add(profileId, eggs, 6.0, "piece", LocalDate.parse("2026-11-02")) }

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/inventory", sent.requestUrl!!.encodedPath)
        assertEquals(
            json.parseToJsonElement("""{"profileId":"$profileId","ingredientId":"${egg.ingredientId}","quantity":6.0,"unit":"piece","bestBefore":"2026-11-02"}"""),
            json.parseToJsonElement(sent.body.readUtf8()),
        )
        UUID.fromString(sent.getHeader("Idempotency-Key"))
        assertEquals(Submitted.Sent(egg), kept)
    }

    @Test
    fun `something put in whose answer was lost is kept, and sent again in its turn under the same key`() {
        var answering = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (answering) answer(201, "pantry-row-added") else MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
        }
        val queue = changeQueue()
        val pantry = repository(queue)

        val kept = runBlocking { pantry.add(profileId, eggs, 6.0, "piece", null) }

        assertEquals(Submitted.Kept(offline = true), kept)
        answering = true
        assertEquals(Drained.EMPTY, runBlocking { queue.drain { pantry.send(it as QueuedChange.PantryAdded) } })
        val first = server.takeRequest()
        val again = generateSequence { server.takeRequest(0, TimeUnit.SECONDS) }.last()
        assertEquals(first.getHeader("Idempotency-Key"), again.getHeader("Idempotency-Key"))
        assertEquals(first.body.readUtf8(), again.body.readUtf8())
    }

    @Test
    fun `something put in with no day says none, so that a row it adds to keeps its own`() {
        server.enqueue(answer(201, "pantry-row-added"))

        runBlocking { repository().add(profileId, eggs, 2.0, "piece", null) }

        assertEquals(json.parseToJsonElement("""{"profileId":"$profileId","ingredientId":"${egg.ingredientId}","quantity":2.0,"unit":"piece"}"""), sentBody())
    }

    @Test
    fun `a change of a row sends what changed alone, a day taken away as null, and reads the row back as the API keeps it`() {
        repeat(3) { server.enqueue(answer(200, "pantry-row-changed")) }
        val pantry = repository()

        val kept = runBlocking { pantry.change(profileId, egg.id, PantryChange(quantity = 4.5, newDay = true, bestBefore = null)) }
        runBlocking { pantry.change(profileId, egg.id, PantryChange(quantity = 2.0)) }
        runBlocking { pantry.change(profileId, egg.id, PantryChange(newDay = true, bestBefore = LocalDate.parse("2026-10-30"))) }

        val first = server.takeRequest()
        assertEquals("PATCH", first.method)
        assertEquals("/api/inventory/${egg.id}", first.requestUrl!!.encodedPath)
        assertEquals(json.parseToJsonElement("""{"quantity":4.5,"bestBefore":null}"""), json.parseToJsonElement(first.body.readUtf8()))
        assertEquals(json.parseToJsonElement("""{"quantity":2.0}"""), sentBody())
        assertEquals(json.parseToJsonElement("""{"bestBefore":"2026-10-30"}"""), sentBody())
        assertEquals(Submitted.Sent(egg.copy(shown = 4.5, quantity = 4.5, bestBefore = null)), kept)
    }

    @Test
    fun `more than a row may hold, and a unit the ingredient cannot be kept in, are refused with their codes`() {
        server.enqueue(answer(400, "pantry-quantity-too-large"))
        server.enqueue(answer(400, "pantry-unit-not-convertible"))
        val pantry = repository()

        val tooMuch = runCatching { runBlocking { pantry.change(profileId, garlic.id, PantryChange(quantity = 2000.0)) } }.exceptionOrNull() as ApiException
        val notThatUnit = runCatching { runBlocking { pantry.add(profileId, milks, 2.0, "piece", null) } }.exceptionOrNull() as ApiException

        assertEquals(400 to "QUANTITY_TOO_LARGE", tooMuch.statusCode to tooMuch.code)
        assertEquals(400 to "UNIT_NOT_CONVERTIBLE", notThatUnit.statusCode to notThatUnit.code)
    }

    @Test
    fun `something put into the freezer says so, and how many portions it is split into, one left out`() {
        repeat(2) { server.enqueue(answer(201, "pantry-row-added")) }
        val pantry = repository()

        runBlocking { pantry.add(profileId, milks, 1000.0, "ml", LocalDate.parse("2026-12-18"), frozen = true, portions = 4) }
        runBlocking { pantry.add(profileId, milks, 500.0, "ml", LocalDate.parse("2026-12-18"), frozen = true) }

        assertEquals(
            json.parseToJsonElement(
                """{"profileId":"$profileId","ingredientId":"${milk.ingredientId}","quantity":1000.0,"unit":"ml","bestBefore":"2026-12-18","frozen":true,"portions":4}""",
            ),
            sentBody(),
        )
        assertEquals(
            json.parseToJsonElement(
                """{"profileId":"$profileId","ingredientId":"${milk.ingredientId}","quantity":500.0,"unit":"ml","bestBefore":"2026-12-18","frozen":true}""",
            ),
            sentBody(),
        )
    }

    @Test
    fun `something split into portions of less than one of its unit is refused with its code`() {
        server.enqueue(answer(400, "pantry-portions-too-many"))

        val refused = runCatching {
            runBlocking { repository().add(profileId, milks, 5.0, "ml", null, frozen = true, portions = 10) }
        }.exceptionOrNull() as ApiException

        assertEquals(400 to "PORTIONS_TOO_MANY", refused.statusCode to refused.code)
    }

    @Test
    fun `a row is put into the freezer by its id under a key of its own, in the portions asked, and the pantry read back as the API answers it`() {
        server.enqueue(answer(200, "pantry-frozen"))
        server.enqueue(answer(200, "pantry-frozen"))
        val pantry = repository()

        val kept = runBlocking { pantry.freeze(profileId, milk.id, 2, LocalDate.parse("2026-11-18")) }
        runBlocking { pantry.freeze(profileId, milk.id, 1, LocalDate.parse("2026-11-18")) }

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/inventory/${milk.id}/freeze", sent.requestUrl!!.encodedPath)
        UUID.fromString(sent.getHeader("Idempotency-Key"))
        assertEquals(json.parseToJsonElement("""{"portions":2}"""), json.parseToJsonElement(sent.body.readUtf8()))
        // Frozen whole: the body asks nothing more.
        assertEquals(json.parseToJsonElement("{}"), sentBody())
        val packages = json.parseToJsonElement(fixture("pantry-frozen")).jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content }
        assertEquals(
            Submitted.Sent(packages.map { id -> milk.copy(id = id, shown = 500.0, quantity = 500.0, bestBefore = LocalDate.parse("2026-12-18"), frozen = true) }),
            kept,
        )
    }

    @Test
    fun `a freezing whose answer was lost waits with the day it will have, and goes again under its key, done where the row is gone`() {
        var answering = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (answering) answer(404, "pantry-row-unknown") else MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
        }
        val queue = changeQueue()
        val pantry = repository(queue)

        assertEquals(Submitted.Kept(offline = true), runBlocking { pantry.freeze(profileId, milk.id, 2, LocalDate.parse("2026-11-18")) })
        val waiting = runBlocking { queue.waiting.first() }.single().change as QueuedChange.PantryFrozen
        assertEquals("2026-12-18" to 2, waiting.bestBefore to waiting.portions)
        answering = true
        assertEquals(Drained.EMPTY, runBlocking { queue.drain { pantry.send(it as QueuedChange.PantryFrozen) } })

        val first = server.takeRequest()
        val again = generateSequence { server.takeRequest(0, TimeUnit.SECONDS) }.last()
        assertEquals(first.getHeader("Idempotency-Key"), again.getHeader("Idempotency-Key"))
        assertEquals(first.body.readUtf8(), again.body.readUtf8())
        assertTrue(runBlocking { queue.waiting.first() }.isEmpty())
        assertTrue(runBlocking { queue.refused.first() }.isEmpty())
    }

    @Test
    fun `a row is taken out by its id, and one that is not there is refused with its code`() {
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(answer(404, "pantry-row-unknown"))
        val pantry = repository()

        assertEquals(Submitted.Sent(Unit), runBlocking { pantry.remove(profileId, milk.id) })
        val refused = runCatching { runBlocking { pantry.remove(profileId, milk.id) } }.exceptionOrNull() as ApiException

        val sent = server.takeRequest()
        assertEquals("DELETE", sent.method)
        assertEquals("/api/inventory/${milk.id}", sent.requestUrl!!.encodedPath)
        assertEquals(404 to "INVENTORY_ITEM_NOT_FOUND", refused.statusCode to refused.code)
    }

    @Test
    fun `a row taken out whose answer was lost is done when the row is gone by the time it is sent again`() {
        var answering = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (answering) answer(404, "pantry-row-unknown") else MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
        }
        val queue = changeQueue()
        val pantry = repository(queue)

        assertEquals(Submitted.Kept(offline = true), runBlocking { pantry.remove(profileId, milk.id) })
        answering = true
        assertEquals(Drained.EMPTY, runBlocking { queue.drain { pantry.send(it as QueuedChange.PantryRemoved) } })

        assertTrue(runBlocking { queue.waiting.first() }.isEmpty())
        assertTrue(runBlocking { queue.refused.first() }.isEmpty())
    }

    @Test
    fun `the catalogue is searched by the words typed, each ingredient in the units the API keeps it in, the first of them offered first`() {
        server.enqueue(answer(200, "ingredients-search-egg"))
        server.enqueue(answer(200, "ingredients-search-milk"))
        val pantry = repository()

        val eggs = runBlocking { pantry.ingredients("large egg") }
        val milks = runBlocking { pantry.ingredients("whole milk") }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/ingredients", asked.encodedPath)
        assertEquals("large egg", asked.queryParameter("search"))
        assertEquals("whole milk", server.takeRequest().requestUrl!!.queryParameter("search"))
        // Counted: in pieces alone.
        assertEquals(listOf(this.eggs), eggs)
        // Measured in millilitres, and weighed where a millilitre has a weight: millilitres first.
        assertEquals(listOf(this.milks), milks)
    }
}
