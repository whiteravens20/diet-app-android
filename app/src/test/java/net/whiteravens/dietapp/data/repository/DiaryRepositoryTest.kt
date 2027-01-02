// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.spyk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.local.CachedDiaryDay
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.Drained
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.DayMeal
import net.whiteravens.dietapp.domain.DiaryAmount
import net.whiteravens.dietapp.domain.DiaryTopping
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.domain.Expenditure
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.WeekSummary
import net.whiteravens.dietapp.domain.WeekWater
import net.whiteravens.dietapp.domain.WeightTrend
import net.whiteravens.dietapp.domain.EatenAlcohol
import net.whiteravens.dietapp.domain.EatenBefore
import net.whiteravens.dietapp.testing.MemoryChanges
import net.whiteravens.dietapp.testing.MemoryKeptReads
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.testing.clientHeaders
import net.whiteravens.dietapp.testing.fixture
import net.whiteravens.dietapp.notify.DiaryReminderShade
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json

/**
 * A day of a diary read and kept on the phone, an entry written, changed and taken out, without a
 * network as well, and a day copied, against a local server answering as the backend did.
 */
class DiaryRepositoryTest {
    private val json = AppModule.json()
    private lateinit var server: MockWebServer
    private val kept = MemoryKeptReads()

    private val profileId = "4914e35a-ba92-4295-bf2a-eb8054eca729"
    private val day = LocalDate.parse("2026-10-31")

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        runCatching { server.shutdown() }
    }

    /** What the phone shows of the reminders to write the day down, as the repository takes them down. */
    private val shade = mockk<DiaryReminderShade>(relaxed = true)

    private fun repository(
        queue: ChangeQueue = changeQueue(),
        // What the repository itself writes and reads the phone's copy with, apart from the network's.
        written: Json = json,
        work: CoroutineDispatcher = Dispatchers.Unconfined,
    ): DiaryRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        return DiaryRepository(AppModule.api(AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys()), json), kept, written, queue, work, shade)
    }

    private fun answer(status: Int, name: String) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(fixture(name))

    private fun noNetwork() = MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)

    private fun RecordedRequest.bodyJson(): JsonObject = json.parseToJsonElement(body.readUtf8()).jsonObject

    @Test
    fun `a day is asked for by its profile and date and read with its target, its plan and its entries`() {
        server.enqueue(answer(200, "diary-day"))

        val read = runBlocking { repository().day(profileId, day) }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/diary/day", asked.encodedPath)
        assertEquals(mapOf("profileId" to profileId, "date" to "2026-10-31"), asked.queryParameterNames.associateWith { asked.queryParameter(it) })
        assertEquals(Nutrition(1650.0, 103.0, 55.0, 186.0), read.target)
        assertTrue(read.targetFromPlan)
        assertEquals(Nutrition(1993.0, 107.0, 76.0, 221.0), read.eaten)
        assertTrue(read.estimated)
        val plan = checkNotNull(read.plan)
        assertEquals("over", plan.offTarget)
        // What the server says of sizing the day again: here its meals cannot come any closer.
        assertFalse(plan.resizes)
        assertEquals(805.0, plan.calorieDelta, 0.0)
        assertEquals(listOf("breakfast", "lunch", "snack", "dinner"), plan.meals.map { it.slot })
        assertEquals(listOf(true, false, false, false), plan.meals.map { it.eaten })
        assertEquals(448.0, plan.meals.first().calories)
    }

    @Test
    fun `a meal of the plan names what was put on its plate beside the dish, its figures counting it`() {
        val answer = json.parseToJsonElement(fixture("diary-day")).jsonObject
        val plan = answer.getValue("plan").jsonObject
        val meals = plan.getValue("meals").jsonArray
        val topped = JsonObject(
            meals[0].jsonObject + ("topping" to json.parseToJsonElement("""{"name":"Large egg","display":{"quantity":2,"unit":"piece","grams":110}}""")),
        )
        val body = JsonObject(answer + ("plan" to JsonObject(plan + ("meals" to JsonArray(listOf(topped) + meals.drop(1))))))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(body.toString()))

        val read = checkNotNull(runBlocking { repository().day(profileId, day) }.plan)

        assertEquals(DiaryTopping("Large egg", 2.0, "piece", 110.0), read.meals.first().topping)
        assertEquals(448.0, read.meals.first().calories)
        assertNull(read.meals[1].topping)
    }

    @Test
    fun `a day says the alcohol of what was eaten where its products hold some, and nothing of it elsewhere`() {
        val answer = json.parseToJsonElement(fixture("diary-day")).jsonObject
        val body = JsonObject(answer + ("eatenAlcohol" to json.parseToJsonElement("""{"grams":19.7,"calories":138}""")))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(body.toString()))

        assertEquals(EatenAlcohol(19.7, 138.0), runBlocking { repository().day(profileId, day) }.eatenAlcohol)

        server.enqueue(answer(200, "diary-day"))
        assertNull(runBlocking { repository().day(profileId, day) }.eatenAlcohol)
    }

    @Test
    fun `a day reads the profile's meals with their shares, none from an instance that does not say`() {
        val withMeals = json.parseToJsonElement(fixture("diary-day")).jsonObject.let { day ->
            JsonObject(
                day + ("meals" to json.parseToJsonElement("""[{"mealType":"breakfast","target":593},{"mealType":"lunch","target":null}]""")),
            )
        }.toString()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(withMeals))
        server.enqueue(answer(200, "diary-day"))

        assertEquals(listOf(DayMeal("breakfast", 593), DayMeal("lunch", null)), runBlocking { repository().day(profileId, day) }.meals)
        assertNull(runBlocking { repository().day(profileId, day) }.meals)
    }

    @Test
    fun `an entry reads as what it is of, how much of it there was and what it comes to`() {
        server.enqueue(answer(200, "diary-day"))

        val entries = runBlocking { repository().day(profileId, day) }.entries.associateBy { it.name }

        val recipe = entries.getValue("Apple oat chia bites with peanut butter")
        assertEquals("recipe", recipe.kind)
        assertEquals(1.5, recipe.servings)
        assertNull(recipe.amount)
        assertEquals(339.0, recipe.calories)
        val egg = entries.getValue("Large egg")
        assertEquals("ingredient", egg.kind)
        assertNull(egg.servings)
        assertEquals(DiaryAmount(2.0, "piece", 2.0, "piece", 55.0), egg.amount)
        val soup = entries.getValue("Grandma's soup")
        assertTrue(soup.estimated)
        assertEquals(Macros(38.0, 20.0, 68.0), soup.macros)
    }

    @Test
    fun `a day read is kept, and read back the same without a network, saying when it was read`() {
        server.enqueue(answer(200, "diary-day"))
        val diary = repository()
        val before = System.currentTimeMillis()

        val read = runBlocking { diary.day(profileId, day) }

        val copy = checkNotNull(runBlocking { diary.keptDay(profileId, day) })
        assertEquals(read, copy.copy(syncedAt = null))
        assertTrue(checkNotNull(copy.syncedAt) >= before)
        assertNull(runBlocking { diary.keptDay(profileId, day.minusDays(1)) })
    }

    @Test
    fun `a day is written for the phone and read back on the work dispatcher, never on the thread that asks for it`() {
        server.enqueue(answer(200, "diary-day"))
        val worker = Executors.newSingleThreadExecutor { Thread(it, "day-work") }
        val threads = mutableListOf<String>()
        val spied = spyk(json)
        every { spied.encodeToString(any<SerializationStrategy<Any?>>(), any()) } answers {
            threads += "written on ${Thread.currentThread().name.substringBefore(' ')}"
            callOriginal()
        }
        every { spied.decodeFromString(any<DeserializationStrategy<Any?>>(), any<String>()) } answers {
            threads += "read on ${Thread.currentThread().name.substringBefore(' ')}"
            callOriginal()
        }
        val diary = repository(written = spied, work = worker.asCoroutineDispatcher())

        runBlocking { diary.day(profileId, day) }
        runBlocking { diary.keptDay(profileId, day) }
        worker.shutdown()

        assertEquals(listOf("written on day-work", "read on day-work"), threads)
    }

    @Test
    fun `what can no longer be read of a day kept is dropped, and read as nothing`() {
        kept.days[profileId to "2026-10-31"] = CachedDiaryDay(profileId, "2026-10-31", "{\"not\":\"a day\"}", 1L)

        assertNull(runBlocking { repository().keptDay(profileId, day) })
        assertTrue(kept.days.isEmpty())
    }

    @Test
    fun `a day read long ago is forgotten when another is read, one read lately stays`() {
        val now = System.currentTimeMillis()
        kept.days[profileId to "2026-01-01"] = CachedDiaryDay(profileId, "2026-01-01", "{}", now - Duration.ofDays(15).toMillis())
        kept.days[profileId to "2026-10-20"] = CachedDiaryDay(profileId, "2026-10-20", "{}", now - Duration.ofDays(13).toMillis())
        server.enqueue(answer(200, "diary-day"))

        runBlocking { repository().day(profileId, day) }

        assertEquals(setOf("2026-10-20", "2026-10-31"), kept.days.keys.map { it.second }.toSet())
    }

    @Test
    fun `a profile the API says is not there takes what is kept of its diary with it, and only its`() {
        kept.days[profileId to "2026-10-30"] = CachedDiaryDay(profileId, "2026-10-30", "{}", System.currentTimeMillis())
        kept.days["other" to "2026-10-30"] = CachedDiaryDay("other", "2026-10-30", "{}", System.currentTimeMillis())
        server.enqueue(MockResponse().setResponseCode(404).setHeader("Content-Type", "application/json").setBody("""{"statusCode":404,"error":"PROFILE_NOT_FOUND","message":"Profile not found."}"""))

        val refused = assertThrows(ApiException::class.java) { runBlocking { repository().day(profileId, day) } }

        assertEquals("PROFILE_NOT_FOUND", refused.code)
        assertEquals(setOf("other"), kept.days.keys.map { it.first }.toSet())
    }

    @Test
    fun `a recipe is written in servings, under a key of its own`() {
        server.enqueue(answer(201, "diary-entry-recipe"))

        val submitted = runBlocking { repository().add(profileId, day, NewDiaryEntry.OfRecipe("breakfast", "r", "Bites", 226.0, 1.5)) }

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/diary/entries", sent.requestUrl!!.encodedPath)
        UUID.fromString(sent.getHeader("Idempotency-Key"))
        val body = sent.bodyJson()
        assertEquals(setOf("profileId", "date", "mealType", "kind", "recipeId", "servings"), body.keys)
        assertEquals("recipe", body.getValue("kind").jsonPrimitive.content)
        assertEquals(1.5, body.getValue("servings").jsonPrimitive.double, 0.0)
        assertEquals(339.0, (submitted as Submitted.Sent).answer.entry.calories)
    }

    @Test
    fun `an entry written, sent or kept, takes down the phone's reminder to write its day down, and a day copied does once it held something`() {
        server.enqueue(answer(201, "diary-entry-recipe"))
        server.enqueue(answer(201, "diary-copy"))
        server.enqueue(MockResponse().setResponseCode(201).setHeader("Content-Type", "application/json").setBody(
            fixture("diary-copy").replace(Regex("\"copied\":\\s*\\d+"), "\"copied\":0"),
        ))
        val diary = repository()
        val to = LocalDate.parse("2026-10-30")

        runBlocking { diary.add(profileId, day, NewDiaryEntry.OfRecipe("breakfast", "r", "Bites", 226.0, 1.5)) }
        verify(exactly = 1) { shade.takeDown(profileId, day) }
        runBlocking { diary.copy(profileId, day, to) }
        verify(exactly = 1) { shade.takeDown(profileId, to) }
        // Nothing copied writes nothing.
        runBlocking { diary.copy(profileId, day.minusDays(1), to) }
        verify(exactly = 1) { shade.takeDown(profileId, to) }
    }

    @Test
    fun `what was eaten often at a meal and lately is read for the meal asked, each in its last amount, a kind this version does not know left out`() {
        server.enqueue(answer(200, "diary-recent"))

        val offered = runBlocking { repository().eatenBefore(profileId, "breakfast") }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/diary/recent", asked.encodedPath)
        assertEquals(profileId, asked.queryParameter("profileId"))
        assertEquals("breakfast", asked.queryParameter("mealType"))
        val egg = offered.often[0] as EatenBefore.OfIngredient
        assertEquals(listOf("Large egg", 2.0, "piece", 143), listOf(egg.ingredient.name, egg.quantity, egg.unit, egg.calories))
        // A meal of one's own with the figures that were given; those estimated are not there.
        assertEquals(EatenBefore.OwnMeal("Coffee with milk", 1.0, 60.0, 3.0, null, null, 60), offered.often[1])
        assertEquals(2, offered.lately.size)
        assertEquals(1.5, (offered.lately[0] as EatenBefore.OfRecipe).servings, 0.0)
        assertEquals(30.0, (offered.lately[1] as EatenBefore.OfProduct).quantity, 0.0)
    }

    @Test
    fun `an entry of today is read back with what it did to the day of the plan the diary shows`() {
        server.enqueue(answer(201, "diary-entry-plan-resized"))

        val submitted = runBlocking { repository().add(profileId, day, NewDiaryEntry.OwnMeal("snack", "Cake", 1.0, 300.0, null, null, null)) }

        val written = (submitted as Submitted.Sent).answer
        assertEquals("5989d1d5-4db2-4d1e-88b0-ca11e4a173a8", written.planChange?.plan?.id)
        assertNotNull(written.planChange?.rebalance)
    }

    @Test
    fun `an entry the plan does not follow is read back with no change of it`() {
        server.enqueue(answer(201, "diary-entry-recipe"))

        val submitted = runBlocking { repository().add(profileId, day, NewDiaryEntry.OfRecipe("breakfast", "r", "Bites", 226.0, 1.5)) }

        assertNull((submitted as Submitted.Sent).answer.planChange)
    }

    @Test
    fun `an ingredient is written in an amount of a unit`() {
        server.enqueue(answer(201, "diary-entry-pieces"))

        runBlocking { repository().add(profileId, day, NewDiaryEntry.OfIngredient("second_breakfast", "i", "Large egg", "piece", 2.0, "piece")) }

        val body = server.takeRequest().bodyJson()
        assertEquals(setOf("profileId", "date", "mealType", "kind", "ingredientId", "amount"), body.keys)
        assertEquals("ingredient", body.getValue("kind").jsonPrimitive.content)
        val amount = body.getValue("amount").jsonObject
        assertEquals(2.0, amount.getValue("quantity").jsonPrimitive.double, 0.0)
        assertEquals("piece", amount.getValue("unit").jsonPrimitive.content)
    }

    @Test
    fun `a product is written in an amount, by its id, and waits like any entry`() {
        server.enqueue(noNetwork())
        val queue = changeQueue()
        val entry = NewDiaryEntry.OfProduct("snack", "33333333-3333-4333-8333-333333333333", "Mleko, Mlekovita", "ml", 250.0, 150.0)

        val kept = runBlocking { repository(queue).add(profileId, day, entry) }

        assertTrue(kept is Submitted.Kept)
        server.takeRequest()
        val waiting = runBlocking { queue.waiting.first() }.single().change as QueuedChange.DiaryAdded
        assertEquals("33333333-3333-4333-8333-333333333333", waiting.productId)
        assertEquals(250.0, waiting.quantity)
        assertEquals("ml", waiting.unit)
        assertEquals(150.0, waiting.calories)

        server.enqueue(answer(201, "diary-entry-estimated"))
        runBlocking { repository(queue).send(waiting) }
        val sent = server.takeRequest().bodyJson()
        assertEquals("product", sent["kind"]?.jsonPrimitive?.content)
        assertEquals("33333333-3333-4333-8333-333333333333", sent["productId"]?.jsonPrimitive?.content)
        assertEquals(250.0, sent["quantity"]?.jsonPrimitive?.double)
        assertFalse("amount" in sent)
        assertFalse("nutrition" in sent)
    }

    @Test
    fun `a code is asked for at its own address, and its product read as the instance says it`() {
        server.enqueue(answer(200, "product"))

        val product = runBlocking { repository().product("5900512320359") }

        assertEquals("/api/products/code/5900512320359", server.takeRequest().path)
        assertEquals("Mleko WYPASIONE 3,2%", product.name)
        assertEquals("Mlekovita", product.brand)
        assertEquals("ml", product.unit)
        assertEquals(250.0, product.servingAmount)
        assertEquals(1000.0, product.packAmount)
        assertEquals(60.0, product.calories)
        assertNull(product.fiber)
        assertFalse(product.doubtful)
    }

    @Test
    fun `a search of products is by its words`() {
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody("{\"items\":[${fixture("product")}]}"))

        val found = runBlocking { repository().products("mleko laciate") }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/products", asked.encodedPath)
        assertEquals("mleko laciate", asked.queryParameter("search"))
        assertEquals(listOf("Mleko WYPASIONE 3,2%"), found.map { it.name })
    }

    @Test
    fun `a code nobody knows is the API's refusal`() {
        server.enqueue(MockResponse().setResponseCode(404).setHeader("Content-Type", "application/json").setBody("{\"statusCode\":404,\"error\":\"PRODUCT_NOT_FOUND\",\"message\":\"No.\"}"))

        val refusal = assertThrows(ApiException::class.java) { runBlocking { repository().product("5900512320359") } }

        assertEquals("PRODUCT_NOT_FOUND", refusal.code)
    }

    @Test
    fun `a meal of one's own is written by its figures, and a macronutrient left out is not sent at all, for the API to estimate`() {
        server.enqueue(answer(201, "diary-entry-estimated"))

        val submitted = runBlocking { repository().add(profileId, day, NewDiaryEntry.OwnMeal("dinner", "  Grandma's soup ", 2.0, 300.0, null, null, null)) }

        val body = server.takeRequest().bodyJson()
        assertEquals(setOf("profileId", "date", "mealType", "kind", "name", "servings", "nutrition"), body.keys)
        assertEquals("meal", body.getValue("kind").jsonPrimitive.content)
        assertEquals("Grandma's soup", body.getValue("name").jsonPrimitive.content)
        assertEquals(setOf("calories"), body.getValue("nutrition").jsonObject.keys)
        assertTrue((submitted as Submitted.Sent).answer.entry.estimated)
    }

    @Test
    fun `without a network an entry waits, and is sent with the same key once there is one, the server writing it once`() {
        val changes = MemoryChanges()
        val queue = changeQueue(changes)
        val diary = repository(queue)
        server.enqueue(noNetwork())

        val submitted = runBlocking { diary.add(profileId, day, NewDiaryEntry.OwnMeal("dinner", "Soup", 1.0, 300.0, null, null, null)) }

        assertEquals(Submitted.Kept(offline = true), submitted)
        val waiting = runBlocking { queue.waiting.first() }.single().change as QueuedChange.DiaryAdded
        assertEquals("Soup", waiting.name)
        assertEquals("2026-10-31", waiting.date)
        server.takeRequest()

        server.enqueue(answer(201, "diary-entry-estimated"))
        assertEquals(Drained.EMPTY, runBlocking { queue.drain { diary.send(it as QueuedChange.DiaryAdded) } })

        val sent = server.takeRequest()
        assertEquals(waiting.key, sent.getHeader("Idempotency-Key"))
        assertEquals(setOf("calories"), sent.bodyJson().getValue("nutrition").jsonObject.keys)
        assertTrue(changes.all.isEmpty())
    }

    @Test
    fun `an entry the server refuses for its day stays with the refusal, and is not sent again`() {
        val changes = MemoryChanges()
        val queue = changeQueue(changes)
        val diary = repository(queue)
        server.enqueue(noNetwork())
        runBlocking { diary.add(profileId, day, NewDiaryEntry.OwnMeal("dinner", "Soup", 1.0, 300.0, null, null, null)) }
        server.takeRequest()

        server.enqueue(answer(409, "diary-day-too-old"))
        runBlocking { queue.drain { diary.send(it as QueuedChange.DiaryAdded) } }

        assertEquals("DIARY_DAY_TOO_OLD", changes.all.single().refusedCode)
        assertFalse(runBlocking { queue.anyWaiting() })
    }

    @Test
    fun `a change of an entry sends what changes, by its id, and is read back as the API keeps it`() {
        server.enqueue(answer(200, "diary-entry-changed"))

        val submitted = runBlocking { repository().change(profileId, "e", "lunch", null, 300.0) }

        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/diary/entries/e", sent.requestUrl!!.encodedPath)
        assertEquals(setOf("mealType", "quantity"), sent.bodyJson().keys)
        val answer = (submitted as Submitted.Sent).answer.entry
        assertEquals("lunch", answer.slot)
        assertEquals(300.0, answer.amount?.quantity)
        assertEquals(58.0, answer.calories)
    }

    @Test
    fun `an entry of a product goes on to a product of one's own at once, by that product's id, with the meal asked for`() {
        server.enqueue(answer(200, "diary-entry-changed"))

        val entry = runBlocking { repository().toOwnProduct("e", "p", "lunch", null) }.entry

        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/diary/entries/e", sent.requestUrl!!.encodedPath)
        val body = sent.bodyJson()
        assertEquals(setOf("mealType", "productId"), body.keys)
        assertEquals("p", body.getValue("productId").jsonPrimitive.content)
        assertEquals("lunch", entry.slot)
    }

    @Test
    fun `an entry taken out that the server no longer has was taken out, and a change of one is refused and said`() {
        val changes = MemoryChanges()
        val queue = changeQueue(changes)
        val diary = repository(queue)
        server.enqueue(noNetwork())
        server.enqueue(answer(404, "diary-entry-unknown"))
        runBlocking { diary.remove(profileId, "gone") }
        server.takeRequest()

        runBlocking { queue.drain { diary.send(it as QueuedChange.DiaryRemoved) } }

        assertEquals("/api/diary/entries/gone", server.takeRequest().requestUrl!!.encodedPath)
        assertTrue(changes.all.isEmpty())

        // A client of its own: a connection kept open does not meet the disconnection.
        val again = repository(queue)
        server.enqueue(noNetwork())
        server.enqueue(answer(404, "diary-entry-unknown"))
        runBlocking { again.change(profileId, "gone", null, 2.0, null) }
        server.takeRequest()
        runBlocking { queue.drain { again.send(it as QueuedChange.DiaryChanged) } }

        assertEquals("DIARY_ENTRY_NOT_FOUND", changes.all.single().refusedCode)
    }

    @Test
    fun `a day is copied under a key of its own, and the day it leaves is the one kept`() {
        server.enqueue(answer(201, "diary-copy"))
        val to = LocalDate.parse("2026-10-30")
        val diary = repository()

        val copied = runBlocking { diary.copy(profileId, day, to) }

        val sent = server.takeRequest()
        assertEquals("/api/diary/copy", sent.requestUrl!!.encodedPath)
        UUID.fromString(sent.getHeader("Idempotency-Key"))
        assertEquals(setOf("profileId", "from", "to"), sent.bodyJson().keys)
        assertEquals(6, copied.copied)
        assertEquals(6, copied.day.entries.size)
        assertNotNull(runBlocking { diary.keptDay(profileId, to) })
    }

    @Test
    fun `an ingredient found reads with the units the API converts, what a piece of it is called and weighs, and what it holds`() {
        server.enqueue(answer(200, "ingredients-search-egg"))

        val found = runBlocking { repository().ingredients("egg") }

        assertEquals("/api/ingredients", server.takeRequest().requestUrl!!.encodedPath)
        val egg = found.first()
        assertTrue(egg.units.isNotEmpty())
        assertNotNull(egg.caloriesPer100)
        assertEquals("g", egg.canonicalUnit)
        assertEquals("piece", egg.pieceName)
        assertEquals(55.0, egg.gramsPerPiece)
    }

    @Test
    fun `the diary's files are asked for by the profile and the span, and read with their days and everything eaten`() {
        val body = """{"from":"2026-11-05","to":"2026-12-04","days":[{"date":"2026-12-04","target":{"calories":2135,"protein":120,"fat":70,"carbs":250},"eaten":{"calories":320,"protein":20,"fat":11,"carbs":36},"waterMl":null,"weightKg":71.6}],"entries":[{"date":"2026-12-04","mealType":"lunch","name":"Soup","servings":1,"quantity":null,"unit":null,"calories":320,"protein":20,"fat":11,"carbs":36,"alcohol":null,"estimated":true,"fromPlan":false}]}"""
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(body))

        val file = runBlocking { repository().export(profileId, LocalDate.parse("2026-11-05"), LocalDate.parse("2026-12-04")) }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/diary/export", asked.encodedPath)
        assertEquals(mapOf("profileId" to profileId, "from" to "2026-11-05", "to" to "2026-12-04"), asked.queryParameterNames.associateWith { asked.queryParameter(it) })
        assertEquals(71.6, file.days.single().weightKg)
        assertEquals("Soup", file.entries.single().name)
        assertTrue(file.entries.single().estimated)
    }

    @Test
    fun `a week in sum is asked for by its profile and its last day, and read with what it ate, drank and where the weight leads`() {
        server.enqueue(answer(200, "week-summary"))
        server.enqueue(answer(200, "week-summary-empty"))
        val diary = repository()

        val week = runBlocking { diary.week(profileId, LocalDate.parse("2026-11-06")) }
        val empty = runBlocking { diary.week(profileId, LocalDate.parse("2026-11-06")) }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/diary/week", asked.encodedPath)
        assertEquals(mapOf("profileId" to profileId, "to" to "2026-11-06"), asked.queryParameterNames.associateWith { asked.queryParameter(it) })
        assertEquals(
            WeekSummary(
                from = LocalDate.parse("2026-10-31"),
                to = LocalDate.parse("2026-11-06"),
                counted = 5,
                empty = 2,
                eaten = Nutrition(2440.0, 122.0, 81.0, 300.0),
                target = Nutrition(2416.0, 151.0, 81.0, 272.0),
                withinTarget = 5,
                water = WeekWater(counted = 5, averageMl = 1840, target = 2000, reached = 3),
                weight = WeightTrend(kgPerWeek = -0.23, targetKg = 85.0, reachesTargetOn = LocalDate.parse("2027-04-03")),
            ),
            week,
        )
        // A week with nothing written: no averages, no water, no trend; the target weight all the same.
        assertEquals(null, empty.eaten)
        assertEquals(null, empty.water!!.averageMl)
        assertEquals(WeightTrend(null, 63.5, null), empty.weight)
    }

    @Test
    fun `a week in sum reads that the weight reaches its target out of sight, which an older instance does not say`() {
        val week = json.parseToJsonElement(fixture("week-summary")).jsonObject
        val weight = week.getValue("weight").jsonObject - "targetOutOfSight"
        fun answer(said: Map<String, JsonPrimitive>) = MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
            .setBody(JsonObject(week + ("weight" to JsonObject(weight + said))).toString())
        server.enqueue(answer(mapOf("reachesTargetOn" to JsonNull, "targetOutOfSight" to JsonPrimitive(true))))
        server.enqueue(answer(emptyMap()))

        val far = runBlocking { repository().week(profileId, LocalDate.parse("2026-11-06")) }.weight
        val older = runBlocking { repository().week(profileId, LocalDate.parse("2026-11-06")) }.weight

        assertEquals(null, far.reachesTargetOn)
        assertEquals(true, far.targetOutOfSight)
        assertEquals(false, older.targetOutOfSight)
    }

    @Test
    fun `a week in sum reads the day of the target weight and how many weeks before it the weight gets there, after it as under nothing`() {
        fun withGoal(weeks: Int) = json.parseToJsonElement(fixture("week-summary")).jsonObject.let { week ->
            val weight = week.getValue("weight").jsonObject
            JsonObject(week + ("weight" to JsonObject(weight + mapOf("targetBy" to JsonPrimitive("2027-03-20"), "weeksBeforeTargetBy" to JsonPrimitive(weeks)))))
        }.toString()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(withGoal(2)))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(withGoal(-3)))

        val ahead = runBlocking { repository().week(profileId, LocalDate.parse("2026-11-06")) }.weight
        val behind = runBlocking { repository().week(profileId, LocalDate.parse("2026-11-06")) }.weight

        assertEquals(LocalDate.parse("2027-03-20"), ahead.targetBy)
        assertEquals(2, ahead.weeksBeforeTargetBy)
        assertEquals(-3, behind.weeksBeforeTargetBy)
        assertEquals(LocalDate.parse("2027-04-03"), ahead.reachesTargetOn)
    }

    @Test
    fun `the week of a profile that does not track water says nothing of water, what its days hold of it included`() {
        server.enqueue(answer(200, "week-summary-not-tracking-water"))

        val week = runBlocking { repository().week(profileId, LocalDate.parse("2026-11-07")) }

        assertEquals(null, week.water)
    }

    @Test
    fun `the real expenditure is asked for by its profile, and a correction proposed is taken with the profile named`() {
        server.enqueue(answer(200, "expenditure-proposed"))
        server.enqueue(answer(200, "expenditure-kept"))
        val diary = repository()

        val proposed = runBlocking { diary.expenditure(profileId) }
        val taken = runBlocking { diary.acceptExpenditure(profileId) }

        val asked = server.takeRequest().requestUrl!!
        assertEquals("/api/diary/expenditure", asked.encodedPath)
        assertEquals(profileId, asked.queryParameter("profileId"))
        assertEquals(Expenditure("proposed", estimate = 2710, maintenance = 2966, correction = -260, target = 2416, targetCorrected = 2156), proposed)
        assertTrue(proposed.proposed)

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/diary/expenditure/accept", sent.requestUrl!!.encodedPath)
        assertEquals(mapOf("profileId" to profileId), json.parseToJsonElement(sent.body.readUtf8()).jsonObject.mapValues { it.value.jsonPrimitive.content })
        // Kept: nothing is proposed any more, and the target holds the correction.
        assertEquals("kept", taken.state)
        assertEquals(false, taken.proposed)
        assertEquals(2156, taken.target)
    }
}
