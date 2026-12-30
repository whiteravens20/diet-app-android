// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiErrorIssueDto
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.DiaryRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.DayKind
import net.whiteravens.dietapp.domain.DaySetting
import net.whiteravens.dietapp.domain.DiaryAmount
import net.whiteravens.dietapp.domain.DiaryCopied
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.DiaryDayPlan
import net.whiteravens.dietapp.domain.DiaryEntry
import net.whiteravens.dietapp.domain.DiaryIngredient
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.EatenElsewhere
import net.whiteravens.dietapp.domain.GramsCome
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.DiaryWritten
import net.whiteravens.dietapp.domain.EatenFood
import net.whiteravens.dietapp.domain.EatenOf
import net.whiteravens.dietapp.domain.EatenPantry
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.Product
import net.whiteravens.dietapp.domain.ProductSource
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.RecipePage
import net.whiteravens.dietapp.domain.ScaleChange
import net.whiteravens.dietapp.domain.ShownAmount
import net.whiteravens.dietapp.domain.mealAt
import net.whiteravens.dietapp.testing.HeldChanges
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.ui.common.PantryQuestion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import net.whiteravens.dietapp.domain.PlanEffects
import net.whiteravens.dietapp.domain.EffectList
import net.whiteravens.dietapp.domain.EatenBefore
import net.whiteravens.dietapp.domain.EatenOftenAndLately

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModelTest {
    private val ala = Profile("a", "Ala", "balanced", 4, 70.0, null)
    private val olek = Profile("b", "Olek", "vegan", 3, 70.0, null)
    private val today: LocalDate = LocalDate.now()

    private val users = mockk<UserRepository>().also { users ->
        coEvery { users.profiles() } returns listOf(ala, olek)
        coEvery { users.profilesOrKept() } coAnswers { users.profiles() }
    }
    private val diary = mockk<DiaryRepository>().also {
        coEvery { it.keptDay(any(), any()) } returns null
        coEvery { it.day(any(), any()) } coAnswers { day(firstArg(), secondArg()) }
    }
    private val plans = mockk<MealPlanRepository>()
    private val recipes = mockk<RecipeRepository>()
    private val queue: ChangeQueue = changeQueue()

    private val offline = IOException("no network")

    private val main = UnconfinedTestDispatcher()

    /** The application's scope, which outlives a screen: where a removal still held when the model is cleared is sent. */
    private val application = CoroutineScope(main)

    @Before
    fun mainThread() = Dispatchers.setMain(main)

    @After
    fun reset() = Dispatchers.resetMain()

    private fun entry(id: String, slot: String = "lunch", name: String = "Stew") = DiaryEntry(id, slot, "recipe", name, 1.0, null, 300.0, null, false)

    private fun meal(id: String, slot: String = "dinner", eaten: Boolean = false, recipeId: String? = "r") = DiaryPlanMeal(id, slot, "Meal $id", recipeId, eaten, 500.0)

    private fun day(
        profileId: String = "a",
        date: LocalDate = today,
        entries: List<DiaryEntry> = emptyList(),
        plan: DiaryDayPlan? = null,
        eaten: Double = 0.0,
        syncedAt: Long? = null,
        otherPlans: List<EatenElsewhere> = emptyList(),
    ) = DiaryDay(
        profileId,
        date.toString(),
        Nutrition(2000.0, 100.0, 60.0, 250.0),
        plan != null,
        plan,
        entries,
        Nutrition(eaten, 0.0, 0.0, 0.0),
        false,
        syncedAt,
        otherPlans = otherPlans,
    )

    private fun plan(vararg meals: DiaryPlanMeal, offTarget: String? = null) = DiaryDayPlan("p", false, meals.toList(), 0.0, offTarget)

    private fun model(
        profileId: String? = null,
        date: String? = null,
        adding: Boolean = false,
        // The screen's saved state, as Android gives it back to a screen it ended the app under.
        kept: SavedStateHandle? = null,
        pantry: PantryRepository = mockk(relaxed = true),
    ) = DiaryViewModel(
        kept ?: SavedStateHandle(buildMap {
            profileId?.let { put("profileId", it) }
            date?.let { put("date", it) }
            put("adding", adding)
        }),
        diary,
        users,
        plans,
        recipes,
        queue,
        server,
        application,
        pantry,
    )

    private val server = mockk<ServerRepository>().also {
        every { it.rules } returns MutableStateFlow(InstanceRules(maxProfiles = 2, catalogueSupply = emptyMap(), productsOffered = true, productLookups = true))
    }

    private val milk = Product(
        id = "p",
        code = "5900512320359",
        name = "Mleko",
        brand = "Mlekovita",
        pack = "1l",
        unit = "ml",
        packAmount = 1000.0,
        servingAmount = 250.0,
        calories = 60.0,
        protein = 3.2,
        fat = 3.2,
        carbs = 4.7,
        fiber = null,
        sugars = 4.7,
        salt = 0.1,
        saturatedFat = 2.1,
        energyWorkedOut = false,
        doubtful = false,
    )

    private fun DiaryViewModel.typeOwnMeal(name: String = "Soup", calories: String = "300") {
        window.chooseKind(EntryKind.MEAL)
        window.typeEntry(EntryField.NAME) { it.copy(name = name) }
        window.typeEntry(EntryField.CALORIES) { it.copy(calories = calories) }
    }

    /** A plan of one day, which holds the meals [changes] speak of. */
    private fun planHolding(changes: List<ScaleChange>) = mockk<MealPlan> {
        every { id } returns "p"
        every { days } returns listOf(
            mockk<PlanDay> {
                every { meals } returns changes.map { change -> mockk<Meal> { every { id } returns change.mealId } }
            },
        )
    }

    private fun rebalanced(vararg changes: ScaleChange, left: Double = 0.0, scope: String = "day"): Rebalanced =
        Rebalanced(planHolding(changes.toList()), Rebalance(scope, false, changes.toList(), left, 2500.0, 2000.0), null)

    // ── What opens ──────────────────────────────────────────────────────────

    @Test
    fun `it opens on the first profile and today, and reads that day`() {
        val state = model().state.value

        assertEquals("a", state.profileId)
        assertEquals(today, state.date)
        assertEquals(today.toString(), state.day?.date)
        assertFalse(state.loading)
    }

    @Test
    fun `grams that stand whose protein the weight takes out of bounds are said over the diary, and nothing of a profile without them`() {
        val outside = GramsCome(calories = 2100, difference = 0, proteinPerKg = 3.4, proteinOutside = "over")
        coEvery { users.profilesOrKept() } returns listOf(ala.copy(gramsStand = true), olek)
        coEvery { users.calorieTarget("a") } returns mockk<CalorieTarget>().also { every { it.grams } returns outside }
        val model = model()

        assertEquals(outside, model.state.value.gramsOutside)
        model.pickProfile("b")
        assertNull(model.state.value.gramsOutside)
        coVerify(exactly = 0) { users.calorieTarget("b") }
    }

    @Test
    fun `a day's own setting is sent for the day shown, and the window closes on the day as it then stands`() {
        val set = day().copy(setting = DaySetting(dayType = DayKind.REST), weekKind = DayKind.TRAINING)
        coEvery { diary.setDay("a", today, DaySetting(dayType = DayKind.REST)) } returns set
        val model = model()

        model.openSetting()
        assertTrue(model.state.value.settingOpen)
        model.saveSetting(DaySetting(dayType = DayKind.REST))

        val state = model.state.value
        assertFalse(state.settingOpen)
        assertFalse(state.settingSaving)
        assertEquals(set, state.day)
        coVerify { diary.setDay("a", today, DaySetting(dayType = DayKind.REST)) }
    }

    @Test
    fun `a day's setting refused keeps the window open and says why, and none sends the day back to its week`() {
        val refused = ApiException(400, ApiException.VALIDATION_FAILED, "Request payload failed validation.")
        coEvery { diary.setDay("a", today, DaySetting(calorieTarget = 900)) } throws refused
        coEvery { diary.setDay("a", today, null) } returns day()
        val model = model()

        model.openSetting()
        model.saveSetting(DaySetting(calorieTarget = 900))
        assertTrue(model.state.value.settingOpen)
        assertSame(refused, model.state.value.settingError)

        model.saveSetting(null)
        assertFalse(model.state.value.settingOpen)
        assertNull(model.state.value.settingError)
        coVerify { diary.setDay("a", today, null) }
    }

    @Test
    fun `a way here names the profile and the day`() {
        val state = model(profileId = "b", date = "2026-10-20").state.value

        assertEquals("b", state.profileId)
        assertEquals(LocalDate.parse("2026-10-20"), state.date)
        coVerify { diary.day("b", LocalDate.parse("2026-10-20")) }
    }

    @Test
    fun `a day no request may name goes to today, and a profile that is not there to the first`() {
        assertEquals(today, model(date = "1999-12-31").state.value.date)
        assertEquals(today, model(date = "2101-01-01").state.value.date)
        assertEquals(today, model(date = "not a day").state.value.date)
        assertEquals("a", model(profileId = "gone").state.value.profileId)
    }

    @Test
    fun `an account without profiles has no day to read`() {
        coEvery { users.profilesOrKept() } returns emptyList()

        val state = model().state.value

        assertNull(state.profileId)
        assertNull(state.day)
        coVerify(exactly = 0) { diary.day(any(), any()) }
    }

    @Test
    fun `profiles that cannot be read say why, and asked again they are read`() {
        coEvery { users.profilesOrKept() } throws offline
        val model = model()

        assertSame(offline, model.state.value.profilesError)

        coEvery { users.profilesOrKept() } returns listOf(ala)
        model.pull()

        assertNull(model.state.value.profilesError)
        assertEquals("a", model.state.value.profileId)
    }

    @Test
    fun `asked for by today's card, the window opens at the meal of the hour, once`() {
        val handle = SavedStateHandle(mapOf("profileId" to "a", "adding" to true))
        val before = mealAt(LocalTime.now())

        val model = DiaryViewModel(handle, diary, users, plans, recipes, queue, server, application, mockk(relaxed = true))

        assertTrue(model.state.value.form?.slot == before || model.state.value.form?.slot == mealAt(LocalTime.now()))
        assertEquals(false, handle.get<Boolean>("adding"))
    }

    @Test
    fun `the window offers what was eaten often at its meal and lately, reads it again for another meal, and takes one in at a press`() {
        every { server.rules } returns MutableStateFlow(
            InstanceRules(maxProfiles = 2, catalogueSupply = emptyMap(), productsOffered = true, productLookups = true, diaryRecent = true),
        )
        val egg = DiaryIngredient("egg", "Large egg", listOf("g", "piece"), "egg", "g", 143.0)
        val coffee = EatenBefore.OwnMeal("Coffee with milk", 1.0, 60.0, 3.0, null, null, 60)
        coEvery { diary.eatenBefore("a", "breakfast") } returns EatenOftenAndLately(listOf(EatenBefore.OfIngredient(egg, 2.0, "piece", 143)), listOf(coffee))
        coEvery { diary.eatenBefore("a", "snack") } returns EatenOftenAndLately(emptyList(), emptyList())
        val model = model()

        model.openWindow("breakfast")
        assertEquals(listOf("Large egg"), model.state.value.form?.offered?.often?.map { (it as EatenBefore.OfIngredient).ingredient.name })
        model.window.chooseSlot("snack")
        coVerify(exactly = 1) { diary.eatenBefore("a", "snack") }
        assertEquals(true, model.state.value.form?.offered?.isEmpty)
        model.window.chooseSlot("breakfast")

        // Taken in as if found, in its last amount; the estimated figures left to be estimated again.
        model.window.pickOffered(coffee)
        val form = model.state.value.form!!
        assertEquals(listOf(EntryKind.MEAL, "Coffee with milk", "1", "60", "3", "", ""), listOf(form.kind, form.name, form.servings, form.calories, form.protein, form.fat, form.carbs))
        model.window.pickOffered(EatenBefore.OfIngredient(egg, 2.0, "piece", 143))
        assertEquals(listOf(EntryKind.INGREDIENT, "Large egg", "2", "piece"), with(model.state.value.form!!) { listOf(kind, ingredient?.name, quantity, unit) })
    }

    @Test
    fun `a window opened before the instance is known offers what was eaten before once it is`() {
        val rules = MutableStateFlow<InstanceRules?>(null)
        every { server.rules } returns rules
        val coffee = EatenBefore.OwnMeal("Coffee with milk", 1.0, 60.0, 3.0, null, null, 60)
        coEvery { diary.eatenBefore("a", "dinner") } returns EatenOftenAndLately(listOf(coffee), emptyList())
        val model = model()

        model.openWindow("dinner")
        coVerify(exactly = 0) { diary.eatenBefore(any(), any()) }

        rules.value = InstanceRules(maxProfiles = 2, catalogueSupply = emptyMap(), productsOffered = true, productLookups = true, diaryRecent = true)
        coVerify(exactly = 1) { diary.eatenBefore("a", "dinner") }
        assertEquals(listOf<EatenBefore>(coffee), model.state.value.form?.offered?.often)
    }

    @Test
    fun `an instance that does not offer what was eaten before is not asked for it`() {
        val model = model()

        model.openWindow("breakfast")

        coVerify(exactly = 0) { diary.eatenBefore(any(), any()) }
        assertNull(model.state.value.form?.offered)
    }

    @Test
    fun `a day's own button opens at its meal, and the general one on another day at the first meal the day has`() {
        coEvery { diary.day(any(), LocalDate.parse("2026-10-20")) } returns day(date = LocalDate.parse("2026-10-20"), entries = listOf(entry("e", slot = "snack")))
        val model = model(date = "2026-10-20")

        model.openWindow("dinner")
        assertEquals("dinner", model.state.value.form?.slot)
        model.closeWindow()

        model.openWindowNow()
        assertEquals("snack", model.state.value.form?.slot)
    }

    // ── Reading, with a network and without ─────────────────────────────────

    @Test
    fun `what was kept of a day is shown, with when, where it cannot be read for want of a network`() {
        coEvery { diary.keptDay("a", today) } returns day(eaten = 640.0, syncedAt = 1234L)
        coEvery { diary.day("a", today) } throws offline

        val state = model().state.value

        assertTrue(state.offline)
        assertEquals(640.0, state.day?.eaten?.calories)
        assertEquals(1234L, state.readAt)
        assertNull(state.error)
    }

    @Test
    fun `a day neither read nor kept, for want of a network, is no failure, it takes what is written all the same`() {
        coEvery { diary.day("a", today) } throws offline

        val state = model().state.value

        assertTrue(state.offline)
        assertNull(state.day)
        assertNull(state.error)
        assertTrue(state.canAdd)
    }

    @Test
    fun `a refusal of the server says why, what was read is not kept up, and asked again it is read`() {
        val refusal = ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        coEvery { diary.day("a", today) } throws refusal
        val model = model()

        assertSame(refusal, model.state.value.error)
        assertFalse(model.state.value.offline)

        coEvery { diary.day("a", today) } returns day()
        model.retry()

        assertNull(model.state.value.error)
    }

    @Test
    fun `a window opened without a network opens on what can be written without one, one opened before finds out, unless something was done in it`() {
        coEvery { diary.day("a", today) } throws offline
        val model = model()

        model.openWindow("lunch")
        assertEquals(EntryKind.MEAL, model.state.value.form?.kind)

        val told = model(profileId = "a", adding = true)
        assertEquals(EntryKind.MEAL, told.state.value.form?.kind)
    }

    @Test
    fun `read anew, what is shown stays until the answer, and stays where none comes`() {
        val model = model()
        coEvery { diary.day("a", today) } throws offline

        model.pull()

        assertEquals(today.toString(), model.state.value.day?.date)
        assertTrue(model.state.value.offline)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `read anew with an answer, the screen is no longer offline`() {
        coEvery { diary.day("a", today) } throws offline
        val model = model()
        coEvery { diary.day("a", today) } returns day(eaten = 100.0)

        model.pull()

        assertFalse(model.state.value.offline)
        assertEquals(100.0, model.state.value.day?.eaten?.calories)
    }

    @Test
    fun `shown again after another screen it reads at once, back from another app only as often as it may`() {
        val model = model()

        model.shownAgain(cameToTheFront = true)
        coVerify(exactly = 1) { diary.day("a", today) }

        model.shownAgain(cameToTheFront = false)
        coVerify(exactly = 2) { diary.day("a", today) }
    }

    @Test
    fun `a profile made elsewhere is there with its day once the diary is shown again, which says until then that there is none`() {
        coEvery { users.profiles() } returns emptyList()
        val model = model()
        assertNull(model.state.value.profileId)

        val found = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { found.await() }
        model.pull()
        assertFalse(model.state.value.loadingProfiles)
        assertTrue(model.state.value.pulled)
        found.complete(listOf(ala))

        assertEquals("a", model.state.value.profileId)
        assertEquals("a", model.state.value.day?.profileId)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `shown again, the profile shown stays beside one made since, stays where none can be read, and deleted elsewhere gives way to the first`() {
        val kept = SavedStateHandle(mapOf("profileId" to "b"))
        val model = model(kept = kept)
        val ela = Profile("c", "Ela", "balanced", 3, 70.0, null)

        coEvery { users.profiles() } returns listOf(ala, olek, ela)
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ala, olek, ela), model.state.value.profiles)
        assertEquals("b", model.state.value.profileId)

        coEvery { users.profiles() } throws offline
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ala, olek, ela), model.state.value.profiles)
        assertEquals("b", model.state.value.profileId)

        // The day of a profile the account no longer has is refused first, and the profiles answer after it.
        val left = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { left.await() }
        coEvery { diary.day("b", any()) } throws ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        model.shownAgain(cameToTheFront = false)
        left.complete(listOf(ala, ela))
        assertEquals("a", model.state.value.profileId)
        assertEquals("a", model.state.value.day?.profileId)
        assertNull(model.state.value.error)
        assertEquals("a", kept.get<String>("profileId"))
    }

    @Test
    fun `what was changed of the profile elsewhere is followed once the diary is shown again, the grams that stand too`() {
        val outside = GramsCome(calories = 2100, difference = 0, proteinPerKg = 3.4, proteinOutside = "over")
        val target = mockk<CalorieTarget>().also { every { it.grams } returns outside }
        coEvery { users.profiles() } returns listOf(ala.copy(gramsStand = true))
        coEvery { users.calorieTarget("a") } returns target
        val model = model()
        assertEquals(outside, model.state.value.gramsOutside)

        coEvery { users.profiles() } returns listOf(ala.copy(gramsStand = false, waterTracking = false))
        model.shownAgain(cameToTheFront = false)
        assertNull(model.state.value.gramsOutside)
        assertEquals(false, model.state.value.profiles.single().waterTracking)

        coEvery { users.profiles() } returns listOf(ala.copy(gramsStand = true))
        model.shownAgain(cameToTheFront = false)
        assertEquals(outside, model.state.value.gramsOutside)
    }

    @Test
    fun `another day or another profile is read, and what was said of the one before goes`() {
        val model = model()
        coEvery { diary.remove("a", "e") } throws ApiException(500, "SERVER", "No.")
        model.remove(entry("e"))
        assertEquals(DiaryViewModel.Failure.REMOVE, model.state.value.failed?.first)
        model.failureSeen()
        assertNull(model.state.value.failed)
        model.remove(entry("e"))
        assertEquals(DiaryViewModel.Failure.REMOVE, model.state.value.failed?.first)

        val yesterday = today.minusDays(1)
        model.pickDay(yesterday)

        assertNull(model.state.value.failed)
        assertEquals(yesterday, model.state.value.date)
        assertEquals(yesterday.minusDays(1), model.state.value.copyFrom)
        coVerify { diary.day("a", yesterday) }

        model.pickProfile("b")

        assertEquals("b", model.state.value.profileId)
        coVerify { diary.day("b", yesterday) }
    }

    @Test
    fun `no day a request may not name is gone to`() {
        val model = model(date = "2000-01-01")

        model.pickDay(LocalDate.parse("1999-12-31"))

        assertEquals(LocalDate.parse("2000-01-01"), model.state.value.date)
    }

    @Test
    fun `a time of the day that holds only a meal eaten from another plan is shown, with that meal`() {
        val elsewhere = EatenElsewhere(DiaryPlanMeal("m", "snack", "Owsianka", "r", true, 320.0), planId = "q", Macros(12.0, 8.0, 50.0))
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("e1", slot = "breakfast")), otherPlans = listOf(elsewhere))

        val state = model().state.value

        assertEquals(listOf("breakfast", "snack"), state.slots)
        assertEquals(listOf(elsewhere), state.day?.otherPlans)
    }

    @Test
    fun `a day to come and a day over a year back take no entry, and one with the most entries neither`() {
        assertTrue(model(date = today.plusDays(1).toString()).state.value.ahead)
        assertFalse(model(date = today.plusDays(1).toString()).state.value.canAdd)
        assertTrue(model(date = today.minusDays(367).toString()).state.value.tooOld)
        assertFalse(model(date = today.minusDays(366).toString()).state.value.tooOld)
        assertTrue(model(date = today.minusDays(366).toString()).state.value.canAdd)

        coEvery { diary.day("a", today) } returns day(entries = (1..40).map { entry("e$it") })
        assertTrue(model().state.value.full)
        assertFalse(model().state.value.canAdd)
    }

    @Test
    fun `a day holding more entries than may be written, as a removed plan's eaten meals leave it, reads whole and takes none`() {
        coEvery { diary.day("a", today) } returns day(entries = (1..45).map { entry("e$it") })

        val state = model().state.value

        assertEquals(45, state.entries.size)
        assertTrue(state.full)
        assertFalse(state.canAdd)
    }

    @Test
    fun `the meals a day has are those of its plan and those written for, in the order they are eaten`() {
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("e", slot = "snack")), plan = plan(meal("m", slot = "dinner"), meal("n", slot = "breakfast")))

        assertEquals(listOf("breakfast", "snack", "dinner"), model().state.value.slots)
    }

    // ── An entry written ────────────────────────────────────────────────────

    @Test
    fun `an entry written with a network closes the window, and the day is read anew`() {
        coEvery { diary.add(any(), any(), any()) } returns Submitted.Sent(DiaryWritten(entry("new"), null))
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal()
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("new")), eaten = 300.0)

        model.addEntry()

        coVerify { diary.add("a", today, NewDiaryEntry.OwnMeal("dinner", "Soup", 1.0, 300.0, null, null, null)) }
        assertNull(model.state.value.form)
        assertEquals(300.0, model.state.value.day?.eaten?.calories)
    }

    @Test
    fun `an entry of today sizes the day of the plan again, said as a change of the plan is, with the way back`() {
        val change = ScaleChange("n", 1.0, 0.8)
        val answer = rebalanced(change)
        coEvery { diary.add(any(), any(), any()) } returns Submitted.Sent(DiaryWritten(entry("new"), answer))
        coEvery { plans.undo("p", answer.rebalance!!) } returns rebalanced()
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        assertEquals(answer.rebalance, model.state.value.rebalance)
        assertEquals("p", model.state.value.rebalancedPlan)
        model.undoRebalance()
        coVerify { plans.undo("p", answer.rebalance!!) }
    }

    @Test
    fun `an entry written without a network closes the window and is shown waiting, the sum as the server had it, said to leave it out`() {
        val diaryQueue = changeQueue()
        coEvery { diary.add(any(), any(), any()) } coAnswers {
            val change = QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Soup", servings = 2.0, calories = 300.0, key = "k")
            diaryQueue.submit(change) { throw offline }
        }
        coEvery { diary.day("a", today) } returns day(eaten = 100.0)
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        val state = model.state.value
        assertNull(state.form)
        assertTrue(state.offline)
        assertEquals(100.0, state.day?.eaten?.calories)
        assertEquals(1, state.leftOut)
        val shown = state.entries.single()
        assertEquals("k", shown.id)
        assertEquals("Soup", shown.name)
        assertEquals(600.0, shown.calories)
        assertTrue("k" in state.waitingEntries)
        assertEquals(listOf("dinner"), state.slots)
    }

    @Test
    fun `once what waits is sent, the screen is no longer offline, and the day is read as the server has it`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } throws offline
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        runBlocking { diaryQueue.submit(QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Soup", calories = 300.0, key = "k")) { throw offline } }
        assertTrue(model.state.value.offline)
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("kept", slot = "dinner", name = "Soup")), eaten = 300.0)

        runBlocking { diaryQueue.drain { } }

        assertFalse(model.state.value.offline)
        assertEquals(0, model.state.value.leftOut)
        assertEquals(listOf("kept"), model.state.value.entries.map { it.id })
    }

    @Test
    fun `nothing is sent while the window holds what the API would refuse, and it says so`() {
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal(name = " ", calories = "much")

        model.addEntry()

        assertTrue(model.state.value.showProblems)
        assertTrue(model.state.value.form != null)
        coVerify(exactly = 0) { diary.add(any(), any(), any()) }
    }

    @Test
    fun `a refusal of the API by its fields stays in the window, by the field, until it is typed over`() {
        val refused = ApiException(
            400,
            "VALIDATION_FAILED",
            "Request payload failed validation.",
            issues = listOf(ApiErrorIssueDto(path = "servings", message = "m", code = "too_big", maximum = 20.0, inclusive = true)),
        )
        coEvery { diary.add(any(), any(), any()) } throws refused
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        assertTrue(model.state.value.form != null)
        assertTrue(model.state.value.refused["servings"] is FieldRefusal.TooBig)
        assertNull(model.state.value.windowError)

        model.window.typeEntry(EntryField.SERVINGS) { it.copy(servings = "2") }
        assertNull(model.state.value.refused["servings"])
    }

    @Test
    fun `a refusal of the API otherwise says why in the window, which stays as it is`() {
        val refused = ApiException(400, "DIARY_MACROS_OVER_ENERGY", "No.")
        coEvery { diary.add(any(), any(), any()) } throws refused
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        assertSame(refused, model.state.value.windowError)
        assertEquals("Soup", model.state.value.form?.name)
    }

    @Test
    fun `a window Android ends the app with comes back with what was typed in it, its meal and the day`() {
        val state = SavedStateHandle(mapOf("profileId" to "a", "date" to today.toString(), "adding" to false))
        val before = model(kept = state)
        before.openWindow("dinner")
        before.window.chooseKind(EntryKind.MEAL)
        before.window.typeEntry(EntryField.NAME) { it.copy(name = "Soup") }
        before.window.typeEntry(EntryField.CALORIES) { it.copy(calories = "320") }
        main.scheduler.advanceUntilIdle()

        // The process is ended: the view model goes, the saved state stays.
        val after = model(kept = state)
        main.scheduler.advanceUntilIdle()

        val form = after.state.value.form!!
        assertEquals(EntryKind.MEAL, form.kind)
        assertEquals("dinner", form.slot)
        assertEquals("Soup", form.name)
        assertEquals("320", form.calories)
        assertEquals(today, after.state.value.date)

        // Put away, it does not come back.
        after.closeWindow()
        main.scheduler.advanceUntilIdle()
        assertNull(model(kept = state).state.value.form)
    }

    @Test
    fun `a window open on a day and a profile picked on the screen comes back on that day and that profile`() {
        val state = SavedStateHandle(mapOf("profileId" to "a", "date" to today.toString(), "adding" to false))
        val before = model(kept = state)
        before.pickProfile("b")
        before.pickDay(today.minusDays(2))
        before.openWindow("lunch")
        before.window.chooseKind(EntryKind.MEAL)
        before.window.typeEntry(EntryField.NAME) { it.copy(name = "Stew") }
        main.scheduler.advanceUntilIdle()

        val after = model(kept = state)
        main.scheduler.advanceUntilIdle()

        assertEquals("b", after.state.value.profileId)
        assertEquals(today.minusDays(2), after.state.value.date)
        assertEquals("Stew", after.state.value.form?.name)
    }

    @Test
    fun `a recipe picked in a window Android ends the app with is read again by its id, with the servings typed for it`() {
        val oats = mockk<Recipe>(relaxed = true) { every { id } returns "oats" }
        coEvery { recipes.byId("oats") } returns oats
        val state = SavedStateHandle(mapOf("profileId" to "a", "adding" to false))
        val before = model(kept = state)
        before.openWindow("breakfast")
        before.window.pickRecipe(oats)
        before.window.typeEntry(EntryField.SERVINGS) { it.copy(servings = "1,5") }
        main.scheduler.advanceUntilIdle()

        val after = model(kept = state)
        main.scheduler.advanceUntilIdle()

        coVerify { recipes.byId("oats") }
        assertSame(oats, after.state.value.form?.recipe)
        assertEquals("1,5", after.state.value.form?.servings)
    }

    // ── Looking for what to write ───────────────────────────────────────────

    @Test
    fun `a search goes out from two letters, once typing pauses, and what it found is offered`() {
        val found = mockk<Recipe> { every { id } returns "found" }
        coEvery { recipes.search(any(), any()) } returns RecipePage(List(10) { found }, 1, 1)
        val model = model()
        model.openWindow("lunch")

        model.window.search("o")
        main.scheduler.advanceUntilIdle()
        assertFalse(model.state.value.form!!.searched)
        coVerify(exactly = 0) { recipes.search(any(), any()) }

        model.window.search("oat")
        model.window.search("oats")
        main.scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { recipes.search(match { it.search == "oats" }, any()) }
        assertTrue(model.state.value.form!!.searched)
        assertEquals(EntryWindow.OFFERED, model.state.value.form!!.recipes.size)
    }

    @Test
    fun `an ingredient is looked for in the catalogue, and picked in the unit the API offers first`() {
        val egg = DiaryIngredient("i", "Egg", listOf("g", "piece"), "piece", "g", 143.0)
        coEvery { diary.ingredients("egg") } returns listOf(egg)
        val model = model()
        model.openWindow("lunch")
        model.window.chooseKind(EntryKind.INGREDIENT)

        model.window.search("egg")
        main.scheduler.advanceUntilIdle()
        assertEquals(listOf(egg), model.state.value.form!!.ingredients)

        model.window.pickIngredient(egg)

        assertSame(egg, model.state.value.form!!.ingredient)
        assertEquals("g", model.state.value.form!!.unit)
        assertEquals("", model.state.value.form!!.search)
    }

    @Test
    fun `a search with no answer says so, and says nothing of what there is`() {
        coEvery { recipes.search(any(), any()) } throws offline
        val model = model()
        model.openWindow("lunch")

        model.window.search("oat")
        main.scheduler.advanceUntilIdle()

        assertTrue(model.state.value.form!!.searched)
        assertSame(offline, model.state.value.form!!.searchFailed)
        assertEquals(emptyList<Recipe>(), model.state.value.form!!.recipes)

        // Typed further, what was said of the last words goes.
        model.window.search("oats")
        assertNull(model.state.value.form!!.searchFailed)
    }

    @Test
    fun `a recipe picked empties the search, and picked again the servings start over`() {
        val found = mockk<Recipe> { every { id } returns "found" }
        val model = model()
        model.openWindow("lunch")

        model.window.pickRecipe(found)
        assertSame(found, model.state.value.form?.recipe)
        model.window.typeEntry(EntryField.SERVINGS) { it.copy(servings = "3") }

        model.window.unpick()

        assertNull(model.state.value.form?.recipe)
        assertEquals("1", model.state.value.form?.servings)
    }

    @Test
    fun `another kind leaves what was looked for, and what was said of it`() {
        val model = model()
        model.openWindow("lunch")
        model.window.search("oat")

        model.window.chooseKind(EntryKind.INGREDIENT)

        assertEquals("", model.state.value.form?.search)
        assertEquals(EntryKind.INGREDIENT, model.state.value.form?.kind)
        assertEquals("lunch", model.state.value.form?.slot)
    }

    // ── An entry changed, taken out ─────────────────────────────────────────

    @Test
    fun `an entry changed goes by what changes, and the day is read anew`() {
        coEvery { diary.change(any(), any(), any(), any(), any()) } returns Submitted.Sent(DiaryWritten(entry("e"), null))
        val model = model()
        val e = entry("e")

        model.openEdit(e)
        model.typeEdit { it.copy(servings = "2") }
        model.saveEdit()

        coVerify { diary.change("a", "e", null, 2.0, null) }
        assertNull(model.state.value.edit)
    }

    @Test
    fun `a change of an amount refused names it by the word alone, and the window says it at the field`() {
        val refused = ApiException(
            400,
            "VALIDATION_FAILED",
            "Request payload failed validation.",
            issues = listOf(ApiErrorIssueDto(path = "quantity", message = "m", code = "too_big", maximum = 5000.0, inclusive = true)),
        )
        coEvery { diary.change(any(), any(), any(), any(), any()) } throws refused
        val model = model()
        val milk = DiaryEntry("e", "snack", "ingredient", "Milk", null, DiaryAmount(250.0, "g", 250.0, "g"), 48.0, null, false)

        model.openEdit(milk)
        model.typeEdit { it.copy(quantity = "300") }
        model.saveEdit()

        assertTrue(model.state.value.refused[EntryField.QUANTITY.path] is FieldRefusal.TooBig)
        assertNull(model.state.value.windowError)
        assertTrue(model.state.value.edit != null)
    }

    @Test
    fun `a refusal by a field the window does not have is said in words, not swallowed`() {
        val refused = ApiException(
            400,
            "VALIDATION_FAILED",
            "Request payload failed validation.",
            issues = listOf(ApiErrorIssueDto(path = "date", message = "m", code = "custom")),
        )
        coEvery { diary.add(any(), any(), any()) } throws refused
        val model = model()
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        assertEquals(emptyMap<String, FieldRefusal>(), model.state.value.refused)
        assertSame(refused, model.state.value.windowError)
    }

    @Test
    fun `nothing changed, nothing is sent, and the window goes`() {
        val model = model()

        model.openEdit(entry("e"))
        model.saveEdit()

        assertNull(model.state.value.edit)
        coVerify(exactly = 0) { diary.change(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `an entry changed without a network is shown as changed, waiting, its figures unknown`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("e")))
        coEvery { diary.change("a", "e", null, 2.0, null) } coAnswers { diaryQueue.submit(QueuedChange.DiaryChanged("a", "e", null, 2.0, null)) { throw offline } }
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))

        model.openEdit(entry("e"))
        model.typeEdit { it.copy(servings = "2") }
        model.saveEdit()

        val shown = model.state.value.entries.single()
        assertEquals(2.0, shown.servings)
        assertNull(shown.calories)
        assertTrue("e" in model.state.value.waitingEntries)
        assertEquals(1, model.state.value.leftOut)
    }

    @Test
    fun `an entry that waits to be written is changed once the server has it`() {
        val diaryQueue = changeQueue()
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        runBlocking { diaryQueue.submit(QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Soup", calories = 300.0, key = "k")) { throw offline } }

        model.openEdit(model.state.value.entries.single())

        assertNull(model.state.value.edit)
    }

    @Test
    fun `an entry that waits to be written is taken out of the queue, unsent, and nothing is read for it`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } throws offline
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        runBlocking { diaryQueue.submit(QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Soup", calories = 300.0, key = "k")) { throw offline } }

        model.remove(model.state.value.entries.single())

        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertTrue(model.state.value.offline)
        coVerify(exactly = 0) { diary.remove(any(), any()) }
    }

    @Test
    fun `an entry taken out without a network is left out, waiting`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("e")))
        coEvery { diary.remove("a", "e") } coAnswers { diaryQueue.submit(QueuedChange.DiaryRemoved("a", "e")) { throw offline } }
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))

        model.remove(entry("e"))

        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertEquals(1, model.state.value.leftOut)
        assertTrue(model.state.value.offline)
    }

    // ── A product of one's own ───────────────────────────────────────────

    @Test
    fun `a product of one's own is written over the window, of the code looked for, and the search stays behind it`() {
        val model = model()
        model.openWindowNow()
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.search("5900512320359")

        model.window.writeOwnProduct("5900512320359")

        assertEquals("5900512320359", model.state.value.form?.writingProduct)

        model.window.closeOwnProduct()

        assertNull(model.state.value.form?.writingProduct)
        assertEquals("5900512320359", model.state.value.form?.search)
    }

    @Test
    fun `a correction of a product of the base takes its place over the window, keeping the amount typed`() {
        val model = model()
        model.openWindowNow()
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.pickProduct(milk)
        model.window.typeEntry(EntryField.PRODUCT_QUANTITY) { it.copy(quantity = "300") }

        model.window.correctProduct(milk)
        assertEquals("5900512320359", model.state.value.form?.writingProduct)
        assertEquals(milk, model.state.value.form?.correcting)

        val corrected = milk.copy(id = "c", calories = 64.0, source = ProductSource.OWN, correction = true)
        model.window.takeWrittenProduct(corrected)

        val form = model.state.value.form!!
        assertNull(form.writingProduct)
        assertNull(form.correcting)
        assertEquals(corrected, form.product)
        assertEquals("300", form.quantity)
    }

    @Test
    fun `an entry of a product of the base goes on to the reader's correction, or to the version of their own they wrote before`() {
        val entry = DiaryEntry("e", "snack", "product", "Mleko, Mlekovita", null, DiaryAmount(250.0, "ml", 250.0, "ml"), 150.0, null, false, ProductSource.OPEN_FOOD_FACTS, "5900512320359")
        val mine = milk.copy(id = "m", name = "Moje mleko", source = ProductSource.OWN, correction = true)
        coEvery { diary.product("5900512320359") } returns milk andThen mine
        coEvery { diary.toOwnProduct("e", any(), any(), any()) } returns DiaryWritten(entry.copy(productSource = ProductSource.OWN), null)
        val model = model()
        model.openEdit(entry)
        assertTrue(model.state.value.edit!!.correctable)

        // The base's product: its correction is written over the window, and the entry goes on to it.
        model.lookUpForCorrection()
        assertEquals(milk, model.state.value.edit?.found)
        model.moveEditToOwn(milk.copy(id = "c", source = ProductSource.OWN, correction = true))
        coVerify { diary.toOwnProduct("e", "c", null, null) }
        assertNull(model.state.value.edit)

        // A version of the reader's own is there already: the entry goes on to it.
        model.openEdit(entry)
        model.lookUpForCorrection()
        assertEquals(mine, model.state.value.edit?.found)
        model.moveEditToOwn(mine)
        coVerify { diary.toOwnProduct("e", "m", null, null) }
    }

    @Test
    fun `an entry of a product of one's own, or of a product without a code, offers no correction`() {
        val model = model()
        val own = DiaryEntry("e", "snack", "product", "Moje", null, DiaryAmount(100.0, "g", 100.0, "g"), 245.0, null, false, ProductSource.OWN, "5900512320359")
        val noCode = own.copy(productSource = ProductSource.OPEN_FOOD_FACTS, productCode = null)

        model.openEdit(own)
        assertFalse(model.state.value.edit!!.correctable)
        model.openEdit(noCode)
        assertFalse(model.state.value.edit!!.correctable)
    }

    @Test
    fun `what was written is picked, with a serving of its label to start from`() {
        val model = model()
        model.openWindowNow()
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.writeOwnProduct("")
        val written = Product("p", null, "Chleb", null, null, "g", null, 50.0, 245.0, null, null, null, null, null, null, null, false, false, ProductSource.OWN)

        model.window.takeWrittenProduct(written)

        val form = model.state.value.form!!
        assertNull(form.writingProduct)
        assertEquals(written, form.product)
        assertEquals("50", form.quantity)
    }

    // ── The plan's meals ────────────────────────────────────────────────────

    @Test
    fun `a meal marked eaten rebalances its day, says how with the way back, and the day is read anew`() {
        val change = ScaleChange("n", 1.0, 0.8)
        val answer = rebalanced(change)
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m"), meal("n", slot = "lunch")))
        coEvery { plans.setEaten("p", "m", true) } returns Submitted.Sent(answer)
        coEvery { plans.undo("p", answer.rebalance!!) } returns rebalanced()
        val model = model()

        model.setEaten(meal("m"))

        assertEquals(answer.rebalance, model.state.value.rebalance)
        assertEquals("p", model.state.value.rebalancedPlan)
        // The word on the balance is said of the day as it stands now.
        assertEquals(listOf("n"), model.state.value.rebalancedDay?.meals?.map { it.id })

        model.undoRebalance()

        coVerify { plans.undo("p", answer.rebalance!!) }
        // The way back says nothing of itself.
        assertNull(model.state.value.rebalance)
    }

    @Test
    fun `a meal marked eaten that moves nothing says nothing of it`() {
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")))
        coEvery { plans.setEaten("p", "m", true) } returns Submitted.Sent(rebalanced())
        val model = model()

        model.setEaten(meal("m"))

        assertNull(model.state.value.rebalance)
        assertNull(model.state.value.resizeLeft)
    }

    @Test
    fun `a meal marked eaten that moved no portion but a list or the freezer says so, until it is put away`() {
        val effects = PlanEffects(
            lists = listOf(EffectList("l", "p", "a", "2026-11-24", "2026-11-30", null)),
            thaw = emptyList(),
            freeze = listOf("2026-11-26"),
        )
        val shownDay = mockk<PlanDay> { every { date } returns today.toString() }
        val answer = Rebalanced(mockk<MealPlan> { every { id } returns "p"; every { days } returns listOf(shownDay) }, Rebalance("day", false, emptyList(), 0.0, 2000.0, 2000.0), null, effects = effects)
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")))
        coEvery { plans.setEaten("p", "m", true) } returns Submitted.Sent(answer)
        val model = model()

        model.setEaten(meal("m"))

        assertNull(model.state.value.rebalance)
        assertEquals(effects, model.state.value.effects)
        assertEquals("p", model.state.value.rebalancedPlan)
        assertSame(shownDay, model.state.value.rebalancedDay)

        model.dismissRebalance()

        assertNull(model.state.value.effects)
    }

    @Test
    fun `a meal marked eaten without a network shows so, waiting, the sum as the server had it`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")), eaten = 0.0)
        coEvery { plans.setEaten("p", "m", true) } coAnswers { diaryQueue.submit(QueuedChange.Eaten("p", "m", true)) { throw offline } }
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))

        model.setEaten(meal("m"))

        assertTrue(model.state.value.planMeals.single().eaten)
        assertTrue("m" in model.state.value.waitingMeals)
        assertEquals(0.0, model.state.value.day?.eaten?.calories)
        assertEquals(1, model.state.value.leftOut)
    }

    @Test
    fun `a meal of a day to come cannot have been eaten`() {
        val ahead = today.plusDays(1)
        coEvery { diary.day("a", ahead) } returns day(date = ahead, plan = plan(meal("m")))
        val model = model(date = ahead.toString())

        model.setEaten(meal("m"))

        coVerify(exactly = 0) { plans.setEaten(any(), any(), any()) }
    }

    @Test
    fun `a press to resize that moves something says how, one that moves nothing says what is left`() {
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m"), offTarget = "over"))
        val moved = rebalanced(ScaleChange("m", 1.0, 0.9))
        coEvery { plans.resizeDay("p", today.toString()) } returns moved
        val model = model()

        model.resize()

        assertEquals(moved.rebalance, model.state.value.rebalance)
        assertNull(model.state.value.resizeLeft)

        coEvery { plans.resizeDay("p", today.toString()) } returns rebalanced(left = 120.0)
        model.resize()

        assertNull(model.state.value.rebalance)
        assertEquals(120.0, model.state.value.resizeLeft)
    }

    @Test
    fun `a change of the plan that fails says why`() {
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m"), offTarget = "over"))
        coEvery { plans.resizeDay(any(), any()) } throws ApiException(409, "PLAN_CHANGED", "No.")
        val model = model()

        model.resize()

        assertEquals(DiaryViewModel.Failure.REBALANCE, model.state.value.failed?.first)
        assertFalse(model.state.value.changing)
    }

    // ── Copying a day ───────────────────────────────────────────────────────

    @Test
    fun `a day is copied from the one before by default, and says how many came, and the day shown is the one it left`() {
        val after = day(entries = listOf(entry("c")), eaten = 300.0)
        coEvery { diary.copy("a", today.minusDays(1), today) } returns DiaryCopied(1, after)
        val model = model()

        model.copy()

        assertEquals(DiaryViewModel.Copied(today.minusDays(1), 1), model.state.value.copied)
        assertEquals(listOf("c"), model.state.value.entries.map { it.id })
        assertFalse(model.state.value.copying)
    }

    @Test
    fun `what came here is not copied again by a second press, and another day may be`() {
        coEvery { diary.copy(any(), any(), any()) } returns DiaryCopied(1, day())
        val model = model()

        model.copy()
        model.copy()
        coVerify(exactly = 1) { diary.copy(any(), any(), any()) }

        model.chooseCopyFrom(today.minusDays(2))
        model.copy()
        coVerify(exactly = 1) { diary.copy("a", today.minusDays(2), today) }
    }

    @Test
    fun `a day that held nothing may be asked again, and a day is not copied into itself`() {
        coEvery { diary.copy(any(), any(), any()) } returns DiaryCopied(0, day())
        val model = model()

        model.copy()
        model.copy()
        coVerify(exactly = 2) { diary.copy(any(), any(), any()) }

        model.chooseCopyFrom(today)
        model.copy()
        coVerify(exactly = 2) { diary.copy(any(), any(), any()) }
    }

    @Test
    fun `a copy that fails says why`() {
        coEvery { diary.copy(any(), any(), any()) } throws ApiException(409, "DIARY_DAY_FULL", "No.")
        val model = model()

        model.copy()

        assertEquals(DiaryViewModel.Failure.COPY, model.state.value.failed?.first)
        assertNull(model.state.value.copied)
    }

    @Test
    fun `a copy answered once another day is shown leaves that day as it was read, and says nothing under it`() {
        val answer = CompletableDeferred<DiaryCopied>()
        coEvery { diary.copy("a", today.minusDays(1), today) } coAnswers { answer.await() }
        val model = model()
        model.openCopy()
        model.copy()
        model.closeCopy()

        model.pickDay(today.minusDays(3))
        answer.complete(DiaryCopied(1, day(entries = listOf(entry("c")), eaten = 300.0), rebalanced(ScaleChange("m", 1.0, 0.8))))

        assertEquals(today.minusDays(3).toString(), model.state.value.day?.date)
        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertNull(model.state.value.copied)
        assertNull(model.state.value.rebalance)
        assertFalse(model.state.value.copying)
    }

    @Test
    fun `how a meal marked eaten sized its day is said on that day, and not over a day or a profile gone to before the answer`() {
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")))
        val asked = List(3) { CompletableDeferred<Submitted<Rebalanced>>() }
        val answers = asked.toMutableList()
        coEvery { plans.setEaten("p", "m", true) } coAnswers { answers.removeAt(0).await() }
        val sized = Submitted.Sent(rebalanced(ScaleChange("x", 1.0, 1.1)))
        val model = model()

        model.setEaten(meal("m"))
        model.pickDay(today.minusDays(1))
        asked[0].complete(sized)
        assertNull(model.state.value.rebalance)
        assertFalse(model.state.value.changing)

        model.pickDay(today)
        model.setEaten(meal("m"))
        model.pickProfile("b")
        asked[1].complete(sized)
        assertNull(model.state.value.rebalance)

        model.pickProfile("a")
        model.setEaten(meal("m"))
        asked[2].complete(sized)
        assertEquals(sized.answer.rebalance, model.state.value.rebalance)
    }

    @Test
    fun `an entry written once its window was put away leaves the next window as it is, and one refused then is said on the page`() {
        val asked = List(2) { CompletableDeferred<Submitted<DiaryWritten>>() }
        val answers = asked.toMutableList()
        coEvery { diary.add("a", today, any()) } coAnswers { answers.removeAt(0).await() }
        val model = model()

        model.openWindow("lunch")
        model.typeOwnMeal("Soup")
        model.addEntry()
        model.closeWindow()
        model.openWindow("dinner")
        model.typeOwnMeal("Cake")
        asked[0].complete(Submitted.Sent(DiaryWritten(entry("e"), null)))

        assertEquals("Cake", model.state.value.form?.name)
        assertFalse(model.state.value.sending)

        model.addEntry()
        model.closeWindow()
        model.openWindow("snack")
        asked[1].completeExceptionally(ApiException(409, "DIARY_DAY_FULL", "No."))

        assertNull(model.state.value.windowError)
        assertEquals("snack", model.state.value.form?.slot)
        assertEquals(DiaryViewModel.Failure.ADD, model.state.value.failed?.first)
        assertEquals("DIARY_DAY_FULL", (model.state.value.failed?.second as ApiException).code)
    }

    @Test
    fun `a product looked up for an entry whose window was put away does not come into the window of the next`() {
        val milkDrunk = DiaryEntry("e", "snack", "product", "Mleko, Mlekovita", null, DiaryAmount(250.0, "ml", 250.0, "ml"), 150.0, null, false, ProductSource.OPEN_FOOD_FACTS, "5900512320359")
        val found = CompletableDeferred<Product>()
        coEvery { diary.product("5900512320359") } coAnswers { found.await() }
        val model = model()
        model.openEdit(milkDrunk)
        model.lookUpForCorrection()
        model.closeWindow()

        model.openEdit(milkDrunk.copy(id = "f", name = "Kefir", productCode = "5901234123457"))
        found.complete(milk)

        assertEquals("f", model.state.value.edit?.entry?.id)
        assertNull(model.state.value.edit?.found)
        assertFalse(model.state.value.edit!!.looking)
    }

    @Test
    fun `a profile's changes that wait are shown over its own diary alone`() {
        val diaryQueue = changeQueue()
        val model = DiaryViewModel(SavedStateHandle(mapOf("profileId" to "b")), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))

        runBlocking { diaryQueue.submit(QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Ala's", calories = 1.0, key = "k")) { throw offline } }

        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertEquals(0, model.state.value.leftOut)
    }

    @Test
    fun `a code is asked about on somebody's word, never while it is typed`() {
        coEvery { diary.product("5900512320359") } returns milk
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)

        model.window.search("59005123")
        main.scheduler.advanceTimeBy(5_000)
        coVerify(exactly = 0) { diary.product(any()) }
        coVerify(exactly = 0) { diary.products(any()) }

        model.window.search("5900512320359")
        model.window.checkCode()
        assertEquals(milk, model.state.value.form?.product)
        assertEquals("250", model.state.value.form?.quantity)
        assertEquals("", model.state.value.form?.search)
    }

    @Test
    fun `a mistyped code is said to be one, and nobody is asked`() {
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.search("5900512320358")
        model.window.checkCode()

        assertTrue(model.state.value.form!!.codeBad)
        coVerify(exactly = 0) { diary.product(any()) }

        // Going on typing takes the words back.
        model.window.search("590051232035")
        assertFalse(model.state.value.form!!.codeBad)
    }

    @Test
    fun `a code the camera read is asked about at once`() {
        coEvery { diary.product("5900512320359") } returns milk
        val model = model()
        model.window.openScanner()
        assertTrue(model.state.value.scanning)
        assertEquals(EntryKind.PRODUCT, model.state.value.form?.kind)

        model.window.scanned("5900512320359")

        assertFalse(model.state.value.scanning)
        assertEquals(milk, model.state.value.form?.product)
    }

    @Test
    fun `a refusal of a code stays in the window, with the way on`() {
        val unknown = ApiException(404, "PRODUCT_NOT_FOUND", "No.")
        coEvery { diary.product(any()) } throws unknown
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.search("5900512320359")
        model.window.checkCode()

        assertEquals(unknown, model.state.value.form?.codeFailed)
        assertNull(model.state.value.form?.product)

        model.window.asOwnMeal(null)
        assertEquals(EntryKind.MEAL, model.state.value.form?.kind)
        assertNull(model.state.value.form?.codeFailed)
    }

    @Test
    fun `words are looked for among what the instance holds, once a search can find them`() {
        coEvery { diary.products("mleko") } returns listOf(milk)
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)

        model.window.search("ml")
        main.scheduler.advanceTimeBy(5_000)
        coVerify(exactly = 0) { diary.products(any()) }

        model.window.search("mleko")
        main.scheduler.advanceTimeBy(5_000)
        assertEquals(listOf(milk), model.state.value.form?.products)
        model.window.pickProduct(milk)
        assertEquals(milk, model.state.value.form?.product)
        assertEquals("250", model.state.value.form?.quantity)
    }

    @Test
    fun `a product without figures leads to a meal of its name`() {
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.pickProduct(milk.copy(calories = null, servingAmount = null))
        assertEquals("", model.state.value.form?.quantity)

        model.window.asOwnMeal("Mleko")
        assertEquals(EntryKind.MEAL, model.state.value.form?.kind)
        assertEquals("Mleko", model.state.value.form?.name)
    }

    @Test
    fun `no amount goes along to another kind, and a product comes back as it started`() {
        val model = model()
        model.openWindow("snack")
        model.window.chooseKind(EntryKind.PRODUCT)
        model.window.pickProduct(milk)
        model.window.chooseKind(EntryKind.INGREDIENT)
        assertEquals("", model.state.value.form?.quantity)
        model.window.chooseKind(EntryKind.PRODUCT)
        assertEquals("250", model.state.value.form?.quantity)
    }

    @Test
    fun `the diary's own scan opens the window at its meal, with the camera over it, on a product`() {
        coEvery { diary.day(any(), LocalDate.parse("2026-10-20")) } returns day(date = LocalDate.parse("2026-10-20"), entries = listOf(entry("e", slot = "snack")))
        val model = model(date = "2026-10-20")

        model.scanNow()
        assertTrue(model.state.value.scanning)
        assertEquals(EntryKind.PRODUCT, model.state.value.form?.kind)
        assertEquals("snack", model.state.value.form?.slot)
        model.window.closeScanner()
        assertFalse(model.state.value.scanning)
        assertEquals(EntryKind.PRODUCT, model.state.value.form?.kind)
    }

    @Test
    fun `the way from the dashboard opens the camera over the window`() {
        val model = DiaryViewModel(
            SavedStateHandle(mapOf("adding" to true, "scanning" to true)),
            diary,
            users,
            plans,
            recipes,
            queue,
            server,
            application,
            mockk(relaxed = true),
        )
        assertTrue(model.state.value.scanning)
        assertEquals(EntryKind.PRODUCT, model.state.value.form?.kind)
        model.window.closeScanner()
        assertFalse(model.state.value.scanning)
        assertEquals(EntryKind.PRODUCT, model.state.value.form?.kind)
    }

    // ── An entry taken out, held to be taken back ───────────────────────

    @Test
    fun `an entry taken out is gone at once and sent once the moments to take it back are over`() {
        coEvery { diary.remove("a", "e") } returns Submitted.Sent(Unit)
        val model = model()

        model.remove(entry("e"), after = 6_000)

        assertEquals("e", model.removedLater.value?.entry?.id)
        coVerify(exactly = 0) { diary.remove(any(), any()) }
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()
        coVerify(exactly = 1) { diary.remove("a", "e") }
        assertNull(model.removedLater.value)
    }

    @Test
    fun `an entry taken out and taken back is never sent`() {
        val model = model()

        model.remove(entry("e"), after = 6_000)
        model.keepRemoved()
        main.scheduler.advanceTimeBy(12_000)
        main.scheduler.runCurrent()

        assertNull(model.removedLater.value)
        coVerify(exactly = 0) { diary.remove(any(), any()) }
    }

    @Test
    fun `an entry still held when the screen is closed is sent all the same`() {
        coEvery { diary.remove("a", "e") } returns Submitted.Sent(Unit)
        val model = model()

        model.remove(entry("e"), after = 6_000)
        model.javaClass.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(model)
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { diary.remove("a", "e") }
    }

    @Test
    fun `an entry that waits to be written leaves the queue at once, with nothing held to take back`() {
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } throws offline
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        runBlocking { diaryQueue.submit(QueuedChange.DiaryAdded("a", today.toString(), "dinner", "Soup", calories = 300.0, key = "k")) { throw offline } }

        model.remove(model.state.value.entries.single(), after = 6_000)

        // Held, it could be sent meanwhile, once the network is back, and stay after its removal.
        assertNull(model.removedLater.value)
        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertFalse(runBlocking { diaryQueue.anyWaiting() })
    }

    @Test
    fun `entries taken out one after another while the first is answered are all sent, in turn`() {
        val answer = CompletableDeferred<Unit>()
        coEvery { diary.remove("a", any()) } coAnswers { answer.await(); Submitted.Sent(Unit) }
        val model = model()

        listOf("e1", "e2", "e3", "e4").forEach { model.remove(entry(it), after = 6_000) }
        coVerify(exactly = 1) { diary.remove("a", "e1") }
        coVerify(exactly = 0) { diary.remove("a", "e2") }
        answer.complete(Unit)
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        listOf("e1", "e2", "e3", "e4").forEach { coVerify(exactly = 1) { diary.remove("a", it) } }
    }

    @Test
    fun `an entry sent stays out of sight until the server has its removal, and is not shown again before the day is read`() {
        val answer = CompletableDeferred<Unit>()
        val readAgain = CompletableDeferred<Unit>()
        var reads = 0
        coEvery { diary.day("a", today) } coAnswers {
            if (++reads > 1) readAgain.await()
            day(entries = if (answer.isCompleted) emptyList() else listOf(entry("e")))
        }
        coEvery { diary.remove("a", "e") } coAnswers { answer.await(); Submitted.Sent(Unit) }
        val model = model()

        model.remove(entry("e"), after = 6_000)
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        // The moments to take it back are over, and the server has not answered yet.
        assertNull(model.removedLater.value)
        assertTrue("e" in model.hidden.value)
        answer.complete(Unit)
        assertTrue(model.hidden.value.isEmpty())
        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        readAgain.complete(Unit)
        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
    }

    @Test
    fun `an entry goes from the diary of the profile it was taken out of, whichever is chosen when it is sent`() {
        coEvery { diary.remove("a", "e") } returns Submitted.Sent(Unit)
        val model = model()

        model.remove(entry("e"), after = 6_000)
        model.pickProfile("b")
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { diary.remove("a", "e") }
        coVerify(exactly = 0) { diary.remove("b", any()) }
    }

    @Test
    fun `an entry taken out without a network stays out of sight until the changes waiting say so`() {
        val held = HeldChanges()
        val diaryQueue = changeQueue(held)
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("e")))
        coEvery { diary.remove("a", "e") } coAnswers { diaryQueue.submit(QueuedChange.DiaryRemoved("a", "e")) { throw offline } }
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, mockk(relaxed = true))
        held.open.value = false

        model.remove(entry("e"), after = 6_000)
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        // Kept to be sent, and the queue has not said it waits yet: the day still holds it, and it is not shown.
        assertTrue(model.state.value.entries.any { it.id == "e" })
        assertTrue("e" in model.hidden.value)
        held.open.value = true
        assertEquals(emptyList<DiaryEntry>(), model.state.value.entries)
        assertTrue(model.hidden.value.isEmpty())
    }

    // ── What eating takes off the pantry ────────────────────────────────

    private val oats = EatenFood("oats", "Rolled oats", ShownAmount(60.0, "g"), ShownAmount(500.0, "g"), ShownAmount(60.0, "g"))

    @Test
    fun `a recipe written asks, once the server has it, what eating it takes off the pantry, takes it only when told to, and reads the day again`() {
        val pantry = mockk<PantryRepository>()
        coEvery { pantry.eaten(EatenOf.Entry("new")) } returns EatenPantry("Ala", listOf(oats), emptyList())
        coEvery { pantry.takeEaten(EatenOf.Entry("new")) } just runs
        coEvery { diary.add(any(), any(), any()) } returns Submitted.Sent(DiaryWritten(entry("new"), null))
        val model = model(pantry = pantry)
        model.openWindow("dinner")
        model.typeOwnMeal()

        model.addEntry()

        assertEquals(PantryQuestion.TAKE, model.pantryWindow.value!!.question)
        assertEquals(listOf(oats), model.pantryWindow.value!!.let { it.foods(it.pantries.single()) })
        coVerify(exactly = 0) { pantry.takeEaten(any()) }
        coEvery { diary.day("a", today) } returns day(entries = listOf(entry("new").copy(takenFromPantry = true)))
        assertFalse(model.state.value.entries.any { it.takenFromPantry })

        model.confirmPantry()

        coVerify(exactly = 1) { pantry.takeEaten(EatenOf.Entry("new")) }
        assertNull(model.pantryWindow.value)
        assertTrue(model.state.value.entries.single().takenFromPantry)
    }

    @Test
    fun `an ingredient written asks of the pantry as a recipe does, and a meal of one's own or a product asks nothing`() {
        val pantry = mockk<PantryRepository>()
        coEvery { pantry.eaten(any()) } returns EatenPantry("Ala", emptyList(), emptyList())
        val model = model(pantry = pantry)

        for (kind in listOf("ingredient", "meal", "product")) {
            coEvery { diary.add(any(), any(), any()) } returns Submitted.Sent(DiaryWritten(entry(kind).copy(kind = kind), null))
            model.openWindow("dinner")
            model.typeOwnMeal()
            model.addEntry()
        }

        coVerify(exactly = 1) { pantry.eaten(EatenOf.Entry("ingredient")) }
        coVerify(exactly = 1) { pantry.eaten(any()) }
        // Nothing to take: no window.
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `a meal of the plan marked eaten asks what it takes off the pantry, and its mark taken back what to give back`() {
        val pantry = mockk<PantryRepository>()
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")))
        coEvery { plans.setEaten("p", "m", any()) } returns Submitted.Sent(rebalanced())
        coEvery { pantry.eaten(EatenOf.Meal("p", "m")) } returns EatenPantry("Ala", listOf(oats), emptyList())
        val model = model(pantry = pantry)

        model.setEaten(meal("m"))

        assertEquals(PantryQuestion.TAKE, model.pantryWindow.value!!.question)
        model.closePantry()
        coEvery { pantry.eaten(EatenOf.Meal("p", "m")) } returns EatenPantry("Ala", emptyList(), listOf(oats))

        model.setEaten(meal("m", eaten = true))

        assertEquals(PantryQuestion.GIVE_BACK, model.pantryWindow.value!!.question)
        coVerify(exactly = 0) { pantry.takeEaten(any()) }
        coVerify(exactly = 0) { pantry.giveBackEaten(any()) }
    }

    @Test
    fun `a mark kept to be sent asks nothing of the pantry`() {
        val pantry = mockk<PantryRepository>(relaxed = true)
        val diaryQueue = changeQueue()
        coEvery { diary.day("a", today) } returns day(plan = plan(meal("m")))
        coEvery { plans.setEaten("p", "m", true) } coAnswers { diaryQueue.submit(QueuedChange.Eaten("p", "m", true)) { throw offline } }
        val model = DiaryViewModel(SavedStateHandle(), diary, users, plans, recipes, diaryQueue, server, application, pantry)

        model.setEaten(meal("m"))

        assertTrue("m" in model.state.value.waitingMeals)
        coVerify(exactly = 0) { pantry.eaten(any()) }
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `an entry that took food off the pantry asks before it goes, gives the food back first, and stays where the window is put away`() {
        val pantry = mockk<PantryRepository>()
        val taken = entry("e").copy(takenFromPantry = true)
        val done = mutableListOf<String>()
        coEvery { pantry.eaten(EatenOf.Entry("e")) } returns EatenPantry("Ala", emptyList(), listOf(oats))
        coEvery { pantry.giveBackEaten(EatenOf.Entry("e")) } answers { done += "given back" }
        coEvery { diary.day("a", today) } returns day(entries = listOf(taken))
        coEvery { diary.remove("a", "e") } answers {
            done += "removed"
            Submitted.Sent(Unit)
        }
        val model = model(pantry = pantry)

        model.remove(taken)
        main.scheduler.runCurrent()

        // Nothing goes before it is answered; put away, the entry stays.
        assertEquals(PantryQuestion.REMOVE, model.pantryWindow.value!!.question)
        assertEquals(listOf(oats), model.pantryWindow.value!!.let { it.foods(it.pantries.single()) })
        model.closePantry()
        main.scheduler.runCurrent()
        assertTrue(done.isEmpty())
        assertTrue(model.state.value.entries.any { it.id == "e" })

        model.remove(taken)
        model.confirmPantry()
        main.scheduler.runCurrent()

        assertEquals(listOf("given back", "removed"), done)
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `removed without giving back, the entry goes and what it took stays off the pantry`() {
        val pantry = mockk<PantryRepository>()
        val taken = entry("e").copy(takenFromPantry = true)
        coEvery { pantry.eaten(EatenOf.Entry("e")) } returns EatenPantry("Ala", emptyList(), listOf(oats))
        coEvery { pantry.giveBackEaten(any()) } just runs
        coEvery { diary.remove("a", "e") } returns Submitted.Sent(Unit)
        val model = model(pantry = pantry)

        model.remove(taken)
        model.removeWithoutGivingBack()
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { diary.remove("a", "e") }
        coVerify(exactly = 0) { pantry.giveBackEaten(any()) }
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `an entry that took nothing off the pantry goes without asking it`() {
        val pantry = mockk<PantryRepository>(relaxed = true)
        coEvery { diary.remove("a", "e") } returns Submitted.Sent(Unit)
        val model = model(pantry = pantry)

        model.remove(entry("e"))
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { diary.remove("a", "e") }
        coVerify(exactly = 0) { pantry.eaten(any()) }
    }
}
