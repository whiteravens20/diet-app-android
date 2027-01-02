// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.data.remote.ProfileDto
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.LabelLimits
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.CalorieQuestion
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.KindLimit
import net.whiteravens.dietapp.domain.PlanLimits
import net.whiteravens.dietapp.domain.PreferencesChange
import net.whiteravens.dietapp.domain.ProfileFigures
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
import java.time.LocalDate

/** A profile as the app makes, keeps and previews it, against a local server answering what a running backend answered. */
class ProfileRepositoryTest {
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

    private fun repository(): ProfileRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        val client = AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys())
        return ProfileRepository(AppModule.api(client, json), json)
    }

    private fun answer(body: String, status: Int = 200) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

    private val figures = ProfileFigures(
        name = "Ala", age = 30, sex = null, heightCm = 168.0, weightKg = 64.5, targetWeightKg = null,
        activityLevel = "light", dietType = "balanced", weeklyLossTarget = null, manualCalorieTarget = null,
        mealCount = 4, weightReminderCadence = "weekly", waterTargetMl = null, waterTracking = false, cookingReminders = false, waterReminders = true,
        customMacroSplit = null, allergens = listOf("gluten"),
    )

    @Test
    fun `a new profile is sent with its choices of none, and its allergens alone of the preferences`() {
        server.enqueue(answer(fixture("profile"), 201))

        runBlocking { repository().create(figures, limits = null) }

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/profiles", sent.path)
        val body = json.parseToJsonElement(sent.body.readUtf8()).jsonObject
        assertEquals(JsonNull, body["weeklyLossTarget"])
        assertEquals(JsonNull, body["sex"])
        // No water target is the profile's own choice, sent as such beside both reminders.
        assertEquals(JsonNull, body["waterTargetMl"])
        assertEquals("false", body.getValue("cookingReminders").jsonPrimitive.content)
        assertEquals("true", body.getValue("waterReminders").jsonPrimitive.content)
        assertEquals("false", body.getValue("waterTracking").jsonPrimitive.content)
        assertFalse("acknowledgeRisk" in body)
        val preferences = body.getValue("preferences").jsonObject
        assertEquals(setOf("allergens"), preferences.keys)
        assertEquals(listOf("gluten"), preferences.getValue("allergens").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `a new profile is sent with what its steps hold its breakfasts to`() {
        server.enqueue(answer(fixture("profile"), 201))

        runBlocking { repository().create(figures, limits = null, breakfasts = BreakfastChoice(meatless = false, sweet = true)) }

        val preferences = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject.getValue("preferences").jsonObject
        assertEquals("false", preferences.getValue("meatlessBreakfasts").jsonPrimitive.content)
        assertEquals("true", preferences.getValue("sweetBreakfasts").jsonPrimitive.content)
    }

    @Test
    fun `a new profile made in the form is sent with the limits on repeats it chose`() {
        server.enqueue(answer(fixture("profile"), 201))
        val limits = PlanLimits(
            maxConsecutiveDaysSameMeal = 1,
            maxTimesPerWeekSameMeal = 2,
            maxMealsPerDaySameKind = 2,
            maxMealsPerWeekSameKind = null,
            kindLimits = listOf(KindLimit("fish", 1, null)),
            inventoryBiasResetEvery = 0,
        )

        runBlocking { repository().create(figures, limits) }

        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertFalse("acknowledgeRisk" in body)
        val preferences = body.getValue("preferences").jsonObject
        assertEquals("1", preferences.getValue("maxConsecutiveDaysSameMeal").jsonPrimitive.content)
        assertEquals("2", preferences.getValue("maxTimesPerWeekSameMeal").jsonPrimitive.content)
        assertEquals("2", preferences.getValue("maxMealsPerDaySameKind").jsonPrimitive.content)
        // No limit is what a new profile has: it is left to the API.
        assertFalse("maxMealsPerWeekSameKind" in preferences)
        assertEquals("""[{"kind":"fish","perDay":1,"perWeek":null}]""", preferences.getValue("kindLimits").toString())
        assertEquals("0", preferences.getValue("inventoryBiasResetEvery").jsonPrimitive.content)
    }

    @Test
    fun `the account's profiles are read whole, their preferences with them`() {
        server.enqueue(answer(fixture("profiles")))

        val list = runBlocking { repository().profiles() }

        assertEquals("/api/profiles", server.takeRequest().path)
        assertTrue(list.isNotEmpty())
        val preferences = list.first().preferences
        assertNull(preferences.maxMealsPerDaySameKind)
        assertNull(preferences.maxMealsPerWeekSameKind)
        assertEquals(emptyList<KindLimit>(), preferences.kindLimits)
    }

    @Test
    fun `a change of preferences sends what it sets and nothing else`() {
        server.enqueue(answer(fixture("profile")))

        runBlocking { repository().updatePreferences("p", PreferencesChange(favoriteIngredientIds = listOf("a", "b"))) }

        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/profiles/p/preferences", sent.path)
        val body = json.parseToJsonElement(sent.body.readUtf8()).jsonObject
        assertEquals(setOf("favoriteIngredientIds"), body.keys)
    }

    @Test
    fun `sweet breakfasts are sent alone and read back, off where the instance says nothing of them`() {
        val captured = json.parseToJsonElement(fixture("profile")).jsonObject
        val kept = captured.getValue("preferences").jsonObject - "sweetBreakfasts"
        server.enqueue(answer(JsonObject(captured + ("preferences" to JsonObject(kept + ("sweetBreakfasts" to JsonPrimitive(true))))).toString()))
        server.enqueue(answer(JsonObject(captured + ("preferences" to JsonObject(kept))).toString()))
        val repository = repository()

        val on = runBlocking { repository.updatePreferences("p", PreferencesChange(sweetBreakfasts = true)) }
        val unsaid = runBlocking { repository.updatePreferences("p", PreferencesChange(sweetBreakfasts = false)) }

        assertEquals("""{"sweetBreakfasts":true}""", server.takeRequest().body.readUtf8())
        assertTrue(on.preferences.sweetBreakfasts)
        assertFalse(unsaid.preferences.sweetBreakfasts)
    }

    @Test
    fun `ingredients are named by their ids in one call, and none are asked for when there are none`() {
        server.enqueue(answer(fixture("ingredients-by-ids")))
        val egg = "e8ca52e7-16a4-41fa-b861-966769b3944e"
        val garlic = "2dad81f3-0d9d-44e1-9ef3-d275bc7782ee"

        val none = runBlocking { repository().ingredientsOf(emptyList()) }
        val named = runBlocking { repository().ingredientsOf(listOf(egg, garlic)) }

        assertEquals(emptyList<IngredientChoice>(), none)
        assertEquals(listOf("Garlic", "Large egg"), named.map { it.name })
        assertEquals("/api/ingredients?ids=$egg%2C$garlic", server.takeRequest().path)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a change of a profile sends the parts it names and no other, its preferences least of all`() {
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(fixture("profile")))
        val kept = runBlocking { repository().profile("p") }

        runBlocking {
            repository().change(kept.id, kept.figures.copy(weightKg = 72.5, targetWeightKg = null, allergens = listOf("milk"), age = 40), setOf("weightKg", "targetWeightKg"))
        }

        server.takeRequest()
        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/profiles/${kept.id}", sent.path)
        val body = json.parseToJsonElement(sent.body.readUtf8()).jsonObject
        // The age changed too, but it is no part named: a part of a profile goes only when it is the one changed.
        assertEquals(setOf("weightKg", "targetWeightKg"), body.keys)
        assertEquals("72.5", body.getValue("weightKg").jsonPrimitive.content)
        assertEquals(JsonNull, body.getValue("targetWeightKg"))
    }

    @Test
    fun `the limits of a profile's plans are changed through its preferences, a limit on a kind taken away as none`() {
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(fixture("profile")))
        val kept = runBlocking { repository().profile("p") }
        val limits = kept.preferences.limits.copy(maxMealsPerDaySameKind = null, maxMealsPerWeekSameKind = 7, kindLimits = listOf(KindLimit("eggs", null, 3)))

        runBlocking {
            repository().changeLimits(kept.id, limits, kept.preferences.labelLimits, setOf("maxMealsPerDaySameKind", "maxMealsPerWeekSameKind", "kindLimits"))
        }

        server.takeRequest()
        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/profiles/${kept.id}/preferences", sent.path)
        val body = json.parseToJsonElement(sent.body.readUtf8()).jsonObject
        assertEquals(setOf("maxMealsPerDaySameKind", "maxMealsPerWeekSameKind", "kindLimits"), body.keys)
        assertEquals(JsonNull, body.getValue("maxMealsPerDaySameKind"))
        assertEquals("7", body.getValue("maxMealsPerWeekSameKind").jsonPrimitive.content)
        assertEquals("""[{"kind":"eggs","perDay":null,"perWeek":3}]""", body.getValue("kindLimits").toString())
    }

    @Test
    fun `a limit from labels is changed alone, one turned off sent as null and the others left out`() {
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(fixture("profile")))
        val kept = runBlocking { repository().profile("p") }
        val labels = LabelLimits(saltAtMost = 5.0, fiberAtLeast = 25.0)

        runBlocking {
            repository().changeLimits(kept.id, kept.preferences.limits, labels, setOf("labelLimits.saltAtMost", "labelLimits.sugarsAtMost"))
        }

        server.takeRequest()
        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(setOf("labelLimits"), body.keys)
        assertEquals("""{"saltAtMost":5.0,"sugarsAtMost":null}""", body.getValue("labelLimits").toString())
    }

    @Test
    fun `a profile's water target and reminders are read as the API has them, and kept as the form changes them`() {
        server.enqueue(answer(fixture("profile-target-weight-reached")))
        server.enqueue(answer(fixture("profile-target-weight-reached")))
        val kept = runBlocking { repository().profile("e3b492e6-db95-4c1c-a478-588e9c1d0c45") }

        assertEquals(2000, kept.figures.waterTargetMl)
        assertTrue(kept.figures.waterTracking)
        assertTrue(kept.figures.cookingReminders)
        assertFalse(kept.figures.waterReminders)

        runBlocking {
            repository().change(
                kept.id,
                kept.figures.copy(waterTargetMl = 2500, waterTracking = false, waterReminders = true),
                setOf("waterTargetMl", "waterTracking", "waterReminders"),
            )
        }

        server.takeRequest()
        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(setOf("waterTargetMl", "waterTracking", "waterReminders"), body.keys)
        assertEquals("2500", body.getValue("waterTargetMl").jsonPrimitive.content)
        assertEquals("false", body.getValue("waterTracking").jsonPrimitive.content)
        assertEquals("true", body.getValue("waterReminders").jsonPrimitive.content)
    }

    @Test
    fun `the reminder to write the day down is sent only where it is on or at another hour, read off at 8 pm from an API that does not say, and changed alone`() {
        server.enqueue(answer(fixture("profile"), 201))
        server.enqueue(answer(fixture("profile"), 201))
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(fixture("profile")))

        // An instance that does not name the reminder refuses both fields: a profile as it starts sends neither.
        runBlocking { repository().create(figures, limits = null) }
        val quiet = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertFalse("diaryReminders" in quiet)
        assertFalse("diaryReminderHour" in quiet)

        runBlocking { repository().create(figures.copy(diaryReminders = true, diaryReminderHour = 22), limits = null) }
        val reminded = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("true", reminded.getValue("diaryReminders").jsonPrimitive.content)
        assertEquals("22", reminded.getValue("diaryReminderHour").jsonPrimitive.content)

        // A profile of an API that does not say is read off, at 8 pm.
        val kept = runBlocking { repository().profile("p") }
        server.takeRequest()
        assertFalse(kept.figures.diaryReminders)
        assertEquals(20, kept.figures.diaryReminderHour)

        runBlocking { repository().change(kept.id, kept.figures.copy(diaryReminderHour = 19), setOf("diaryReminderHour")) }
        val changed = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(setOf("diaryReminderHour"), changed.keys)
        assertEquals("19", changed.getValue("diaryReminderHour").jsonPrimitive.content)
    }

    @Test
    fun `the day of the target weight is read as the API has it, none from an API that does not say, and changed alone, taken away as null`() {
        val withDay = json.parseToJsonElement(fixture("profile")).jsonObject.let { JsonObject(it + ("targetWeightBy" to JsonPrimitive("2027-03-01"))) }
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(withDay.toString()))
        server.enqueue(answer(withDay.toString()))
        server.enqueue(answer(fixture("profile")))

        val before = runBlocking { repository().profile("p") }
        server.takeRequest()
        assertNull(before.figures.targetWeightBy)
        val kept = runBlocking { repository().profile("p") }
        server.takeRequest()
        assertEquals(LocalDate.of(2027, 3, 1), kept.figures.targetWeightBy)

        runBlocking { repository().change(kept.id, kept.figures.copy(targetWeightBy = LocalDate.of(2027, 6, 30), weightKg = 99.0), setOf("targetWeightBy")) }
        val set = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(setOf("targetWeightBy"), set.keys)
        assertEquals("2027-06-30", set.getValue("targetWeightBy").jsonPrimitive.content)

        runBlocking { repository().change(kept.id, kept.figures.copy(targetWeightBy = null), setOf("targetWeightBy")) }
        assertEquals(JsonNull, json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject.getValue("targetWeightBy"))
    }

    @Test
    fun `the shares of the meals are read as the API has them, off from an API that does not say, and changed alone`() {
        val on = json.parseToJsonElement(fixture("profile")).jsonObject.let { JsonObject(it + ("mealShares" to JsonPrimitive(true))) }
        server.enqueue(answer(fixture("profile")))
        server.enqueue(answer(on.toString()))
        server.enqueue(answer(on.toString()))

        assertFalse(runBlocking { repository().profile("p") }.figures.mealShares)
        server.takeRequest()
        val kept = runBlocking { repository().profile("p") }
        server.takeRequest()
        assertTrue(kept.figures.mealShares)

        runBlocking { repository().change(kept.id, kept.figures.copy(mealShares = false, weightKg = 99.0), setOf("mealShares")) }
        val sent = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(setOf("mealShares"), sent.keys)
        assertEquals("false", sent.getValue("mealShares").jsonPrimitive.content)
    }

    @Test
    fun `a profile that does not track water is read so, with the target it keeps out of sight`() {
        server.enqueue(answer(fixture("profile-not-tracking-water")))

        val kept = runBlocking { repository().profile("profile") }

        assertFalse(kept.figures.waterTracking)
        assertEquals(2000, kept.figures.waterTargetMl)
    }

    @Test
    fun `the preview of typed figures gives their target and one for each pace, slowest first`() {
        val calculation = fixture("profile-calories")
        server.enqueue(answer("""{"calculation":$calculation,"paces":[$calculation,$calculation,$calculation,$calculation,$calculation]}"""))

        val question = CalorieQuestion(
            age = 30, sex = null, heightCm = 168.0, weightKg = 64.5, activityLevel = "light", dietType = "balanced",
            customMacroSplit = null, weeklyLossTarget = null, manualCalorieTarget = null,
        )

        val preview = runBlocking { repository().preview(question) }

        val sent = server.takeRequest()
        assertEquals("/api/profiles/calories", sent.path)
        val body = json.parseToJsonElement(sent.body.readUtf8()).jsonObject
        assertEquals(JsonNull, body["weeklyLossTarget"])
        assertFalse("acknowledgeRisk" in body)
        assertEquals(5, preview.paces.size)
        assertEquals(preview.calculation.dailyTarget, preview.paces.first().dailyTarget, 0.0)
    }

    @Test
    fun `a profile at its target weight keeps it or puts the offer off by the profile's own routes, read back as the API has it`() {
        server.enqueue(answer(fixture("profile-keeping-the-weight")))
        server.enqueue(answer(fixture("profile-keeping-the-weight-later")))
        val profiles = repository()
        val id = "e3b492e6-db95-4c1c-a478-588e9c1d0c45"
        val today = java.time.LocalDate.parse("2026-11-07")

        val kept = runBlocking { profiles.keepWeight(id) }
        val putOff = runBlocking { profiles.putOffKeepingWeight(id) }

        val keep = server.takeRequest()
        assertEquals("POST", keep.method)
        assertEquals("/api/profiles/$id/keep-weight", keep.requestUrl!!.encodedPath)
        assertEquals("/api/profiles/$id/keep-weight/later", server.takeRequest().requestUrl!!.encodedPath)
        // Kept: the pace keeps the weight, and nothing is offered any more.
        assertFalse(kept.offersToKeep(today))
        assertFalse(kept.targetWeightReached)
        // Put off: still at the target weight, offered again in two weeks.
        assertTrue(putOff.targetWeightReached)
        assertEquals(java.time.LocalDate.parse("2026-11-21"), putOff.targetReachedLaterUntil)
        assertFalse(putOff.offersToKeep(today))
        assertTrue(putOff.offersToKeep(java.time.LocalDate.parse("2026-11-21")))
        // As the API reads a profile whose newest weight came down to its target weight: offered.
        val reached = json.decodeFromString<ProfileDto>(fixture("profile-target-weight-reached")).toDomain()
        assertEquals(63.5, reached.targetWeightKg)
        assertTrue(reached.offersToKeep(today))
    }

    @Test
    fun `the offer to keep the weight waits out the day it was put off to, and needs a target weight`() {
        val profile = net.whiteravens.dietapp.domain.Profile(
            id = "p", name = "Adam", dietType = "balanced", mealCount = 4, weightKg = 85.0, targetWeightKg = 85.0,
            targetWeightReached = true,
        )
        val today = java.time.LocalDate.parse("2026-11-07")

        assertTrue(profile.offersToKeep(today))
        assertTrue(!profile.copy(targetReachedLaterUntil = today.plusDays(3)).offersToKeep(today))
        assertTrue(profile.copy(targetReachedLaterUntil = today).offersToKeep(today))
        assertTrue(!profile.copy(targetWeightKg = null).offersToKeep(today))
        assertTrue(!profile.copy(targetWeightReached = false).offersToKeep(today))
    }
}
