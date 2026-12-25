// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.notifications

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.NotificationDto
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.NotificationRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.repository.WaterRepository
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.AccountNotification
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.testing.fixture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {
    private val json = AppModule.json()

    /** As the API answered them: Ala's review of preferences and her reminder, and Ola's reminder. */
    private val unread = json.decodeFromString<List<NotificationDto>>(fixture("notifications-unread")).map { it.toDomain() }
    private val review = unread[0]
    private val alasReminder = unread[1]
    private val olasReminder = unread[2]

    private val notifications = mockk<NotificationRepository>().also { coEvery { it.unread() } returns unread }
    private val users = mockk<UserRepository>().also {
        coEvery { it.profiles() } returns listOf(
            Profile(review.profileId, "Ala", "balanced", 4, 64.0, null),
            Profile(olasReminder.profileId, "Ola", "balanced", 4, 64.0, null),
        )
    }

    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    /** The changes made on the phone that wait to be sent: none, unless a test makes one without a network. */
    private val queue = changeQueue()

    private val water = mockk<WaterRepository>()

    private val plans = mockk<MealPlanRepository>()

    @Test
    fun `the notifications are read with the names of their profiles, and names that cannot be read leave them without one`() {
        val state = NotificationsViewModel(notifications, users, queue, water, plans).state.value

        assertFalse(state.loading)
        assertEquals(unread, state.items)
        assertEquals(mapOf(review.profileId to "Ala", olasReminder.profileId to "Ola"), state.names)

        coEvery { users.profiles() } throws IOException("unreachable")
        val nameless = NotificationsViewModel(notifications, users, queue, water, plans).state.value

        assertEquals(unread, nameless.items)
        assertEquals(emptyMap<String, String>(), nameless.names)
        assertNull(nameless.error)
    }

    @Test
    fun `a list that cannot be read says why, and is asked for again`() {
        val unreachable = IOException("unreachable")
        coEvery { notifications.unread() } throws unreachable
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        assertSame(unreachable, model.state.value.error)
        assertEquals(emptyList<AccountNotification>(), model.state.value.items)

        coEvery { notifications.unread() } returns unread
        model.load()

        assertNull(model.state.value.error)
        assertEquals(unread, model.state.value.items)
    }

    @Test
    fun `one opened is marked read before the reader is taken where it points, and leaves the list`() {
        var went = false
        coEvery { notifications.read(olasReminder.id) } answers {
            assertFalse("taken there before it was read", went)
            Submitted.Sent(Unit)
        }
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.open(olasReminder) { went = true }

        coVerify(exactly = 1) { notifications.read(olasReminder.id) }
        assertTrue(went)
        assertEquals(listOf(review, alasReminder), model.state.value.items)
        assertNull(model.state.value.marking)
    }

    @Test
    fun `one the server fails to mark read stays, says why and takes the reader nowhere`() {
        val unreachable = ApiException(503, "SERVICE_UNAVAILABLE", "The service is unavailable.")
        coEvery { notifications.read(review.id) } throws unreachable
        var went = false
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.open(review) { went = true }

        assertFalse(went)
        assertSame(unreachable, model.state.value.error)
        assertEquals(unread, model.state.value.items)
        assertNull(model.state.value.marking)
    }

    @Test
    fun `one the API no longer has for the account is gone from the list, and still leads where it pointed`() {
        coEvery { notifications.read(review.id) } throws ApiException(404, "NOTIFICATION_NOT_FOUND", "Notification not found.")
        var went = false
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.open(review) { went = true }

        assertTrue(went)
        assertNull(model.state.value.error)
        assertEquals(listOf(alasReminder, olasReminder), model.state.value.items)
    }

    @Test
    fun `one put away is marked read where it stands, and all are at once`() {
        coEvery { notifications.read(alasReminder.id) } returns Submitted.Sent(Unit)
        coEvery { notifications.readAll() } returns 2
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.dismiss(alasReminder)

        coVerify(exactly = 1) { notifications.read(alasReminder.id) }
        assertEquals(listOf(review, olasReminder), model.state.value.items)

        model.readAll()

        coVerify(exactly = 1) { notifications.readAll() }
        assertEquals(emptyList<AccountNotification>(), model.state.value.items)
    }

    @Test
    fun `nothing else is marked while one is on its way`() {
        val answered = CompletableDeferred<Unit>()
        coEvery { notifications.read(review.id) } coAnswers {
            answered.await()
            Submitted.Sent(Unit)
        }
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.dismiss(review)
        assertEquals(review.id, model.state.value.marking)
        model.dismiss(olasReminder)
        model.readAll()
        answered.complete(Unit)

        coVerify(exactly = 0) { notifications.read(olasReminder.id) }
        coVerify(exactly = 0) { notifications.readAll() }
        assertEquals(listOf(alasReminder, olasReminder), model.state.value.items)
        assertNull(model.state.value.marking)
    }

    @Test
    fun `pulled down, the list is read again, and one put away meanwhile stays away from the older answer`() {
        val model = NotificationsViewModel(notifications, users, queue, water, plans)
        val answer = CompletableDeferred<Unit>()
        coEvery { notifications.unread() } coAnswers {
            answer.await()
            unread
        }
        coEvery { notifications.read(review.id) } returns Submitted.Sent(Unit)

        model.pull()
        assertTrue(model.state.value.pulled)
        model.dismiss(review)
        answer.complete(Unit)

        assertEquals(listOf(alasReminder, olasReminder), model.state.value.items)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `read again while an earlier read is on its way, the list is the later answer's`() {
        val model = NotificationsViewModel(notifications, users, queue, water, plans)
        val (first, later) = CompletableDeferred<List<AccountNotification>>() to CompletableDeferred<List<AccountNotification>>()
        val asked = ArrayDeque(listOf(first, later))
        coEvery { notifications.unread() } coAnswers { asked.removeFirst().await() }

        repeat(2) { model.shownAgain(cameToTheFront = false) }
        first.complete(listOf(alasReminder, olasReminder))
        later.complete(listOf(olasReminder))

        assertEquals(listOf(olasReminder), model.state.value.items)
    }

    @Test
    fun `shown again after another screen the list is read again, and a list that cannot be read keeps what was shown`() {
        val model = NotificationsViewModel(notifications, users, queue, water, plans)
        coEvery { notifications.unread() } returns listOf(olasReminder)

        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(olasReminder), model.state.value.items)

        val readAt = model.state.value.readAt
        assertNotNull(readAt)
        coEvery { notifications.unread() } throws IOException("unreachable")
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(olasReminder), model.state.value.items)
        assertNull(model.state.value.error)
        assertTrue(model.state.value.offline)
        assertEquals(readAt, model.state.value.readAt)
    }

    @Test
    fun `one opened without a network leaves the list and takes the reader where it points, the reading waiting, and the list is read again once it is sent`() {
        coEvery { notifications.read(review.id) } coAnswers { queue.submit(QueuedChange.NotificationRead(review.id)) { throw IOException("no network") } }
        var went = false
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.open(review) { went = true }

        assertTrue(went)
        assertEquals(listOf(alasReminder, olasReminder), model.state.value.shownItems)
        assertTrue(model.state.value.offline)
        assertNull(model.state.value.error)

        coEvery { notifications.unread() } returns listOf(alasReminder, olasReminder)
        runBlocking { queue.drain { } }

        assertEquals(listOf(alasReminder, olasReminder), model.state.value.items)
        assertEquals(emptySet<String>(), model.state.value.waiting)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `a reminder of water takes an amount for its profile's day, says what it added for a moment, and is read then`() {
        val scheduler = TestCoroutineScheduler()
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        val reminder = AccountNotification("water-1", review.profileId, NotificationAbout.WaterReminder(LocalDate.parse("2026-11-07"), 500, 2000), review.createdAt)
        coEvery { notifications.unread() } returns listOf(reminder, review)
        coEvery { notifications.read("water-1") } returns Submitted.Sent(Unit)
        coEvery { water.add(review.profileId, LocalDate.parse("2026-11-07"), 330) } returns Submitted.Kept(offline = true)
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.addWater(reminder, 330)

        // Kept without a network is added all the same: said, and the reminder still there for the moment.
        assertEquals(mapOf("water-1" to 330), model.state.value.added)
        assertEquals(listOf(reminder, review), model.state.value.items)
        coVerify(exactly = 0) { notifications.read(any()) }
        model.addWater(reminder, 330)
        coVerify(exactly = 1) { water.add(any(), any(), any()) }

        scheduler.advanceTimeBy(NotificationsViewModel.ADDED_SHOWN_MS + 1)
        coVerify(exactly = 1) { notifications.read("water-1") }
        assertEquals(listOf(review), model.state.value.items)
        assertEquals(emptyMap<String, Int>(), model.state.value.added)
    }

    @Test
    fun `a reminder of what to take out of the freezer answers every package it names, says so for a moment, and is read then`() {
        val scheduler = TestCoroutineScheduler()
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        val turkey = ThawFood(
            "plan-1",
            "turkey",
            "Pierś z indyka",
            "g",
            listOf(ThawParcel(3, review.profileId, 210, "lunch", "2026-12-12"), ThawParcel(null, null, 150, "lunch", "2026-12-12")),
            360,
            listOf("lunch"),
            null,
            0,
        )
        val reminder = AccountNotification(
            "thaw-1",
            review.profileId,
            NotificationAbout.CookingReminder(LocalDate.parse("2026-12-12"), emptyList(), emptyList(), listOf(turkey)),
            review.createdAt,
        )
        coEvery { notifications.unread() } returns listOf(reminder, review)
        coEvery { notifications.read("thaw-1") } returns Submitted.Sent(Unit)
        coEvery { plans.answerThaw(any(), any(), any()) } returns Unit
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.answerThaw(reminder, none = false)

        coVerify(exactly = 1) {
            plans.answerThaw(review.profileId, "2026-12-12", listOf(turkey to turkey.parcels[0], turkey to turkey.parcels[1]))
        }
        assertEquals(mapOf("thaw-1" to false), model.state.value.thawed)
        // Pressed again while it says so: nothing more is sent.
        model.answerThaw(reminder, none = true)
        coVerify(exactly = 1) { plans.answerThaw(any(), any(), any()) }

        scheduler.advanceTimeBy(NotificationsViewModel.ADDED_SHOWN_MS + 1)
        coVerify(exactly = 1) { notifications.read("thaw-1") }
        assertEquals(listOf(review), model.state.value.items)
    }

    @Test
    fun `an answer to what to take out that the server refuses is said, and the reminder keeps its answers`() {
        val reminder = AccountNotification(
            "thaw-1",
            review.profileId,
            NotificationAbout.CookingReminder(LocalDate.parse("2026-12-12"), emptyList(), emptyList(), emptyList()),
            review.createdAt,
        )
        coEvery { notifications.unread() } returns listOf(reminder)
        coEvery { plans.answerThaw(any(), any(), any()) } throws ApiException(409, "THAW_DAY_GONE", "The day is over.")
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.answerThaw(reminder, none = true)

        coVerify(exactly = 1) { plans.answerThaw(review.profileId, "2026-12-12", null) }
        assertEquals(setOf("thaw-1"), model.state.value.notThawed)
        assertEquals(emptyMap<String, Boolean>(), model.state.value.thawed)
        assertEquals(listOf(reminder), model.state.value.items)
    }

    @Test
    fun `an amount the server refuses is said, and the reminder keeps its amounts`() {
        val reminder = AccountNotification("water-1", review.profileId, NotificationAbout.WaterReminder(LocalDate.parse("2026-11-07"), 500, 2000), review.createdAt)
        coEvery { notifications.unread() } returns listOf(reminder)
        coEvery { water.add(any(), any(), any()) } throws ApiException(400, "WATER_DAY_FULL", "The day holds as much water as it can.")
        val model = NotificationsViewModel(notifications, users, queue, water, plans)

        model.addWater(reminder, 200)

        assertEquals(setOf("water-1"), model.state.value.notAdded)
        assertEquals(emptyMap<String, Int>(), model.state.value.added)
        assertEquals(listOf(reminder), model.state.value.items)
        coVerify(exactly = 0) { notifications.read(any()) }
    }
}
