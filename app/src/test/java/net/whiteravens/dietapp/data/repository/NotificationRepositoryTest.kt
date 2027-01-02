// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.whiteravens.dietapp.data.config.ServerConfigStore
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.BaseUrlInterceptor
import net.whiteravens.dietapp.data.remote.ChangeKeys
import net.whiteravens.dietapp.data.remote.NotificationDto
import net.whiteravens.dietapp.data.sync.Drained
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.AccountNotification
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.domain.CookedAhead
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawLater
import net.whiteravens.dietapp.domain.ThawParcel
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
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json
import net.whiteravens.dietapp.domain.ThawAhead

/**
 * The account's notifications read, one marked read, without a network as well, and all at once,
 * against a local server answering as the backend did.
 */
class NotificationRepositoryTest {
    private val json = AppModule.json()
    private lateinit var server: MockWebServer

    private val ala = "84b48a01-708a-4c00-993a-c95cfc9cfd3c"
    private val ola = "98d9b694-a3f5-4da8-9bce-95be25cb1b32"

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        runCatching { server.shutdown() }
    }

    private val queue = changeQueue()

    private fun repository(): NotificationRepository {
        val config = mockk<ServerConfigStore>()
        coEvery { config.current() } returns server.url("/api/").toString()
        return NotificationRepository(AppModule.api(AppModule.baseOkHttp(BaseUrlInterceptor(config), clientHeaders(), ChangeKeys()), json), json, queue)
    }

    private fun answer(status: Int, name: String) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(fixture(name))

    @Test
    fun `the notifications not read yet are read the newest first, each about what its type says, a reminder with no weight logged counting no days`() {
        server.enqueue(answer(200, "notifications-unread"))

        val read = runBlocking { repository().unread() }

        val asked = server.takeRequest()
        assertEquals("GET", asked.method)
        assertEquals("/api/notifications/unread", asked.requestUrl!!.encodedPath)
        assertEquals(
            listOf(
                AccountNotification("e287e6ab-8278-4d07-8894-9770a91fe2fe", ala, NotificationAbout.PreferencesReview, Instant.parse("2026-10-27T12:16:25.940Z")),
                AccountNotification("ab638a74-941c-4356-bb45-1f3912abec62", ala, NotificationAbout.WeightReminder(null), Instant.parse("2026-10-27T12:16:22.981Z")),
                AccountNotification("0a5d6aa6-4b07-4bf7-b7c3-1e63a43ea781", ola, NotificationAbout.WeightReminder(3), Instant.parse("2026-10-27T12:16:22.981Z")),
            ),
            read,
        )
    }

    @Test
    fun `a notification of a product says what became of it, by its name and in the words it was given`() {
        val notice = { type: String, payload: String ->
            """{"id":"n","profileId":"$ala","type":"$type","payload":$payload,"readAt":null,"createdAt":"2026-11-02T10:00:00.000Z"}"""
        }
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                listOf(
                    notice("product_accepted", """{"name":"Chleb","reason":null,"replacedBy":null}"""),
                    notice("product_rejected", """{"name":"Chleb","reason":"Wrong figures.","replacedBy":null}"""),
                    notice("product_withdrawn", """{"name":"Chleb","reason":"Not on the label.","replacedBy":null}"""),
                    notice("product_replaced", """{"name":"Chleb","reason":null,"replacedBy":"open_food_facts"}"""),
                    notice("product_replaced", """{"name":"Chleb","reason":null,"replacedBy":"instance"}"""),
                ).joinToString(",", "[", "]"),
            ),
        )

        val read = runBlocking { repository().unread() }

        assertEquals(
            listOf(
                NotificationAbout.ProductAccepted("Chleb"),
                NotificationAbout.ProductRejected("Chleb", "Wrong figures."),
                NotificationAbout.ProductWithdrawn("Chleb", "Not on the label."),
                NotificationAbout.ProductReplaced("Chleb", fromOpenFoodFacts = true),
                NotificationAbout.ProductReplaced("Chleb", fromOpenFoodFacts = false),
            ),
            read.map { it.about },
        )
    }

    @Test
    fun `none not read yet is an empty list`() {
        server.enqueue(answer(200, "notifications-none"))

        assertEquals(emptyList<AccountNotification>(), runBlocking { repository().unread() })
    }

    @Test
    fun `a notification is marked read by its id, and one the account does not have is refused with its code`() {
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(answer(404, "notification-unknown"))
        val notifications = repository()

        assertEquals(Submitted.Sent(Unit), runBlocking { notifications.read("e287e6ab-8278-4d07-8894-9770a91fe2fe") })
        val refused = runCatching { runBlocking { notifications.read("1b7b7bb0-3c41-4e0b-9bd7-0e1f3c1b4e55") } }.exceptionOrNull() as ApiException

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/notifications/e287e6ab-8278-4d07-8894-9770a91fe2fe/read", sent.requestUrl!!.encodedPath)
        assertEquals(404, refused.statusCode)
        assertEquals("NOTIFICATION_NOT_FOUND", refused.code)
    }

    @Test
    fun `a notification read without a network is kept, and is done once sent when the account no longer has it`() {
        var answering = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (answering) answer(404, "notification-unknown") else MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
        }
        val notifications = repository()

        assertEquals(Submitted.Kept(offline = true), runBlocking { notifications.read("1b7b7bb0-3c41-4e0b-9bd7-0e1f3c1b4e55") })
        answering = true
        assertEquals(Drained.EMPTY, runBlocking { queue.drain { notifications.send(it as QueuedChange.NotificationRead) } })

        assertTrue(runBlocking { queue.waiting.first() }.isEmpty())
        assertTrue(runBlocking { queue.refused.first() }.isEmpty())
    }

    @Test
    fun `all are marked read at once, and the API says how many there were`() {
        server.enqueue(answer(200, "notifications-read-all"))

        val marked = runBlocking { repository().readAll() }

        val sent = server.takeRequest()
        assertEquals("POST", sent.method)
        assertEquals("/api/notifications/read-all", sent.requestUrl!!.encodedPath)
        assertEquals(2, marked)
    }

    @Test
    fun `a reminder of water says the day's water against its target, and one to cook ahead the dishes of its day and what each also covers`() {
        server.enqueue(answer(200, "notifications-reminders"))

        val read = runBlocking { repository().unread() }

        val adam = "019b678b-524f-4ef5-a25f-d7b49e27857b"
        val dayAfter = LocalDate.parse("2026-11-09")
        assertEquals(
            listOf(
                AccountNotification("3219a624-604a-4a8f-b46e-6ad448534179", adam, NotificationAbout.WaterReminder(LocalDate.parse("2026-11-07"), 500, 2000), Instant.parse("2026-11-07T22:07:33.348Z")),
                AccountNotification(
                    "87f0552a-a001-489c-8077-308ad6d2e1e0",
                    adam,
                    NotificationAbout.CookingReminder(
                        LocalDate.parse("2026-11-08"),
                        listOf(
                            CookedAhead("Savory millet skillet with tofu and mushrooms", dayAfter, "breakfast"),
                            CookedAhead("Red lentil and tofu stew with millet", dayAfter, "lunch"),
                            CookedAhead("Red lentil and pumpkin seed fritters with lemon", dayAfter, "snack"),
                            CookedAhead("Ginger tofu with buckwheat and vegetables", dayAfter, "dinner"),
                        ),
                    ),
                    Instant.parse("2026-11-07T22:07:33.164Z"),
                ),
                AccountNotification("234cae17-a37a-4504-9687-7e5247b86991", adam, NotificationAbout.WeightReminder(null), Instant.parse("2026-11-07T22:07:33.064Z")),
            ),
            read,
        )
        // A payload this version cannot read leaves the kind unknown rather than half said.
        assertEquals(NotificationAbout.Other("water_reminder"), NotificationDto("n", adam, type = "water_reminder", createdAt = "2026-11-07T22:07:33.348Z").toDomain().about)
    }

    @Test
    fun `a reminder to write the day down names its day, and one whose day cannot be read is no reminder`() {
        val adam = "019b678b-524f-4ef5-a25f-d7b49e27857b"
        val reminder = { payload: String? ->
            NotificationDto("n", adam, type = "diary_reminder", payload = payload?.let { Json.parseToJsonElement(it) }, createdAt = "2026-12-03T19:00:00.000Z")
                .toDomain().about
        }

        assertEquals(NotificationAbout.DiaryReminder(LocalDate.parse("2026-12-03")), reminder("""{"day":"2026-12-03"}"""))
        // A payload this version cannot read leaves the kind unknown rather than half said.
        assertEquals(NotificationAbout.Other("diary_reminder"), reminder("""{"day":"3 December"}"""))
        assertEquals(NotificationAbout.Other("diary_reminder"), reminder(null))
    }

    @Test
    fun `a reminder says what tomorrow's meals take out of the freezer, with no dish cooked ahead, and one that says nothing is no reminder`() {
        val adam = "019b678b-524f-4ef5-a25f-d7b49e27857b"
        val thaw = """[
            {"planId":"p","plannedMealId":"m","mealType":"lunch","name":"Chicken breast","amount":150,"unit":"g"},
            {"planId":"p","plannedMealId":null,"mealType":null,"name":"Salmon","amount":120,"unit":"g"}
        ]"""
        val reminder = { payload: String ->
            NotificationDto("n", adam, type = "cooking_reminder", payload = Json.parseToJsonElement(payload), createdAt = "2026-11-10T18:05:00.000Z").toDomain().about
        }

        assertEquals(
            NotificationAbout.CookingReminder(
                LocalDate.parse("2026-11-11"),
                emptyList(),
                listOf(ThawAhead("Chicken breast", 150, "g", "lunch"), ThawAhead("Salmon", 120, "g", null)),
            ),
            reminder("""{"date":"2026-11-11","dishes":[],"thaw":$thaw}"""),
        )
        assertEquals(NotificationAbout.Other("cooking_reminder"), reminder("""{"date":"2026-11-11","dishes":[],"thaw":[]}"""))
    }

    @Test
    fun `a reminder says food by food what to take out, its packages and meals, and one it cannot read so is said as before`() {
        val adam = "019b678b-524f-4ef5-a25f-d7b49e27857b"
        val foods = """[{"planId":"p","ingredientId":"i","name":"Turkey breast","unit":"g","amount":625,
            "parcels":[{"parcel":1,"profileId":"$adam","amount":210,"mealType":"lunch","date":"2026-12-12","out":false},
                       {"parcel":null,"profileId":null,"amount":415,"mealType":"breakfast","date":"2026-12-12","out":false}],
            "mealTypes":["breakfast","lunch"],"later":{"amount":150,"date":"2026-12-13","mealType":"breakfast"},"left":0,"newer":true}]"""
        val reminder = { payload: String ->
            NotificationDto("n", adam, type = "cooking_reminder", payload = Json.parseToJsonElement(payload), createdAt = "2026-12-11T18:05:00.000Z").toDomain().about
        }

        assertEquals(
            NotificationAbout.CookingReminder(
                LocalDate.parse("2026-12-12"),
                emptyList(),
                emptyList(),
                listOf(
                    ThawFood(
                        "p",
                        "i",
                        "Turkey breast",
                        "g",
                        listOf(ThawParcel(1, adam, 210, "lunch", "2026-12-12"), ThawParcel(null, null, 415, "breakfast", "2026-12-12")),
                        625,
                        listOf("breakfast", "lunch"),
                        ThawLater(150, "2026-12-13", "breakfast"),
                        0,
                    ),
                ),
            ),
            reminder("""{"date":"2026-12-12","dishes":[],"thaw":[],"foods":$foods}"""),
        )
        // Foods it cannot read leave the reminder as its portions say it.
        val thaw = """[{"planId":"p","plannedMealId":null,"mealType":null,"name":"Salmon","amount":120,"unit":"g"}]"""
        assertEquals(
            NotificationAbout.CookingReminder(LocalDate.parse("2026-12-12"), emptyList(), listOf(ThawAhead("Salmon", 120, "g", null))),
            reminder("""{"date":"2026-12-12","dishes":[],"thaw":$thaw,"foods":[{"name":"half"}]}"""),
        )
    }

    @Test
    fun `a kind this version does not know is kept under the name the API gives it`() {
        val newer = NotificationDto("n", ala, type = "plan_ready", createdAt = "2026-10-27T12:16:25.940Z")

        assertEquals(NotificationAbout.Other("plan_ready"), newer.toDomain().about)
    }
}
