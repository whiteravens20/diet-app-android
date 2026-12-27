// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.CalorieCalculationDto
import net.whiteravens.dietapp.data.remote.NotificationDto
import net.whiteravens.dietapp.data.remote.SessionUserDto
import net.whiteravens.dietapp.data.repository.DiaryRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.NotificationRepository
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.repository.WeightRepository
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.DiaryDayPlan
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.EatenOf
import net.whiteravens.dietapp.domain.EatenPantry
import net.whiteravens.dietapp.domain.KeptProfiles
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.OverviewDay
import net.whiteravens.dietapp.domain.PlanOverview
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.ScaleChange
import net.whiteravens.dietapp.domain.Share
import net.whiteravens.dietapp.domain.WeightEntry
import net.whiteravens.dietapp.domain.WeightPoint
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.testing.MemoryChanges
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.testing.fixture
import net.whiteravens.dietapp.testing.refusal
import net.whiteravens.dietapp.ui.common.PantryQuestion
import net.whiteravens.dietapp.ui.screens.dashboard.DashboardViewModel.WeightLog
import net.whiteravens.dietapp.ui.screens.dashboard.DashboardViewModel.WeightProblem
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnits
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    private val json = AppModule.json()

    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** A profile with no plan, unless a test says otherwise. */
    private val plans = mockk<MealPlanRepository>().also { coEvery { it.overview(any()) } returns null }

    /** No profile has logged a weight, unless a test says otherwise. */
    private val weights = mockk<WeightRepository>().also {
        coEvery { it.entries(any(), any()) } returns emptyList()
        coEvery { it.days(any(), any(), any()) } returns emptyList()
    }

    /** Nothing is unread, unless a test says otherwise. */
    private val notifications = mockk<NotificationRepository>().also { coEvery { it.unread() } returns emptyList() }

    /** The changes made on the phone that wait to be sent: none, unless a test makes one without a network. */
    private val queue = changeQueue()

    /** What a day of a diary holds: nothing eaten of what is aimed at, unless a test says otherwise; nothing is kept. */
    private val diary = mockk<DiaryRepository>().also {
        coEvery { it.day(any(), any()) } coAnswers { day(firstArg(), secondArg<LocalDate>()) }
        coEvery { it.keptDay(any(), any()) } returns null
    }

    private fun day(profileId: String, date: LocalDate, eaten: Double = 0.0) = DiaryDay(
        profileId = profileId,
        date = date.toString(),
        target = Nutrition(2000.0, 100.0, 60.0, 250.0),
        targetFromPlan = false,
        plan = null,
        entries = emptyList(),
        eaten = Nutrition(eaten, 0.0, 0.0, 0.0),
        estimated = false,
    )

    /** What AI an account has: asked of the API only where the account uses AI, so a test that asks for it says what it is. */
    private val server = mockk<ServerRepository>().also { every { it.rules } returns MutableStateFlow(null) }

    /** Nothing eaten here comes off a pantry, unless a test says otherwise. */
    private val pantry = mockk<PantryRepository>().also { coEvery { it.eaten(any()) } throws IOException("not asked") }


    /** The phone is in Poland: an account that names no unit has kilograms. */
    private val units = WeightUnits { Locale.forLanguageTag("pl-PL") }

    private val offline: suspend () -> Nothing = { throw IOException("no network") }

    @After
    fun reset() = Dispatchers.resetMain()

    @Test
    fun `a calorie target that cannot be had leaves its profile shown with the reason, and the others whole`() {
        val users = mockk<UserRepository>()
        val refusal = ApiException(429, "RATE_LIMITED", "Too many requests.", retryAfterSeconds = 30)
        val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val (held, whole) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        coEvery { users.profiles() } returns listOf(held, whole)
        coEvery { users.calorieTarget(held.id) } throws refusal
        coEvery { users.calorieTarget(whole.id) } returns target

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertNull(state.error)
        assertEquals(listOf(held, whole), state.profiles.map { it.profile })
        assertNull(state.profiles[0].target)
        assertSame(refusal, state.profiles[0].targetError)
        assertEquals(target, state.profiles[1].target)
        assertNull(state.profiles[1].targetError)
    }

    @Test
    fun `one profile is shown at a time, the first until its chip picks another, and the first again where the one picked is gone`() {
        val users = mockk<UserRepository>()
        val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val (ala, olek) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        coEvery { users.profiles() } returns listOf(ala, olek)
        coEvery { users.calorieTarget(any()) } returns target
        val viewModel = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        assertEquals(ala, viewModel.state.value.active?.profile)
        viewModel.pickProfile(olek.id)
        assertEquals(olek, viewModel.state.value.active?.profile)
        viewModel.pickProfile("gone")
        assertEquals(ala, viewModel.state.value.active?.profile)
    }

    @Test
    fun `the dashboard read again on coming back shows a profile made in the meantime, and a failed reading leaves what was shown`() {
        val users = mockk<UserRepository>()
        val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val made = Profile("a", "Ala", "balanced", 4, 70.0, null)
        coEvery { users.profiles() } returns emptyList()
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)
        assertEquals(emptyList<DashboardViewModel.ProfileStats>(), model.state.value.profiles)

        coEvery { users.profiles() } returns listOf(made)
        coEvery { users.calorieTarget(made.id) } returns target
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(made), model.state.value.profiles.map { it.profile })

        val readAt = model.state.value.readAt
        assertNotNull(readAt)
        assertFalse(model.state.value.offline)
        coEvery { users.profiles() } throws IOException("unreachable")
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(made), model.state.value.profiles.map { it.profile })
        assertNull(model.state.value.error)
        assertTrue(model.state.value.offline)
        assertEquals(readAt, model.state.value.readAt)
    }

    @Test
    fun `read again while an earlier read is on its way, the dashboard shows the later answer`() {
        val users = mockk<UserRepository>()
        val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val (ala, made) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        coEvery { users.profiles() } returns listOf(ala)
        coEvery { users.calorieTarget(any()) } returns target
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        val (first, later) = CompletableDeferred<List<Profile>>() to CompletableDeferred<List<Profile>>()
        val asked = ArrayDeque(listOf(first, later))
        coEvery { users.profiles() } coAnswers { asked.removeFirst().await() }
        repeat(2) { model.shownAgain(cameToTheFront = false) }
        first.complete(listOf(ala))
        later.complete(listOf(ala, made))

        assertEquals(listOf(ala, made), model.state.value.profiles.map { it.profile })
    }

    @Test
    fun `coming back to the front right after the last read reads nothing, while a pull reads at once and ends with the answer`() {
        val users = mockk<UserRepository>()
        coEvery { users.profiles() } returns emptyList()
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.shownAgain(cameToTheFront = true)
        coVerify(exactly = 1) { users.profiles() }

        model.pull()
        coVerify(exactly = 2) { users.profiles() }
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `the plan of the moment of each profile is read beside its target, and one that cannot be read is said on its own card`() {
        val users = mockk<UserRepository>()
        val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val (planned, unread) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        val overview = PlanOverview(
            planId = "plan", startDate = "2026-10-13", durationDays = 7, dietType = "balanced", status = "active",
            energy = 1980.0, energyTarget = 2000.0, macros = Macros(100.0, 70.0, 220.0), macrosTarget = Macros(110.0, 65.0, 230.0),
            eaten = Share(4, 8), onDiet = Share(26, 28), favourites = Share(3, 28), ingredientReuse = 0.4,
            shoppingLists = 1, shoppingEntries = 40, shoppingTicked = 10,
            days = listOf(OverviewDay("2026-10-13", 1980.0, 2000.0, skipped = false)),
        )
        val refusal = ApiException(429, "RATE_LIMITED", "Too many requests.", retryAfterSeconds = 30)
        coEvery { users.profiles() } returns listOf(planned, unread)
        coEvery { users.calorieTarget(any()) } returns target
        coEvery { plans.overview(planned.id) } returns overview
        coEvery { plans.overview(unread.id) } throws refusal

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertEquals(overview, state.profiles[0].overview)
        assertNull(state.profiles[0].overviewError)
        assertNull(state.profiles[1].overview)
        assertSame(refusal, state.profiles[1].overviewError)
        assertEquals(target, state.profiles[1].target)
    }

    private val ala = Profile("a", "Ala", "balanced", 4, 70.0, null)

    private fun users() = mockk<UserRepository>().also {
        coEvery { it.profiles() } returns listOf(ala)
        coEvery { it.calorieTarget(any()) } returns json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
    }

    /** The account as the API answers it, with the unit it chose for weights. */
    private fun account(unit: String) = json.decodeFromString<SessionUserDto>(fixture("users-me")).toDomain().copy(weightUnit = unit)

    private val logged = WeightEntry("logged", 79.85, Instant.parse("2026-10-16T21:51:18.696Z"))
    private val earlier = WeightEntry("earlier", 80.6, Instant.parse("2026-10-13T07:30:00Z"))

    /** The days of the chart as the API reads them from [earlier] and [logged]. */
    private val earlierDay = WeightPoint(LocalDate.parse("2026-10-13"), 80.6, 80.6)
    private val loggedDay = WeightPoint(LocalDate.parse("2026-10-16"), 79.85, 80.23)

    @Test
    fun `each profile's weights of the last ninety days are read with it in the account's unit, and ones that cannot be read are said on its card`() {
        val users = users().also { coEvery { it.me() } returns account("lb") }
        val since = slot<Instant>()
        val daysSince = slot<Instant>()
        val zone = slot<ZoneId>()
        coEvery { weights.entries(ala.id, capture(since)) } returns listOf(logged, earlier)
        coEvery { weights.days(ala.id, capture(daysSince), capture(zone)) } returns listOf(earlierDay, loggedDay)

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertEquals(WeightUnit.LB, state.unit)
        assertEquals(listOf(logged, earlier), state.profiles.single().weights)
        assertEquals(listOf(earlierDay, loggedDay), state.profiles.single().days)
        assertEquals(90L, Duration.between(since.captured, Instant.now()).toDays())
        // The days of the same span, where the phone is.
        assertEquals(since.captured, daysSince.captured)
        assertEquals(ZoneId.systemDefault(), zone.captured)

        val refusal = ApiException(429, "RATE_LIMITED", "Too many requests.", retryAfterSeconds = 30)
        coEvery { weights.entries(ala.id, any()) } throws refusal
        val unread = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value.profiles.single()

        assertNull(unread.weights)
        assertNull(unread.days)
        assertSame(refusal, unread.weightsError)
        assertNotNull(unread.target)

        coEvery { weights.entries(ala.id, any()) } returns listOf(logged, earlier)
        coEvery { weights.days(ala.id, any(), any()) } throws refusal
        val noDays = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value.profiles.single()

        assertNull(noDays.weights)
        assertNull(noDays.days)
        assertSame(refusal, noDays.weightsError)
    }

    @Test
    fun `a weight typed in the account's unit is logged in kilograms, empties the field, is the newest and the chart's days are read again, what is no number is said and not sent, and a refusal says its bound`() {
        val users = users().also { coEvery { it.me() } returns account("lb") }
        coEvery { weights.entries(ala.id, any()) } returns listOf(earlier)
        val todayDay = WeightPoint(LocalDate.parse("2026-10-16"), 81.65, 81.13)
        coEvery { weights.days(ala.id, any(), any()) } returnsMany listOf(listOf(earlierDay), listOf(earlierDay, todayDay))
        val today = logged.copy(kg = 81.65)
        coEvery { weights.log(ala.id, 81.65) } returns Submitted.Sent(today)
        // A thousand pounds is more than the 400 kg the API takes.
        coEvery { weights.log(ala.id, 453.59) } throws refusal("weight-refused")
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.typeWeight(ala.id, "eighty")
        model.logWeight(ala.id)

        assertEquals(WeightLog(typed = "eighty", problem = WeightProblem.NotANumber), model.state.value.weightLogs[ala.id])
        coVerify(exactly = 0) { weights.log(any(), any()) }

        model.typeWeight(ala.id, "1000")
        model.logWeight(ala.id)

        assertEquals(
            WeightLog(typed = "1000", problem = WeightProblem.Refused(FieldRefusal.TooBig(400.0, inclusive = true))),
            model.state.value.weightLogs[ala.id],
        )
        coVerify(exactly = 1) { weights.days(ala.id, any(), any()) }

        model.typeWeight(ala.id, "180,0")
        model.logWeight(ala.id)

        coVerify { weights.log(ala.id, 81.65) }
        assertEquals(WeightLog(), model.state.value.weightLogs[ala.id])
        assertEquals(listOf(today, earlier), model.state.value.profiles.single().weights)
        assertEquals(listOf(earlierDay, todayDay), model.state.value.profiles.single().days)
        coVerify(exactly = 2) { weights.days(ala.id, any(), any()) }
    }

    /** What the API answers once [ala] weighs [kg]: the profile, its calorie target 140 kcal lower and today's target with it. */
    private fun lighter(users: UserRepository, kg: Double): Triple<Profile, CalorieTarget, Nutrition> {
        val before = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
        val profile = ala.copy(weightKg = kg)
        val target = before.copy(maintenance = before.maintenance - 140, dailyTarget = before.dailyTarget - 140)
        val today = Nutrition(1860.0, 95.0, 55.0, 230.0)
        coEvery { users.profiles() } returns listOf(profile)
        coEvery { users.calorieTarget(ala.id) } returns target
        coEvery { diary.day(ala.id, any()) } coAnswers { day(ala.id, secondArg<LocalDate>()).copy(target = today) }
        return Triple(profile, target, today)
    }

    @Test
    fun `a weight logged has the profile, its calorie target and today's target read again, as the newest weight is the profile's`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        coEvery { weights.log(ala.id, 80.2) } returns Submitted.Sent(logged.copy(kg = 80.2))
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)
        val (profile, target, today) = lighter(users, 80.2)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        val card = model.state.value.profiles.single()
        assertEquals(profile, card.profile)
        assertEquals(target, card.target)
        assertEquals(today, card.today?.target)
    }

    @Test
    fun `the newest weight taken back has the profile and its targets read again, as the one before it becomes the profile's`() {
        coEvery { weights.entries(ala.id, any()) } returns listOf(logged, earlier)
        coEvery { weights.delete(ala.id, logged.id) } returns Submitted.Sent(Unit)
        val users = users()
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)
        val (profile, target, today) = lighter(users, earlier.kg)

        model.removeLatestWeight(ala.id)

        val card = model.state.value.profiles.single()
        assertEquals(profile, card.profile)
        assertEquals(target, card.target)
        assertEquals(today, card.today?.target)
    }

    @Test
    fun `a weight that waited has the profile and its targets read again once it is sent, and not before`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        val taken = QueuedChange.WeightLogged(ala.id, 80.2, "2026-10-17T07:00:00Z", "key")
        coEvery { weights.log(ala.id, 80.2) } coAnswers { queue.submit(taken, offline) }
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)
        val shown = model.state.value.profiles.single()
        val (profile, target, today) = lighter(users, 80.2)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        assertEquals(shown.target, model.state.value.profiles.single().target)
        coVerify(exactly = 1) { users.calorieTarget(ala.id) }

        runBlocking { queue.drain { } }

        val card = model.state.value.profiles.single()
        assertEquals(profile, card.profile)
        assertEquals(target, card.target)
        assertEquals(today, card.today?.target)
    }

    @Test
    fun `each change of the weights the server has taken is counted for its profile, for what is worked out from them, and one that waits once it is sent`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        coEvery { weights.entries(ala.id, any()) } returns listOf(logged, earlier)
        coEvery { weights.log(ala.id, 80.2) } returns Submitted.Sent(logged.copy(kg = 80.2))
        coEvery { weights.delete(ala.id, any()) } returns Submitted.Sent(Unit)
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)
        assertEquals(emptyMap<String, Int>(), model.state.value.weightChanges)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)
        assertEquals(mapOf(ala.id to 1), model.state.value.weightChanges)
        model.removeLatestWeight(ala.id)
        assertEquals(mapOf(ala.id to 2), model.state.value.weightChanges)

        val waits = QueuedChange.WeightLogged(ala.id, 80.2, "2026-10-17T07:00:00Z", "key")
        coEvery { weights.log(ala.id, 80.2) } coAnswers { queue.submit(waits, offline) }
        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)
        assertEquals(mapOf(ala.id to 2), model.state.value.weightChanges)

        runBlocking { queue.drain { } }
        assertEquals(mapOf(ala.id to 3), model.state.value.weightChanges)
    }

    @Test
    fun `a weight the API refuses keeps what was typed, with the reason`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        val refusal = ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        coEvery { weights.log(ala.id, 80.2) } throws refusal
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        assertEquals(WeightLog(typed = "80.2", problem = WeightProblem.LogFailed(refusal)), model.state.value.weightLogs[ala.id])
        assertEquals(emptyList<WeightEntry>(), model.state.value.profiles.single().weights)
        coVerify(exactly = 1) { weights.days(ala.id, any(), any()) }
    }

    @Test
    fun `the newest weight is taken back, the chart's days read again, then the one before it, and a refusal is said on the card`() {
        coEvery { weights.entries(ala.id, any()) } returns listOf(logged, earlier)
        coEvery { weights.days(ala.id, any(), any()) } returnsMany listOf(listOf(earlierDay, loggedDay), listOf(earlierDay))
        coEvery { weights.delete(ala.id, logged.id) } returns Submitted.Sent(Unit)
        val gone = ApiException(404, "WEIGHT_ENTRY_NOT_FOUND", "Weight entry not found.")
        coEvery { weights.delete(ala.id, earlier.id) } throws gone
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)

        model.removeLatestWeight(ala.id)

        coVerify { weights.delete(ala.id, logged.id) }
        assertEquals(listOf(earlier), model.state.value.profiles.single().weights)
        assertEquals(listOf(earlierDay), model.state.value.profiles.single().days)

        model.removeLatestWeight(ala.id)

        coVerify { weights.delete(ala.id, earlier.id) }
        assertEquals(WeightLog(problem = WeightProblem.RemoveFailed(gone)), model.state.value.weightLogs[ala.id])
        assertEquals(listOf(earlier), model.state.value.profiles.single().weights)
        coVerify(exactly = 2) { weights.days(ala.id, any(), any()) }
    }

    @Test
    fun `a weight logged without a network is the newest and waits, the screen offline, and once it is sent the weights are read again`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        coEvery { weights.entries(ala.id, any()) } returns listOf(earlier)
        coEvery { weights.days(ala.id, any(), any()) } returns listOf(earlierDay)
        val taken = QueuedChange.WeightLogged(ala.id, 80.2, "2026-10-17T07:00:00Z", "key")
        coEvery { weights.log(ala.id, 80.2) } coAnswers { queue.submit(taken, offline) }
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        val waiting = WeightEntry("key", 80.2, Instant.parse("2026-10-17T07:00:00Z"))
        assertEquals(listOf(waiting, earlier), model.state.value.shown.single().weights)
        assertEquals(setOf("key"), model.state.value.waitingEntries)
        assertEquals(WeightLog(), model.state.value.weightLogs[ala.id])
        assertTrue(model.state.value.offline)
        // What was read stays as read.
        assertEquals(listOf(earlier), model.state.value.profiles.single().weights)

        val sent = WeightEntry("sent", 80.2, Instant.parse("2026-10-17T07:00:00Z"))
        val sentDay = WeightPoint(LocalDate.parse("2026-10-17"), 80.2, 80.4)
        coEvery { weights.entries(ala.id, any()) } returns listOf(sent, earlier)
        coEvery { weights.days(ala.id, any(), any()) } returns listOf(earlierDay, sentDay)
        runBlocking { queue.drain { } }

        assertEquals(listOf(sent, earlier), model.state.value.shown.single().weights)
        assertEquals(listOf(earlierDay, sentDay), model.state.value.shown.single().days)
        assertEquals(emptySet<String>(), model.state.value.waitingEntries)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `a weight taken back while it waits leaves the queue unsent, and one taken back without a network is left out until it is sent`() {
        coEvery { weights.entries(ala.id, any()) } returns listOf(logged, earlier)
        coEvery { weights.days(ala.id, any(), any()) } returns listOf(earlierDay, loggedDay)
        coEvery { weights.log(ala.id, 80.2) } coAnswers { queue.submit(QueuedChange.WeightLogged(ala.id, 80.2, "2026-10-17T07:00:00Z", "key"), offline) }
        coEvery { weights.delete(ala.id, logged.id) } coAnswers { queue.submit(QueuedChange.WeightDeleted(ala.id, logged.id), offline) }
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)
        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        model.removeLatestWeight(ala.id)

        assertEquals(listOf(logged, earlier), model.state.value.shown.single().weights)
        assertTrue(runBlocking { queue.waiting.first() }.isEmpty())
        assertEquals(WeightLog(), model.state.value.weightLogs[ala.id])

        model.removeLatestWeight(ala.id)

        assertEquals(listOf(earlier), model.state.value.shown.single().weights)
        assertEquals(listOf(QueuedChange.WeightDeleted(ala.id, logged.id)), runBlocking { queue.waiting.first() }.map { it.change })
        // What was read stays as read until the removal is sent.
        assertEquals(listOf(logged, earlier), model.state.value.profiles.single().weights)
    }

    @Test
    fun `days that cannot be read again after a change are said on the card, which keeps its weights, until a later reading has them`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        coEvery { weights.entries(ala.id, any()) } returns listOf(earlier)
        val refusal = ApiException(429, "RATE_LIMITED", "Too many requests.", retryAfterSeconds = 30)
        val today = logged.copy(kg = 80.2)
        val todayDay = WeightPoint(LocalDate.parse("2026-10-16"), 80.2, 80.4)
        coEvery { weights.days(ala.id, any(), any()) } returns listOf(earlierDay) andThenThrows refusal andThen listOf(earlierDay, todayDay)
        coEvery { weights.log(ala.id, 80.2) } returns Submitted.Sent(today)
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        val unread = model.state.value.profiles.single()
        assertSame(refusal, unread.weightsError)
        assertEquals(listOf(today, earlier), unread.weights)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)

        val read = model.state.value.profiles.single()
        assertNull(read.weightsError)
        assertEquals(listOf(earlierDay, todayDay), read.days)
    }

    @Test
    fun `days read again after a change and answered after a later reading's are left out`() {
        val users = users().also { coEvery { it.me() } returns account("kg") }
        coEvery { weights.entries(ala.id, any()) } returns listOf(earlier)
        val today = logged.copy(kg = 80.2)
        coEvery { weights.log(ala.id, 80.2) } returns Submitted.Sent(today)
        coEvery { weights.delete(ala.id, today.id) } returns Submitted.Sent(Unit)
        val afterTheLog = CompletableDeferred<List<WeightPoint>>()
        val afterTheRemoval = CompletableDeferred<List<WeightPoint>>()
        val answers = ArrayDeque(listOf(CompletableDeferred(listOf(earlierDay)), afterTheLog, afterTheRemoval))
        coEvery { weights.days(ala.id, any(), any()) } coAnswers { answers.removeFirst().await() }
        val model = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry)

        model.typeWeight(ala.id, "80.2")
        model.logWeight(ala.id)
        model.removeLatestWeight(ala.id)
        afterTheRemoval.complete(listOf(earlierDay))
        afterTheLog.complete(listOf(earlierDay, WeightPoint(LocalDate.parse("2026-10-16"), 80.2, 80.4)))

        assertEquals(listOf(earlierDay), model.state.value.profiles.single().days)
        assertEquals(listOf(earlier), model.state.value.profiles.single().weights)
    }

    @Test
    fun `the bell counts a notification read on the phone as read, while its reading waits and once it is sent`() {
        coEvery { notifications.unread() } returns json.decodeFromString<List<NotificationDto>>(fixture("notifications-unread")).map { it.toDomain() }
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)
        assertEquals(3, model.state.value.shownUnread)

        runBlocking { queue.submit(QueuedChange.NotificationRead("read-on-the-phone"), offline) }
        assertEquals(2, model.state.value.shownUnread)

        runBlocking { queue.drain { } }
        assertEquals(2, model.state.value.shownUnread)
    }

    @Test
    fun `the bell counts the notifications not read yet, read again on coming back, and keeps its count while they cannot be read`() {
        coEvery { notifications.unread() } returns json.decodeFromString<List<NotificationDto>>(fixture("notifications-unread")).map { it.toDomain() }
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)
        assertEquals(3, model.state.value.unread)

        coEvery { notifications.unread() } throws IOException("unreachable")
        model.shownAgain(cameToTheFront = false)
        assertEquals(3, model.state.value.unread)

        coEvery { notifications.unread() } returns emptyList()
        model.shownAgain(cameToTheFront = false)
        assertEquals(0, model.state.value.unread)
    }

    @Test
    fun `what each profile ate today is read with it, and a failure of that degrades its card alone`() {
        val users = mockk<UserRepository>()
        val (ala, olek) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        val refusal = ApiException(429, "RATE_LIMITED", "Too many requests.", retryAfterSeconds = 30)
        coEvery { users.profiles() } returns listOf(ala, olek)
        coEvery { users.calorieTarget(any()) } throws refusal
        coEvery { diary.day("a", LocalDate.now()) } returns day("a", LocalDate.now(), eaten = 640.0)
        coEvery { diary.day("b", LocalDate.now()) } throws refusal

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertEquals(640.0, state.profiles[0].today?.eaten?.calories)
        assertNull(state.profiles[0].todayError)
        assertNull(state.profiles[1].today)
        assertSame(refusal, state.profiles[1].todayError)
    }

    @Test
    fun `without a network the day of a profile read otherwise is the one kept, and none kept is no failure`() {
        val users = mockk<UserRepository>()
        val (ala, olek) = listOf(Profile("a", "Ala", "balanced", 4, 70.0, null), Profile("b", "Olek", "vegan", 3, 70.0, null))
        coEvery { users.profiles() } returns listOf(ala, olek)
        coEvery { users.calorieTarget(any()) } throws IOException("no network")
        coEvery { diary.day(any(), any()) } throws IOException("no network")
        coEvery { diary.keptDay("a", LocalDate.now()) } returns day("a", LocalDate.now(), eaten = 320.0)

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertEquals(320.0, state.profiles[0].today?.eaten?.calories)
        assertNull(state.profiles[1].today)
        assertNull(state.profiles[1].todayError)
    }

    @Test
    fun `started without a network it shows the profiles kept with their days, says since when, and nothing else of them`() {
        val users = mockk<UserRepository>()
        val ala = Profile("a", "Ala", "balanced", 4, 70.0, null)
        coEvery { users.profiles() } throws IOException("no network")
        coEvery { users.me() } throws IOException("no network")
        coEvery { users.keptProfiles() } returns KeptProfiles(listOf(ala), readAt = 1234L)
        coEvery { notifications.unread() } throws IOException("no network")
        coEvery { diary.keptDay("a", LocalDate.now()) } returns day("a", LocalDate.now(), eaten = 320.0)

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertNull(state.error)
        assertTrue(state.offline)
        assertEquals(1234L, state.readAt)
        assertEquals(listOf(ala), state.profiles.map { it.profile })
        assertTrue(state.profiles.single().keptOnly)
        assertEquals(320.0, state.profiles.single().today?.eaten?.calories)
    }

    @Test
    fun `started without a network and with nothing kept it says what went wrong`() {
        val users = mockk<UserRepository>()
        val failure = IOException("no network")
        coEvery { users.profiles() } throws failure
        coEvery { users.me() } throws failure
        coEvery { users.keptProfiles() } returns null
        coEvery { notifications.unread() } throws failure

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertTrue(state.error is IOException)
        assertEquals(emptyList<DashboardViewModel.ProfileStats>(), state.profiles)
    }

    @Test
    fun `a refusal of the server is no want of a network, the profiles kept are not asked for`() {
        val users = mockk<UserRepository>()
        val refusal = ApiException(401, "UNAUTHORIZED", "Sign in.")
        coEvery { users.profiles() } throws refusal
        coEvery { users.me() } throws refusal
        coEvery { notifications.unread() } throws refusal

        val state = DashboardViewModel(users, plans, weights, notifications, queue, diary, units, server, pantry).state.value

        assertSame(refusal, state.error)
        coVerify(exactly = 0) { users.keptProfiles() }
    }

    @Test
    fun `a day of a card says how many changes that wait to be sent its sum leaves out, and is read again when one is sent`() {
        val users = mockk<UserRepository>()
        val ala = Profile("a", "Ala", "balanced", 4, 70.0, null)
        val changes = MemoryChanges()
        val waiting = changeQueue(changes)
        coEvery { users.profiles() } returns listOf(ala)
        coEvery { users.calorieTarget(any()) } throws IOException("no network")
        val model = DashboardViewModel(users, plans, weights, notifications, waiting, diary, units, server, pantry)
        val added = QueuedChange.DiaryAdded("a", LocalDate.now().toString(), "lunch", "Soup", calories = 300.0, servings = 1.0, key = "k")

        runBlocking { waiting.submit(added) { throw IOException("no network") } }

        val stats = model.state.value.profiles.single()
        assertEquals(1, model.state.value.leftOut(stats))
        assertEquals(0.0, stats.today?.eaten?.calories)

        coEvery { diary.day("a", LocalDate.now()) } returns day("a", LocalDate.now(), eaten = 300.0)
        runBlocking { waiting.drain { } }

        assertEquals(0, model.state.value.leftOut(model.state.value.profiles.single()))
        assertEquals(300.0, model.state.value.profiles.single().today?.eaten?.calories)
    }

    @Test
    fun `a change of another day, or of another profile, is none the sum of today leaves out`() {
        val users = mockk<UserRepository>()
        val ala = Profile("a", "Ala", "balanced", 4, 70.0, null)
        val waiting = changeQueue()
        coEvery { users.profiles() } returns listOf(ala)
        coEvery { users.calorieTarget(any()) } throws IOException("no network")
        val model = DashboardViewModel(users, plans, weights, notifications, waiting, diary, units, server, pantry)

        runBlocking {
            waiting.submit(QueuedChange.DiaryAdded("a", LocalDate.now().minusDays(1).toString(), "lunch", "Yesterday's", calories = 1.0, key = "y")) { throw IOException("no network") }
            waiting.submit(QueuedChange.DiaryAdded("b", LocalDate.now().toString(), "lunch", "Olek's", calories = 1.0, key = "o")) { throw IOException("no network") }
        }

        assertEquals(0, model.state.value.leftOut(model.state.value.profiles.single()))
    }

    private val breakfast = DiaryPlanMeal("m1", "breakfast", "Owsianka", "r1", eaten = false, calories = 400.0, protein = 20.0)
    private val lunch = DiaryPlanMeal("m2", "lunch", "Zupa", "r2", eaten = false, calories = 600.0, protein = 30.0)

    /** Today with a plan of [meals], and [eaten] kilocalories of it eaten. */
    private fun planned(meals: List<DiaryPlanMeal>, eaten: Double = 0.0) = day("a", LocalDate.now(), eaten)
        .copy(targetFromPlan = true, plan = DiaryDayPlan("p", skipped = false, meals = meals, calorieDelta = 0.0, offTarget = null))

    private fun DashboardViewModel.meals() = state.value.mealsOf(state.value.profiles.single())

    /** What the server answers to a mark: the plan, and the portions it had [sized] again. */
    private fun answered(vararg sized: ScaleChange) = Rebalanced(
        plan = mockk(),
        rebalance = Rebalance("day", bestEffort = false, changes = sized.toList(), unabsorbedKcal = 0.0, caloriesBefore = 0.0, caloriesAfter = 0.0),
        fallbackReason = null,
    )

    @Test
    fun `a meal marked eaten shows the day as the server then has it, and its food is offered off the pantry`() {
        coEvery { diary.day("a", LocalDate.now()) } returnsMany
            listOf(planned(listOf(breakfast, lunch)), planned(listOf(breakfast.copy(eaten = true), lunch), eaten = 400.0))
        coEvery { plans.setEaten("p", "m1", true) } returns Submitted.Sent(answered())
        coEvery { pantry.eaten(EatenOf.Meal("p", "m1")) } returns EatenPantry("Ala", offer = listOf(mockk()), taken = emptyList())
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)

        model.markEaten("a", breakfast)

        assertEquals(listOf(true, false), model.meals().map { it.eaten })
        assertEquals(400.0, model.state.value.profiles.single().today?.eaten?.calories)
        assertFalse(model.state.value.marking)
        assertNull(model.state.value.resizedFor)
        assertEquals(PantryQuestion.TAKE, model.pantryQuestions.window.value?.question)
    }

    @Test
    fun `a mark that had the day's other portions sized again says so for its profile, until the next one`() {
        coEvery { diary.day("a", LocalDate.now()) } returns planned(listOf(breakfast, lunch))
        coEvery { plans.setEaten("p", "m1", true) } returns Submitted.Sent(answered(ScaleChange("m2", before = 1.0, after = 1.2)))
        coEvery { plans.setEaten("p", "m2", true) } returns Submitted.Sent(answered())
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)

        model.markEaten("a", breakfast)
        assertEquals("a", model.state.value.resizedFor)

        model.markEaten("a", lunch)
        assertNull(model.state.value.resizedFor)
    }

    @Test
    fun `a meal marked eaten is shown eaten where the day cannot be read after it`() {
        coEvery { diary.day("a", LocalDate.now()) } returns planned(listOf(breakfast, lunch)) andThenThrows IOException("no network")
        coEvery { plans.setEaten("p", "m1", true) } returns Submitted.Sent(answered())
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)

        model.markEaten("a", breakfast)

        assertEquals(listOf(true, false), model.meals().map { it.eaten })
    }

    @Test
    fun `without a network a meal marked eaten waits to be sent, is shown eaten all the same, and nothing is asked of the pantry`() {
        coEvery { diary.day("a", LocalDate.now()) } returns planned(listOf(breakfast, lunch))
        val waiting = changeQueue()
        coEvery { plans.setEaten("p", "m1", true) } coAnswers {
            waiting.submit(QueuedChange.Eaten("p", "m1", true)) { throw IOException("no network") }
        }
        val model = DashboardViewModel(users(), plans, weights, notifications, waiting, diary, units, server, pantry)

        model.markEaten("a", breakfast)

        assertEquals(listOf(true, false), model.meals().map { it.eaten })
        assertEquals(setOf("m1"), model.state.value.waitingMeals)
        assertTrue(model.state.value.offline)
        assertFalse(model.state.value.marking)
        coVerify(exactly = 0) { pantry.eaten(any()) }
    }

    @Test
    fun `a mark the server refuses is said, and the meal stays as it was`() {
        val refusal = ApiException(409, "CONFLICT", "The plan changed.")
        coEvery { diary.day("a", LocalDate.now()) } returns planned(listOf(breakfast, lunch))
        coEvery { plans.setEaten("p", "m1", true) } throws refusal
        val model = DashboardViewModel(users(), plans, weights, notifications, queue, diary, units, server, pantry)

        model.markEaten("a", breakfast)

        assertSame(refusal, model.state.value.markFailed)
        assertEquals(listOf(false, false), model.meals().map { it.eaten })
        assertFalse(model.state.value.marking)
    }
}
