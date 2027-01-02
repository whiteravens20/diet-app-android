// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import net.whiteravens.dietapp.BuildConfig
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.remote.AuthApiService
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.BreakfastsOffer
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.LessWasteEffect
import net.whiteravens.dietapp.domain.MacroKindChoices
import net.whiteravens.dietapp.domain.allergensOffered
import net.whiteravens.dietapp.domain.cuisinesOffered
import net.whiteravens.dietapp.domain.ServerProbe
import net.whiteravens.dietapp.domain.ServerVersion
import net.whiteravens.dietapp.domain.OperatorAiTerms
import net.whiteravens.dietapp.domain.Supply
import net.whiteravens.dietapp.domain.SupplyLevel
import net.whiteravens.dietapp.domain.WasteRules
import net.whiteravens.dietapp.testing.clientHeaders
import net.whiteravens.dietapp.testing.fixture
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.net.ssl.SSLHandshakeException

/**
 * The server's version as the app asks for it, with `GET /config` through the client the app
 * uses for it, against a local server. The answers are the one a running backend gave
 * (`config.json`, of the version in contract/API_VERSION), and that answer with another
 * version in it.
 */
class ServerRepositoryTest {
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

    private fun repository(): ServerRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        return ServerRepository(AppModule.authApi(AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys()), json), json)
    }

    private fun asked(): ServerVersion {
        val repository = repository()
        runBlocking { repository.refresh() }
        return repository.version.value
    }

    private fun answer(body: String, status: Int = 200) = MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    /** The captured answer, with [version] where the backend named its own. */
    private fun configOfVersion(version: String): String {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val instance = captured.getValue("instance").jsonObject
        return JsonObject(captured + ("instance" to JsonObject(instance + ("version" to JsonPrimitive(version))))).toString()
    }

    @Test
    fun `the version the build was checked against is asked for at the config route and needs no word`() {
        server.enqueue(answer(fixture("config")))

        assertEquals(ServerVersion.Checked, asked())
        assertEquals("/api/config", server.takeRequest().path)
    }

    @Test
    fun `what the instance allows an account and what its catalogue holds are kept from the same answer`() {
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }

        val rules = checkNotNull(repository.rules.value)
        assertEquals(2, rules.maxProfiles)
        assertEquals(Supply(SupplyLevel.ENOUGH, recipes = 62, fewerMeals = 2), rules.supplyOf("balanced", 3))
        assertEquals(Supply(SupplyLevel.ENOUGH, recipes = 57, fewerMeals = 4), rules.supplyOf("balanced", 5))
    }

    @Test
    fun `a profile may name the day of its target weight where the instance says so, and not where it says nothing`() {
        // The answer captured came from an instance that named nothing of profiles.
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val profiles = captured["profiles"]?.jsonObject ?: JsonObject(emptyMap())
        server.enqueue(answer(JsonObject(captured + ("profiles" to JsonObject(profiles + ("goalDate" to JsonPrimitive(true))))).toString()))
        server.enqueue(answer(JsonObject(captured + ("profiles" to JsonObject(profiles - "goalDate"))).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertTrue(checkNotNull(repository.rules.value).goalDate)
        runBlocking { repository.refresh() }
        assertFalse(checkNotNull(repository.rules.value).goalDate)
    }

    @Test
    fun `a profile may show each meal's share of the day where the instance says so, and not where it says nothing`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val profiles = captured["profiles"]?.jsonObject ?: JsonObject(emptyMap())
        server.enqueue(answer(JsonObject(captured + ("profiles" to JsonObject(profiles + ("mealShares" to JsonPrimitive(true))))).toString()))
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertTrue(checkNotNull(repository.rules.value).mealShares)
        runBlocking { repository.refresh() }
        assertFalse(checkNotNull(repository.rules.value).mealShares)
    }

    @Test
    fun `what a plan that wastes less does on each diet is kept as the instance measured it`() {
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }

        val rules = checkNotNull(repository.rules.value)
        assertEquals(LessWasteEffect(pantryNow = 64, pantryLess = 67, packsNow = 62, packsLess = 74, fewerRecipes = 39), rules.lessWaste["keto"])
        assertEquals(setOf("balanced", "high_protein", "low_carb", "vegetarian", "vegan", "keto", "mediterranean"), rules.lessWaste.keys)
        assertEquals(LessWasteEffect(pantryNow = 64, pantryLess = 37, packsNow = 62, packsLess = 87, fewerRecipes = 61), rules.noWaste["keto"])
        assertEquals(rules.lessWaste.keys, rules.noWaste.keys)
    }

    @Test
    fun `how the two levels of a plan that wastes less plan is kept as the instance says it, and is unknown where it says nothing`() {
        server.enqueue(answer(fixture("config")))
        server.enqueue(answer(fixture("config").replace(Regex(""",\s*"waste":\s*\{"less":\s*\{[^}]*},\s*"none":\s*\{[^}]*}}"""), "")))
        val repository = repository()

        runBlocking { repository.refresh() }
        val said = checkNotNull(repository.rules.value).waste
        runBlocking { repository.refresh() }
        val unsaid = checkNotNull(repository.rules.value).waste

        assertEquals(
            WasteRules(restsLess = 3, restsNone = 5, daysInARow = 3, timesAWeek = 5, twiceADay = true, meatAndFishDays = 3, otherDays = 5),
            said,
        )
        assertNull(unsaid)
    }

    @Test
    fun `what the instance offers of products is kept, and one that says nothing of them offers none`() {
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }

        assertEquals(true, repository.rules.value?.productsOffered)
        assertEquals(true, repository.rules.value?.productLookups)

        server.enqueue(answer("{\"instance\":{\"version\":\"0.1.0\"},\"turnstile\":{\"enabled\":false}}"))
        runBlocking { repository.refresh() }

        assertEquals(false, repository.rules.value?.productsOffered)
        assertEquals(false, repository.rules.value?.productLookups)
    }

    @Test
    fun `a product of one's own says its alcohol only where the instance takes it`() {
        val config = { alcohol: String ->
            "{\"instance\":{\"version\":\"0.1.0\"},\"turnstile\":{\"enabled\":false},\"products\":{\"offered\":true,\"lookups\":false$alcohol}}"
        }
        server.enqueue(answer(config(",\"alcohol\":true")))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertEquals(true, repository.rules.value?.productAlcohol)

        server.enqueue(answer(config("")))
        runBlocking { repository.refresh() }
        assertEquals(false, repository.rules.value?.productAlcohol)
    }

    @Test
    fun `the catalogue's supply is kept as the API says it, and a level this version does not know is left out`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val vegan = json.parseToJsonElement(
            """{"3":{"level":"thin","recipes":2,"fewerMeals":2},"4":{"level":"none","recipes":0,"fewerMeals":3},"5":{"level":"plenty","recipes":50,"fewerMeals":4}}""",
        )
        val supply = captured.getValue("catalogue").jsonObject.getValue("supply").jsonObject
        server.enqueue(answer(JsonObject(captured + ("catalogue" to JsonObject(mapOf("supply" to JsonObject(supply + ("vegan" to vegan)))))).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }

        val rules = checkNotNull(repository.rules.value)
        assertEquals(Supply(SupplyLevel.THIN, recipes = 2, fewerMeals = 2), rules.supplyOf("vegan", 3))
        assertEquals(Supply(SupplyLevel.NONE, recipes = 0, fewerMeals = 3), rules.supplyOf("vegan", 4))
        assertEquals(null, rules.supplyOf("vegan", 5))
        assertEquals(Supply(SupplyLevel.ENOUGH, recipes = 62, fewerMeals = 2), rules.supplyOf("balanced", 3))
    }

    @Test
    fun `whom to ask for the use of the instance's AI is kept where the operator published it`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val instance = captured.getValue("instance").jsonObject
        server.enqueue(answer(fixture("config")))
        server.enqueue(answer(JsonObject(captured + ("instance" to JsonObject(instance + ("operatorContact" to JsonPrimitive("operator@example.test"))))).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertEquals(null, repository.rules.value?.operatorContact)
        runBlocking { repository.refresh() }

        assertEquals("operator@example.test", repository.rules.value?.operatorContact)
    }

    @Test
    fun `the terms of the instance's own AI are kept as it says them, and there are none where it offers none`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val terms = json.parseToJsonElement("""{"dataPolicy":"no_training","access":"approved","monthlyLimit":40,"instanceMonthlyLimit":1000}""")
        val ai = JsonObject(mapOf("ollamaUserPolicy" to JsonPrimitive("allowlist"), "operator" to terms))
        server.enqueue(answer(fixture("config")))
        server.enqueue(answer(JsonObject(captured + ("ai" to ai)).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertEquals(null, repository.rules.value?.operatorAi)
        runBlocking { repository.refresh() }

        assertEquals(OperatorAiTerms("no_training", "approved", 40, 1000), repository.rules.value?.operatorAi)
    }

    @Test
    fun `where the instance's users find help is kept where the operator published a page for it`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val instance = captured.getValue("instance").jsonObject
        server.enqueue(answer(fixture("config")))
        server.enqueue(answer(JsonObject(captured + ("instance" to JsonObject(instance + ("supportUrl" to JsonPrimitive("https://help.example.test/diet"))))).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }
        assertEquals(null, repository.rules.value?.supportUrl)
        runBlocking { repository.refresh() }

        assertEquals("https://help.example.test/diet", repository.rules.value?.supportUrl)
    }

    @Test
    fun `a page for help that an older instance publishes over plain http is not kept`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val instance = captured.getValue("instance").jsonObject
        server.enqueue(answer(JsonObject(captured + ("instance" to JsonObject(instance + ("supportUrl" to JsonPrimitive("http://help.example.test/diet"))))).toString()))
        val repository = repository()

        runBlocking { repository.refresh() }

        assertEquals(null, repository.rules.value?.supportUrl)
    }

    @Test
    fun `an instance that does not say how many profiles an account may have allows the API's default`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        server.enqueue(answer(JsonObject(captured - "accounts" - "catalogue").toString()))
        val repository = repository()

        runBlocking { repository.refresh() }

        assertEquals(InstanceRules.DEFAULT_MAX_PROFILES, repository.rules.value?.maxProfiles)
        assertEquals(emptyMap<String, Map<Int, Supply>>(), repository.rules.value?.catalogueSupply)
    }

    @Test
    fun `a server of another version is named, beside the version the build was checked against`() {
        server.enqueue(answer(configOfVersion("0.20.0")))

        assertEquals(ServerVersion.Other(server = "0.20.0", checkedAgainst = BuildConfig.API_VERSION), asked())
    }

    @Test
    fun `an answer without a version is one of a version the app does not support`() {
        server.enqueue(answer("""{"instance":{}}"""))

        assertEquals(ServerVersion.Unsupported, asked())
    }

    @Test
    fun `an answer that is not JSON is one of a version the app does not support`() {
        server.enqueue(answer("<!doctype html><title>Not the API</title>").setHeader("Content-Type", "text/html"))

        assertEquals(ServerVersion.Unsupported, asked())
    }

    @Test
    fun `a server without the config route runs a version the app does not support`() {
        server.enqueue(answer("""{"statusCode":404,"error":"NOT_FOUND","message":"Not found."}""", status = 404))

        assertEquals(ServerVersion.Unsupported, asked())
    }

    @Test
    fun `a server that fails says nothing about its version`() {
        server.enqueue(answer("""{"statusCode":500,"error":"INTERNAL","message":"Failed."}""", status = 500))

        assertEquals(ServerVersion.Unknown, asked())
    }

    @Test
    fun `no answer says nothing about the version`() {
        val repository = repository()
        server.shutdown()

        runBlocking { repository.refresh() }

        assertEquals(ServerVersion.Unknown, repository.version.value)
    }

    private fun probed(address: String = server.url("/api/").toString()): ServerProbe = runBlocking { repository().probe(address) }

    @Test
    fun `an address where the API is up answers, asked at its health route`() {
        server.enqueue(answer(HEALTH_UP))

        assertEquals(ServerProbe.Answers, probed())
        assertEquals("/api/health", server.takeRequest().path)
    }

    @Test
    fun `an API whose database is down is named for it`() {
        server.enqueue(answer(HEALTH_DOWN, status = 503))

        assertEquals(ServerProbe.DatabaseDown, probed())
    }

    @Test
    fun `something that answers but is not the API is named for it`() {
        server.enqueue(answer("<!doctype html><title>Not found</title>", status = 404).setHeader("Content-Type", "text/html"))
        server.enqueue(answer("<!doctype html><title>A website</title>").setHeader("Content-Type", "text/html"))
        server.enqueue(answer("""{"status":"UP"}"""))
        server.enqueue(answer("<!doctype html><title>Bad gateway</title>", status = 503).setHeader("Content-Type", "text/html"))

        assertEquals(ServerProbe.NotTheApi, probed())
        assertEquals(ServerProbe.NotTheApi, probed())
        assertEquals(ServerProbe.NotTheApi, probed())
        assertEquals(ServerProbe.NotTheApi, probed())
    }

    @Test
    fun `an address where nothing answers, or a name no server has, is named for what it is`() {
        val gone = MockWebServer().apply { start() }
        val address = gone.url("/api/").toString()
        gone.shutdown()

        assertEquals(ServerProbe.NoAnswer, probed(address))
        assertEquals(ServerProbe.UnknownHost, probed("https://no-such-server.invalid/api/"))
    }

    @Test
    fun `a server whose certificate the phone does not trust is named for it`() {
        val api = mockk<AuthApiService>()
        coEvery { api.health(any()) } throws SSLHandshakeException("Trust anchor for certification path not found.")

        assertEquals(ServerProbe.Untrusted, runBlocking { ServerRepository(api, json).probe("https://diet.example.test/api/") })
    }

    private companion object {
        const val HEALTH_UP = """{"status":"ok","db":"up","time":"2026-10-15T00:00:00.000Z"}"""
        const val HEALTH_DOWN = """{"status":"degraded","db":"down","time":"2026-10-15T00:00:00.000Z"}"""
    }

    @Test
    fun `where breakfasts without meat or fish and sweet ones are offered is kept as the instance says it, and is unknown where it says nothing`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val plans = captured.getValue("plans").jsonObject
        val offer = json.parseToJsonElement("""{"least":6,"byDiet":{"balanced":63,"keto":4,"vegan":20}}""")
        val sweets = json.parseToJsonElement("""{"least":6,"byDiet":{"balanced":44,"keto":11}}""")
        val both = mapOf("meatlessBreakfasts" to offer, "sweetBreakfasts" to sweets)
        server.enqueue(answer(JsonObject(captured + ("plans" to JsonObject(plans - both.keys + both))).toString()))
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }
        val said = checkNotNull(repository.rules.value)
        runBlocking { repository.refresh() }
        val unsaid = checkNotNull(repository.rules.value)

        assertEquals(BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 63, "keto" to 4, "vegan" to 20)), said.meatlessBreakfasts)
        assertEquals(BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 44, "keto" to 11)), said.sweetBreakfasts)
        assertNull(unsaid.meatlessBreakfasts)
        assertNull(unsaid.sweetBreakfasts)
    }

    @Test
    fun `what a profile may hold and the clear of the pantry are offered where the instance names them, and nowhere else`() {
        val captured = json.parseToJsonElement(fixture("config")).jsonObject
        val named = json.parseToJsonElement(
            """{"profiles":{"diaryOnly":true,"macroGrams":true,"macroKinds":{"protein":["aim","least"],"fat":["aim","most"],"carbs":["aim","most"]},""" +
                """"cuisines":["polish","italian","greek","asian"],"allergens":["gluten","celery"],"weekKinds":true,"diaryReminders":true},"pantry":{"clear":true},"diary":{"recent":true}}""",
        ).jsonObject
        server.enqueue(answer(JsonObject(captured + named).toString()))
        server.enqueue(answer(fixture("config")))
        val repository = repository()

        runBlocking { repository.refresh() }
        val said = checkNotNull(repository.rules.value)
        runBlocking { repository.refresh() }
        val unsaid = checkNotNull(repository.rules.value)

        assertTrue(said.diaryOnly)
        assertTrue(said.macroGrams)
        assertEquals(MacroKindChoices(listOf("aim", "least"), listOf("aim", "most"), listOf("aim", "most")), said.macroKinds)
        assertEquals(listOf("polish", "italian", "greek", "asian"), said.cuisinesOffered)
        assertEquals(listOf("gluten", "celery"), said.allergensOffered)
        assertTrue(said.pantryClear)
        assertTrue(said.weekKinds)
        assertTrue(said.diaryReminders)
        assertTrue(said.diaryRecent)
        // An instance older than them refuses each: none is offered, and the cuisines and the allergens are those every instance knows.
        assertFalse(unsaid.diaryOnly)
        assertFalse(unsaid.macroGrams)
        assertNull(unsaid.macroKinds)
        assertEquals(InstanceRules.KNOWN_CUISINES, unsaid.cuisinesOffered)
        assertFalse("greek" in unsaid.cuisinesOffered)
        assertEquals(InstanceRules.KNOWN_ALLERGENS, unsaid.allergensOffered)
        assertFalse("celery" in unsaid.allergensOffered)
        assertFalse(unsaid.pantryClear)
        assertFalse(unsaid.weekKinds)
        assertFalse(unsaid.diaryReminders)
        assertFalse(unsaid.diaryRecent)
    }
}
