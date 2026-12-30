// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import net.whiteravens.dietapp.data.remote.SetCookApartRequest
import net.whiteravens.dietapp.data.remote.MealCountMovedDto
import net.whiteravens.dietapp.data.remote.TakeMealCountRequest
import net.whiteravens.dietapp.domain.MealCountMoved
import net.whiteravens.dietapp.data.remote.EvenWeekRequestDto
import net.whiteravens.dietapp.data.remote.OfferedToppingDto
import net.whiteravens.dietapp.data.remote.RetargetRequestDto
import net.whiteravens.dietapp.data.remote.TargetMovedDto
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.TargetMoved
import net.whiteravens.dietapp.data.remote.PlanWeekDto
import net.whiteravens.dietapp.domain.PlanWeek
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.DayDiary
import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import kotlinx.coroutines.flow.MutableStateFlow
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.remote.PublicConfigDto
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.local.CacheDao
import net.whiteravens.dietapp.data.local.CachedMealPlan
import net.whiteravens.dietapp.data.local.CachedPlanList
import net.whiteravens.dietapp.data.local.CachedShoppingList
import net.whiteravens.dietapp.data.local.PlansAtHand
import net.whiteravens.dietapp.data.remote.AiGenerationMetaDto
import net.whiteravens.dietapp.data.remote.AiMealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.ApplyFavoriteSetRequest
import net.whiteravens.dietapp.data.remote.ApplyMealSwapRequest
import net.whiteravens.dietapp.data.remote.DietApiService
import net.whiteravens.dietapp.data.remote.MealPlanDto
import net.whiteravens.dietapp.data.remote.MealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.ModelApiService
import net.whiteravens.dietapp.data.remote.NutritionDto
import net.whiteravens.dietapp.domain.CustomMeal
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.data.remote.PackTallyDto
import net.whiteravens.dietapp.data.remote.PacksBeforeAfterDto
import net.whiteravens.dietapp.data.remote.RebalanceChangeDto
import net.whiteravens.dietapp.data.remote.RebalanceRequest
import net.whiteravens.dietapp.data.remote.RebalanceResultDto
import net.whiteravens.dietapp.data.remote.RebalanceSummaryDto
import net.whiteravens.dietapp.data.remote.RecipeRefDto
import net.whiteravens.dietapp.data.remote.RegenerateRequest
import net.whiteravens.dietapp.data.remote.EffectListDto
import net.whiteravens.dietapp.data.remote.GenerationReportDto
import net.whiteravens.dietapp.data.remote.PlanChangeEffectsDto
import net.whiteravens.dietapp.data.remote.SingleCandidateDto
import net.whiteravens.dietapp.domain.MealPlace
import net.whiteravens.dietapp.data.remote.RestoreScaleDto
import net.whiteravens.dietapp.data.remote.UndoSwapRequest
import net.whiteravens.dietapp.data.remote.SetMealEatenRequest
import net.whiteravens.dietapp.data.remote.SwapOfferRequest
import net.whiteravens.dietapp.data.remote.UseUpSuggestionDto
import net.whiteravens.dietapp.data.remote.UseUpSuggestionsDto
import net.whiteravens.dietapp.data.remote.UseUpTakeDto
import net.whiteravens.dietapp.data.remote.WeighRequest
import net.whiteravens.dietapp.data.repository.FavoriteRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.Reroll
import net.whiteravens.dietapp.domain.ScaleChange
import net.whiteravens.dietapp.domain.SessionUser
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.testing.HeldChanges
import net.whiteravens.dietapp.testing.changeQueue
import net.whiteravens.dietapp.testing.fixture
import net.whiteravens.dietapp.testing.speaking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate
import net.whiteravens.dietapp.data.remote.AddCustomMealRequest
import net.whiteravens.dietapp.data.remote.CustomMealOfDto
import net.whiteravens.dietapp.domain.OtherPortion
import net.whiteravens.dietapp.domain.SharedMeal
import net.whiteravens.dietapp.data.remote.LeftoverOfferDto
import net.whiteravens.dietapp.data.remote.LeftoverPlaceDto
import net.whiteravens.dietapp.data.remote.LeftoverPortionDto
import net.whiteravens.dietapp.data.remote.PutLeftoverRequest
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.remote.DisplayAmountDto
import net.whiteravens.dietapp.data.remote.BorrowedFromPantryDto
import net.whiteravens.dietapp.data.remote.EatenFromPantryDto
import net.whiteravens.dietapp.data.remote.EatenPantryDto
import net.whiteravens.dietapp.data.remote.OtherPortionDto
import net.whiteravens.dietapp.data.remote.SharedMealOfDto
import net.whiteravens.dietapp.domain.Borrowed
import net.whiteravens.dietapp.domain.EatenFood
import net.whiteravens.dietapp.domain.ShownAmount
import net.whiteravens.dietapp.ui.common.PantryQuestion
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.ui.screens.diary.EntryField
import net.whiteravens.dietapp.ui.screens.diary.EntryKind
import org.junit.Assert.assertSame
import net.whiteravens.dietapp.data.remote.ChangeUndoDto
import net.whiteravens.dietapp.data.remote.HoldPortionRequest
import net.whiteravens.dietapp.data.remote.UndoChangeRequest
import net.whiteravens.dietapp.domain.ChangeUndo

/**
 * A meal swapped on the plan's screen, the way the web application swaps one: a recipe is offered,
 * another can be asked for, and the swap is written only when the offer is taken, with the plan's
 * revision the offer was made from. The answers are what a running backend answered.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanDetailViewModelTest {
    private val json = AppModule.json()
    private val plan = json.decodeFromString<MealPlanDto>(fixture("meal-plan"))
    private val preview = json.decodeFromString<MealSwapPreviewDto>(fixture("meal-plan-swap-preview"))
    private val swapped = json.decodeFromString<RebalanceResultDto>(fixture("meal-plan-swap-apply"))
    private val meal = plan.days.first().meals.first { it.recipe != null }

    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    /** A cache that keeps nothing. */
    private object NoCache : CacheDao {
        override suspend fun upsertPlanList(list: CachedPlanList) = Unit
        override suspend fun planList(profileId: String): CachedPlanList? = null
        override suspend fun deletePlanList(profileId: String) = Unit
        override suspend fun upsertMealPlan(plan: CachedMealPlan) = Unit
        override suspend fun mealPlan(id: String): CachedMealPlan? = null
        override suspend fun deleteMealPlan(id: String) = Unit
        override suspend fun upsertShoppingList(list: CachedShoppingList) = Unit
        override suspend fun shoppingList(id: String): CachedShoppingList? = null
        override suspend fun shoppingListsForPlan(planId: String) = emptyList<CachedShoppingList>()
        override suspend fun deleteShoppingList(id: String) = Unit
    }

    private val liked = listOf(
        MarkedRecipe("oats", "Oats", listOf("breakfast"), "favorite", emptyList()),
        MarkedRecipe("liver", "Liver", listOf("lunch"), "avoid", emptyList()),
    )
    private val favorites = mockk<FavoriteRepository>().also { coEvery { it.marked(plan.profileId) } returns liked }
    private val users = mockk<UserRepository>().also {
        coEvery { it.me() } returns account("admin")
        every { it.aiModeChanges } returns emptyFlow()
    }

    private fun account(aiMode: String) = SessionUser("u", "ala@example.test", "Ala", true, "en", aiMode = aiMode)

    /** The instance as a running backend describes it (`config.json`): the order in which a plan's limits give way. */
    private val server = mockk<ServerRepository>().also {
        val relaxations = json.decodeFromString<PublicConfigDto>(fixture("config")).plans.relaxations
        every { it.rules } returns MutableStateFlow(InstanceRules(maxProfiles = 2, catalogueSupply = emptyMap(), relaxations = relaxations))
    }

    private fun model(
        api: DietApiService,
        at: Map<String, String> = mapOf("planId" to plan.id),
        asking: ModelApiService = mockk(),
        cache: CacheDao = NoCache,
        queue: ChangeQueue = changeQueue(),
        // The screen's saved state, as Android gives it back to a screen it ended the app under.
        kept: SavedStateHandle? = null,
        recipes: RecipeRepository = mockk(relaxed = true),
        pantry: PantryRepository = mockk(relaxed = true),
        // What the app has read of its plans since it was started: nothing, unless a journey says so.
        atHand: PlansAtHand = PlansAtHand(),
    ) = PlanDetailViewModel(
        kept ?: SavedStateHandle(at),
        MealPlanRepository(api, asking, cache, json, queue, Dispatchers.Unconfined, mockk(relaxed = true), atHand),
        favorites,
        users,
        server,
        queue,
        mockk(relaxed = true),
        mockk(relaxed = true),
        recipes,
        pantry,
    )

    private fun refused(status: Int, code: String, details: String? = null) = HttpException(
        Response.error<Any>(
            status,
            """{"statusCode":$status,"error":"$code","message":"Refused."${details?.let { ",\"details\":$it" }.orEmpty()}}""".toResponseBody("application/json".toMediaType()),
        ),
    )

    @Test
    fun `a swap is offered, another is asked for without the first, and the one taken is written with its revision`() {
        val api = mockk<DietApiService>()
        val offers = mutableListOf<SwapOfferRequest>()
        val taken = slot<ApplyMealSwapRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(capture(offers)) } returns preview
        coEvery { api.swapMeal(capture(taken)) } returns swapped
        val model = model(api)

        model.offerSwap(meal.id)
        model.anotherOffer()
        val offer = model.state.value.offer
        assertNotNull(offer)
        model.takeOffer()

        assertEquals(listOf(emptyList(), listOf(preview.recipe.id)), offers.map { it.skip })
        assertEquals(meal.id, taken.captured.plannedMealId)
        assertEquals(offer!!.recipeId, taken.captured.recipeId)
        assertEquals(preview.revision, taken.captured.revision)
        assertNull(model.state.value.offer)
        assertEquals(swapped.plan.id, model.state.value.plan?.id)
    }

    @Test
    fun `a swap refused because the plan changed meanwhile loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer()

        assertNull(model.state.value.offer)
        assertEquals("PLAN_CHANGED", (model.state.value.error as ApiException).code)
        coVerify(exactly = 2) { api.mealPlan(plan.id) }
    }

    @Test
    fun `a plan the API says is not there leaves the screen, the copy shown before the answer with it`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } throws HttpException(
            Response.error<Any>(404, fixture("meal-plan-of-another-account").toResponseBody("application/json".toMediaType())),
        )
        val dropped = mutableListOf<String>()
        val kept = object : CacheDao by NoCache {
            override suspend fun mealPlan(id: String) = CachedMealPlan(plan.id, plan.profileId, json.encodeToString(plan), 1L).takeIf { id == plan.id }
            override suspend fun deleteMealPlan(id: String) {
                dropped += id
            }
        }

        val model = model(api, cache = kept)

        assertNull(model.state.value.plan)
        assertEquals("PLAN_NOT_FOUND", (model.state.value.error as ApiException).code)
        assertFalse(model.state.value.offline)
        assertEquals(listOf(plan.id), dropped)
    }

    @Test
    fun `a plan whose server cannot be reached stays as its copy shows it, and changes wait`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } throws IOException("no network")
        val kept = object : CacheDao by NoCache {
            override suspend fun mealPlan(id: String) = CachedMealPlan(plan.id, plan.profileId, json.encodeToString(plan), 1L).takeIf { id == plan.id }
        }

        val model = model(api, cache = kept)

        assertEquals(plan.id, model.state.value.plan?.id)
        assertTrue(model.state.value.offline)
        assertNull(model.state.value.error)
        // The copy says when it was read: the time of its row.
        assertEquals(1L, model.state.value.readAt)
    }

    @Test
    fun `a plan at hand is on the screen from its first moment, at its day, as old as it is and with the changes waiting over it`() {
        val day = plan.days[1]
        val meal = day.meals.first { it.recipe != null && it.eatenAt == null }
        val atHand = PlansAtHand().apply { take(plan.toDomain(syncedAt = 7L)) }
        // Neither the phone nor the server answers anything, and what the queue holds only another screen was told.
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } coAnswers { awaitCancellation() }
        val copy = object : CacheDao by NoCache {
            override suspend fun mealPlan(id: String): CachedMealPlan? = awaitCancellation()
        }
        val changes = HeldChanges()
        val queue = changeQueue(changes)
        runBlocking {
            queue.submit(QueuedChange.Eaten(plan.id, meal.id, eaten = true)) { throw IOException("no network") }
            queue.submit(QueuedChange.Eaten("another", "of-another", eaten = true)) { throw IOException("no network") }
            queue.waiting.first()
        }
        changes.open.value = false

        val state = model(api, mapOf("planId" to plan.id, "day" to day.date), cache = copy, queue = queue, atHand = atHand).state.value

        assertFalse(state.loading)
        assertEquals(1, state.selectedDay)
        assertEquals(7L, state.readAt)
        assertEquals(setOf(meal.id), state.waitingMeals)
        assertEquals(plan.toDomain(syncedAt = 7L), state.plan)
        assertTrue(state.shown!!.days[1].meals.single { it.id == meal.id }.eaten)
    }

    @Test
    fun `a meal eaten before the server first says what the plan is keeps its plan from the older answer`() {
        val api = mockk<DietApiService>()
        val answer = CompletableDeferred<Unit>()
        coEvery { api.mealPlan(plan.id) } coAnswers {
            answer.await()
            plan
        }
        coEvery { api.setMealEaten(plan.id, meal.id, SetMealEatenRequest(true)) } returns swapped
        val model = model(api, atHand = PlansAtHand().apply { take(plan.toDomain()) })

        model.setEaten(meal.id, true)
        val eaten = model.state.value.plan
        assertEquals(swapped.plan.revision, eaten?.revision)
        assertNotEquals(plan.revision, eaten?.revision)
        answer.complete(Unit)

        assertSame(eaten, model.state.value.plan)
        assertFalse(model.state.value.loading)
    }

    @Test
    fun `pulled down, the plan is read again, and a meal eaten meanwhile keeps its plan from the older answer`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(plan.id, meal.id, SetMealEatenRequest(true)) } returns swapped
        val model = model(api)
        val answer = CompletableDeferred<Unit>()
        coEvery { api.mealPlan(plan.id) } coAnswers {
            answer.await()
            plan
        }

        model.pull()
        assertTrue(model.state.value.pulled)
        model.setEaten(meal.id, true)
        answer.complete(Unit)

        val eatenPlan = swapped.plan.toDomain()
        assertNotEquals(plan.toDomain(), eatenPlan)
        assertEquals(eatenPlan, model.state.value.plan)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `read again in another language while the first read is on its way, the plan stays as the later answer names it, whichever comes first`() {
        val renamed = plan.copy(days = plan.days.map { day -> day.copy(meals = day.meals.map { it.copy(recipe = it.recipe?.copy(title = "Owsianka")) }) })
        for (inTheirOrder in listOf(true, false)) {
            val api = mockk<DietApiService>()
            val (first, later) = CompletableDeferred<MealPlanDto>() to CompletableDeferred<MealPlanDto>()
            val asked = ArrayDeque(listOf(first, later))
            coEvery { api.mealPlan(plan.id) } coAnswers { asked.removeFirst().await() }
            val model = speaking("en") { model(api, atHand = PlansAtHand().apply { take(plan.toDomain()) }) }
            speaking("pl") { model.shownAgain(cameToTheFront = true) }
            coVerify(exactly = 2) { api.mealPlan(plan.id) }

            val answers = listOf({ first.complete(plan) }, { later.complete(renamed) })
            (if (inTheirOrder) answers else answers.asReversed()).forEach { it() }

            assertEquals(renamed.toDomain(), model.state.value.plan)
        }
    }

    @Test
    fun `shown again after another screen, the plan is read again, and one that cannot be reached stays with changes waiting`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val model = model(api)

        coEvery { api.mealPlan(plan.id) } throws IOException("no network")
        model.shownAgain(cameToTheFront = false)

        assertEquals(plan.id, model.state.value.plan?.id)
        assertTrue(model.state.value.offline)
        coVerify(exactly = 2) { api.mealPlan(plan.id) }
    }

    @Test
    fun `a plan opens at the day it was opened at, else at today where it holds today, else at its first`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days[3]

        val atDay = model(api, mapOf("planId" to plan.id, "day" to day.date))
        val fromList = model(api)

        assertEquals(3, atDay.state.value.selectedDay)
        // The fixture's days are long gone: the plan does not hold today.
        assertEquals(0, fromList.state.value.selectedDay)

        // A plan under way, today its third day, opens there from the list.
        val today = LocalDate.now()
        val running = plan.copy(id = "running", days = plan.days.mapIndexed { index, one -> one.copy(date = today.plusDays(index - 2L).toString()) })
        coEvery { api.mealPlan("running") } returns running
        assertEquals(2, model(api, mapOf("planId" to "running")).state.value.selectedDay)
    }

    /** A day balanced around a meal: one meal scaled down, and the day still over its target. */
    private val scaled = RebalanceSummaryDto(
        scope = "day",
        feasibility = "best-effort",
        changes = listOf(RebalanceChangeDto(meal.id, before = 1.0, after = 0.8)),
        unabsorbedKcal = 0.0,
        macrosBefore = NutritionDto(2300.0, 100.0, 80.0, 250.0),
        macrosAfter = NutritionDto(2100.0, 95.0, 75.0, 230.0),
    )

    @Test
    fun `a meal marked eaten shows the plan it left, and says how its day was balanced`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(plan.id, meal.id, SetMealEatenRequest(true)) } returns swapped.copy(rebalance = scaled)
        val model = model(api)

        model.setEaten(meal.id, true)

        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        val said = model.state.value.rebalance!!
        assertEquals(listOf(ScaleChange(meal.id, 1.0, 0.8)), said.changes)
        assertTrue(said.bestEffort)
        assertFalse(model.state.value.changing)
    }

    @Test
    fun `a meal marked eaten without a network is shown eaten and waiting, the screen offline, and the plan read again from its copy once the mark is sent`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(plan.id, meal.id, SetMealEatenRequest(true)) } throws IOException("no network")
        var copy: CachedMealPlan? = null
        val kept = object : CacheDao by NoCache {
            override suspend fun upsertMealPlan(plan: CachedMealPlan) {
                copy = plan
            }
            override suspend fun mealPlan(id: String) = copy?.takeIf { it.id == id }
        }
        val queue = changeQueue()
        val plans = MealPlanRepository(api, mockk(), kept, json, queue, Dispatchers.Unconfined, mockk(relaxed = true), PlansAtHand())
        val model = PlanDetailViewModel(SavedStateHandle(mapOf("planId" to plan.id)), plans, favorites, users, server, queue, mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))

        model.setEaten(meal.id, true)

        assertTrue(model.state.value.shown!!.days.first().meals.single { it.id == meal.id }.eaten)
        assertEquals(setOf(meal.id), model.state.value.waitingMeals)
        assertTrue(model.state.value.offline)
        assertFalse(model.state.value.changing)
        // What was read stays as read.
        assertFalse(model.state.value.plan!!.days.first().meals.single { it.id == meal.id }.eaten)

        coEvery { api.setMealEaten(plan.id, meal.id, SetMealEatenRequest(true)) } returns swapped
        runBlocking { queue.drain { plans.send(it as QueuedChange.Eaten) } }

        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        assertEquals(emptySet<String>(), model.state.value.waitingMeals)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `a meal marked eaten without a network is shown eaten and waiting once the plan is opened again as well, the queue heard before the copy is read`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } throws IOException("no network")
        val read = CompletableDeferred<Unit>()
        val kept = object : CacheDao by NoCache {
            override suspend fun mealPlan(id: String): CachedMealPlan {
                read.await()
                return CachedMealPlan(plan.id, plan.profileId, json.encodeToString(plan), syncedAt = 1)
            }
        }
        val queue = changeQueue()
        runBlocking { queue.submit(QueuedChange.Eaten(plan.id, meal.id, eaten = true)) { throw IOException("no network") } }
        val model = model(api, cache = kept, queue = queue)

        read.complete(Unit)

        assertTrue(model.state.value.shown!!.days.first().meals.single { it.id == meal.id }.eaten)
        assertEquals(setOf(meal.id), model.state.value.waitingMeals)
        assertTrue(model.state.value.offline)
    }

    @Test
    fun `a swap taken says how its day was balanced, until that is put away`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } returns swapped.copy(rebalance = scaled)
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer()

        assertEquals(listOf(ScaleChange(meal.id, 1.0, 0.8)), model.state.value.rebalance?.changes)

        model.dismissRebalance()

        assertNull(model.state.value.rebalance)
    }

    @Test
    fun `the rest of the plan is balanced from the card, and the way back puts each meal it scaled back as it was, saying nothing of itself`() {
        val api = mockk<DietApiService>()
        val asked = mutableListOf<RebalanceRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } returns swapped.copy(rebalance = scaled)
        coEvery { api.rebalancePlan(plan.id, capture(asked)) } returns swapped.copy(rebalance = scaled.copy(scope = "plan")) andThen swapped
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer()
        model.spread()

        assertEquals(RebalanceRequest(scope = "plan"), asked[0])
        assertEquals("plan", model.state.value.rebalance?.scope)

        model.undoRebalance()

        assertEquals(RebalanceRequest(scope = "day", restore = listOf(RestoreScaleDto(meal.id, 1.0))), asked[1])
        assertNull(model.state.value.rebalance)
    }

    @Test
    fun `a swap is said even where no portion moved, and is taken back on the plan it left`() {
        val api = mockk<DietApiService>()
        val undone = slot<UndoSwapRequest>()
        val taken = slot<ApplyMealSwapRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(capture(taken)) } returns swapped
        coEvery { api.undoSwap(capture(undone)) } returns swapped
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer(together = true)

        assertTrue(taken.captured.together)
        assertNull(model.state.value.rebalance)
        assertEquals(PlanDetailViewModel.LastSwap(meal.id, swapped.plan.revision), model.state.value.lastSwap)

        model.undoSwap()

        assertEquals(UndoSwapRequest(plan.id, swapped.plan.revision), undone.captured)
        assertNull(model.state.value.lastSwap)
    }

    @Test
    fun `a swap that can no longer be taken back says why, and the card goes`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } returns swapped
        coEvery { api.undoSwap(any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer()
        model.undoSwap()

        assertEquals("PLAN_CHANGED", (model.state.value.error as ApiException).code)
        assertNull(model.state.value.lastSwap)
    }

    @Test
    fun `any other change puts away what a swap had to say`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } returns swapped
        coEvery { api.rebalancePlan(plan.id, any()) } returns swapped
        val model = model(api)

        model.offerSwap(meal.id)
        model.takeOffer()
        model.spread()

        assertNull(model.state.value.lastSwap)
    }

    @Test
    fun `a spread that moves nothing says so on the day it was pressed on`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.rebalancePlan(plan.id, any()) } returns swapped.copy(rebalance = scaled.copy(scope = "plan", changes = emptyList(), unabsorbedKcal = 120.0))
        val model = model(api)

        model.spread("2026-01-05", on = "2026-01-06")

        assertEquals("2026-01-06" to 120.0, model.state.value.resizeLeft)
        assertNull(model.state.value.rebalance)
    }

    @Test
    fun `a week off its target is evened out on the plan at the revision it was read at, and the plan answered is shown`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val evened = plan.copy(revision = plan.revision + 1)
        coEvery { api.evenWeek(plan.id, EvenWeekRequestDto(plan.startDate, plan.revision)) } returns evened
        val model = model(api)

        model.evenWeek(PlanWeek(plan.startDate, plan.days.last().date, target = 2135.0, average = 2179.0, uneven = true))

        coVerify(exactly = 1) { api.evenWeek(plan.id, EvenWeekRequestDto(plan.startDate, plan.revision)) }
        assertEquals(plan.revision + 1, model.state.value.plan?.revision)
    }

    @Test
    fun `an evening refused because the plan changed meanwhile loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.evenWeek(plan.id, any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.evenWeek(PlanWeek(plan.startDate, plan.days.last().date, target = 2135.0, average = 2179.0, uneven = true))

        coVerify(exactly = 2) { api.mealPlan(plan.id) }
        assertNotNull(model.state.value.error)
    }

    @Test
    fun `a moved target is taken from today on the plan at the revision it was read at, and the plan answered is shown`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan.copy(targetMoved = TargetMovedDto(profileTarget = 2156, planTarget = 2416))
        coEvery { api.retarget(plan.id, RetargetRequestDto(plan.revision)) } returns plan.copy(revision = plan.revision + 1)
        val model = model(api)
        assertEquals(TargetMoved(profileTarget = 2156, planTarget = 2416), model.state.value.plan?.targetMoved)

        model.retarget()

        coVerify(exactly = 1) { api.retarget(plan.id, RetargetRequestDto(plan.revision)) }
        assertEquals(plan.revision + 1, model.state.value.plan?.revision)
        assertNull(model.state.value.plan?.targetMoved)
        assertNull(model.state.value.error)
    }

    @Test
    fun `a moved number of meals is taken from today on the plan at the revision it was read at, its card named by it where a list changed`() {
        val api = mockk<DietApiService>()
        val list = EffectListDto("list-1", plan.id, plan.profileId, plan.startDate, plan.days.last().date)
        coEvery { api.mealPlan(plan.id) } returns plan.copy(mealCountMoved = MealCountMovedDto(profileCount = 4, planCount = 3))
        coEvery { api.takeMealCount(plan.id, TakeMealCountRequest(plan.revision)) } returns
            plan.copy(revision = plan.revision + 1, effects = PlanChangeEffectsDto(lists = listOf(list))) andThen plan.copy(revision = plan.revision + 2)
        val model = model(api)
        assertEquals(MealCountMoved(profileCount = 4, planCount = 3), model.state.value.plan?.mealCountMoved)

        model.takeMealCount()

        coVerify(exactly = 1) { api.takeMealCount(plan.id, TakeMealCountRequest(plan.revision)) }
        coVerify(exactly = 0) { api.retarget(any(), any()) }
        assertEquals(plan.revision + 1, model.state.value.plan?.revision)
        assertNull(model.state.value.plan?.mealCountMoved)
        assertEquals("meal-count", model.state.value.changed?.cause)
        assertNull(model.state.value.error)

        // No list changed: no card.
        model.dismissRebalance()
        model.takeMealCount()
        assertNull(model.state.value.changed)
    }

    @Test
    fun `a moved number of meals refused because the plan changed meanwhile loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan.copy(mealCountMoved = MealCountMovedDto(profileCount = 4, planCount = 3))
        coEvery { api.takeMealCount(plan.id, any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.takeMealCount()

        coVerify(exactly = 2) { api.mealPlan(plan.id) }
        assertNotNull(model.state.value.error)
    }

    @Test
    fun `the shared dishes of a plan made together are switched for the whole plan, or for a day, and the plan answered is shown`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setCookApart(plan.id, any()) } returns plan.copy(revision = plan.revision + 1)
        val model = model(api)

        model.setCookApart(false)
        model.setCookApart(true, date = plan.startDate)

        coVerify(exactly = 1) { api.setCookApart(plan.id, SetCookApartRequest(apart = false)) }
        coVerify(exactly = 1) { api.setCookApart(plan.id, SetCookApartRequest(apart = true, date = plan.startDate)) }
        assertEquals(plan.revision + 1, model.state.value.plan?.revision)
        assertNull(model.state.value.error)
    }

    @Test
    fun `a moved target refused because the plan changed meanwhile loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan.copy(targetMoved = TargetMovedDto(profileTarget = 2156, planTarget = 2416))
        coEvery { api.retarget(plan.id, any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.retarget()

        coVerify(exactly = 2) { api.mealPlan(plan.id) }
        assertNotNull(model.state.value.error)
    }

    @Test
    fun `the days a shopping list covers and the weeks of a plan are read as the API says them, and as none from one that says nothing`() {
        val marked = plan.copy(
            days = plan.days.mapIndexed { index, day -> day.copy(listed = index == 0) },
            weeks = listOf(PlanWeekDto(plan.startDate, plan.days.last().date, 2135.0, 2179.0, uneven = true, listOutOfDate = true)),
        ).toDomain()

        assertEquals(plan.days.indices.map { it == 0 }, marked.days.map { it.listed })
        assertEquals(listOf(PlanWeek(plan.startDate, plan.days.last().date, 2135.0, 2179.0, uneven = true, listOutOfDate = true)), marked.weeks)
        val plain = plan.toDomain()
        assertTrue(plain.days.none { it.listed })
        assertEquals(emptyList<PlanWeek>(), plain.weeks)
    }

    @Test
    fun `a deleted plan closes its screen`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.deletePlan(plan.id) } just runs
        val model = model(api)

        model.delete()

        assertTrue(model.state.value.deleted)
    }

    @Test
    fun `an eaten mark refused because the plan changed meanwhile loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(any(), any(), any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api)

        model.setEaten(meal.id, true)

        assertEquals("PLAN_CHANGED", (model.state.value.error as ApiException).code)
        assertNull(model.state.value.rebalance)
        coVerify(exactly = 2) { api.mealPlan(plan.id) }
    }

    @Test
    fun `an eaten mark refused because its meal is not there reads the plan again, and a plan removed elsewhere leaves the screen`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val model = model(api)
        assertNotNull(model.state.value.plan)

        // Removed on another device: its meal is not found, and the plan read again is not there either.
        coEvery { api.setMealEaten(any(), any(), any()) } throws refused(404, "MEAL_NOT_FOUND")
        coEvery { api.mealPlan(plan.id) } throws refused(404, "PLAN_NOT_FOUND")
        model.setEaten(meal.id, true)

        assertNull(model.state.value.plan)
        assertEquals("PLAN_NOT_FOUND", (model.state.value.error as ApiException).code)
        coVerify(exactly = 2) { api.mealPlan(plan.id) }
    }

    @Test
    fun `a change the queue sent and the server refused as not found reads the plan again`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val queue = changeQueue()
        val plans = MealPlanRepository(api, mockk(), NoCache, json, queue, Dispatchers.Unconfined, mockk(relaxed = true), PlansAtHand())
        val model = PlanDetailViewModel(SavedStateHandle(mapOf("planId" to plan.id)), plans, favorites, users, server, queue, mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
        coEvery { api.setMealEaten(any(), any(), any()) } throws IOException("no network")
        model.setEaten(meal.id, true)
        assertEquals(1, model.state.value.waiting.size)

        // Sent once the network is back, and refused: the plan was removed meanwhile.
        coEvery { api.setMealEaten(any(), any(), any()) } throws refused(404, "MEAL_NOT_FOUND")
        coEvery { api.mealPlan(plan.id) } throws refused(404, "PLAN_NOT_FOUND")
        runBlocking { queue.drain { plans.send(it as QueuedChange.Eaten) } }

        assertNull(model.state.value.plan)
        assertEquals("PLAN_NOT_FOUND", (model.state.value.error as ApiException).code)
    }

    @Test
    fun `the favourites a meal can be swapped to leave out those marked to avoid, and an account without a model says so`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { users.me() } returns account("none")

        val model = model(api)

        assertEquals(listOf("oats"), model.state.value.liked.map { it.recipeId })
        assertEquals(false, model.state.value.aiOn)
    }

    @Test
    fun `favourites that could not be read say why, not that there are none, until they are read again`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val failure = IOException("no network")
        coEvery { favorites.marked(plan.profileId) } throws failure
        val model = model(api)
        assertEquals(failure, model.state.value.likedFailed)

        coEvery { favorites.marked(plan.profileId) } returns liked
        model.readFavorites()
        assertNull(model.state.value.likedFailed)
        assertEquals(listOf("oats"), model.state.value.liked.map { it.recipeId })

        // Read once, they stay whatever comes of a later read.
        coEvery { favorites.marked(plan.profileId) } throws failure
        model.readFavorites()
        assertNull(model.state.value.likedFailed)
        assertEquals(listOf("oats"), model.state.value.liked.map { it.recipeId })
    }

    @Test
    fun `the favourites a meal can be swapped to are read again once the application speaks another language, as often as it takes, and no more`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val model = speaking("en") { model(api) }
        speaking("en") { model.shownAgain(cameToTheFront = false) }
        coVerify(exactly = 1) { favorites.marked(plan.profileId) }

        coEvery { favorites.marked(plan.profileId) } throws IOException("no network")
        speaking("pl") { model.shownAgain(cameToTheFront = true) }
        assertEquals(listOf("Oats"), model.state.value.liked.map { it.title })

        coEvery { favorites.marked(plan.profileId) } returns listOf(MarkedRecipe("oats", "Owsianka", listOf("breakfast"), "favorite", emptyList()))
        repeat(2) { speaking("pl") { model.shownAgain(cameToTheFront = false) } }
        assertEquals(listOf("Owsianka"), model.state.value.liked.map { it.title })
        coVerify(exactly = 3) { favorites.marked(plan.profileId) }
    }

    @Test
    fun `a favourite picked by hand is asked for with its recipe, the diet no bar where all favourites were shown`() {
        val api = mockk<DietApiService>()
        val offers = mutableListOf<SwapOfferRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(capture(offers)) } returns preview
        val model = model(api)

        model.offerSwap(meal.id, SwapAsk("favorite", favoriteRecipeId = "oats", allowOffDiet = true))

        val asked = offers.single()
        assertEquals("favorite", asked.strategy)
        assertEquals("oats", asked.favoriteRecipeId)
        assertTrue(asked.allowOffDiet)
        assertEquals("favorite", model.state.value.offer?.ask?.strategy)
    }

    @Test
    fun `swaps put first what the pantry covers until the user says not to`() {
        val api = mockk<DietApiService>()
        val offers = mutableListOf<SwapOfferRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(capture(offers)) } returns preview
        val model = model(api)

        model.offerSwap(meal.id)
        model.dismissOffer()
        model.setSwapWithPantry(false)
        model.offerSwap(meal.id)

        assertEquals(listOf(true, false), offers.map { it.respectInventory })
    }

    @Test
    fun `an offer put away is not brought back by another asked for from it, which is waited for no longer`() {
        val api = mockk<DietApiService>()
        val next = CompletableDeferred<MealSwapPreviewDto>()
        val answers = mutableListOf(CompletableDeferred(preview), next, CompletableDeferred(preview))
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.offerSwap(any()) } coAnswers { answers.removeAt(0).await() }
        val model = model(api)
        model.offerSwap(meal.id)
        model.anotherOffer()
        assertEquals(meal.id, model.state.value.offering)

        model.dismissOffer()
        assertNull(model.state.value.offering)
        next.complete(preview)
        assertNull(model.state.value.offer)

        model.offerSwap(meal.id)
        assertNotNull(model.state.value.offer)
    }

    @Test
    fun `an offer a model was asked for says why the engine picked, or that the model did, why, and the topping it named`() {
        val api = mockk<DietApiService>()
        val asking = mockk<ModelApiService>()
        val byEngine = AiMealSwapPreviewDto(
            recipe = preview.recipe,
            servings = preview.servings,
            before = preview.before,
            after = preview.after,
            dayBefore = preview.dayBefore,
            dayAfter = preview.dayAfter,
            calorieTarget = preview.calorieTarget,
            revision = preview.revision,
            aiMeta = AiGenerationMetaDto(usedDeterministicFallback = true, fallbackReason = "quota_exhausted"),
            pick = null,
        )
        val byModel = byEngine.copy(
            aiMeta = AiGenerationMetaDto(provider = "openrouter", usedDeterministicFallback = false, reason = "Lighter."),
            pick = "note",
            topping = OfferedToppingDto("Large egg"),
        )
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { asking.aiOfferSwap(any()) } returns byEngine andThen byModel
        val model = model(api, asking = asking)

        model.offerSwap(meal.id, SwapAsk("ai"))

        assertEquals("quota_exhausted", model.state.value.offer?.fallbackReason)
        assertNull(model.state.value.offer?.pick)
        assertNull(model.state.value.offer?.toppingName)

        model.anotherOffer()

        assertNull(model.state.value.offer?.fallbackReason)
        assertEquals("note", model.state.value.offer?.pick)
        assertEquals("Lighter.", model.state.value.offer?.reason)
        assertEquals("Large egg", model.state.value.offer?.toppingName)
        assertEquals("ai", model.state.value.offer?.ask?.strategy)
    }

    @Test
    fun `a plan made again shows the plan the API made`() {
        val api = mockk<DietApiService>()
        val asked = mutableListOf<RegenerateRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.regenerateDay(plan.id, plan.days[2].id, capture(asked)) } returns swapped.plan
        val model = model(api)

        model.reroll(Reroll(dayId = plan.days[2].id, replaceEaten = true))

        assertEquals(RegenerateRequest(replaceEaten = true), asked.single())
        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        assertFalse(model.state.value.changing)
    }

    @Test
    fun `a day made again says on a card which of its meals got their recipe again, though no list changed`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days[2]
        val kept = day.meals.first { it.recipe != null }
        // The report speaks of the day made again and of another one: the card names the meals of the day alone.
        val report = GenerationReportDto(
            relaxations = emptyList(),
            singleCandidate = emptyList(),
            sameAgain = listOf(SingleCandidateDto(day.date, kept.mealType), SingleCandidateDto(plan.days[1].date, kept.mealType)),
            pantry = "empty",
        )
        coEvery { api.regenerateDay(plan.id, day.id, any()) } returns plan.copy(revision = plan.revision + 1, report = report)
        val model = model(api)

        model.reroll(Reroll(dayId = day.id))

        val changed = model.state.value.changed!!
        assertEquals("reroll", changed.cause)
        assertEquals(day.date, changed.date)
        assertEquals(listOf(MealPlace(day.date, kept.mealType)), changed.same)
        assertNull(model.state.value.effects)

        model.dismissRebalance()

        assertNull(model.state.value.changed)
    }

    @Test
    fun `a meal taken off whose answer can take it back whole offers that on its card, and the way back names the change by its event`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days.first()
        val other = day.meals.last { it.id != meal.id }
        coEvery { api.removeMeal(plan.id, other.id) } returns swapped.copy(undo = ChangeUndoDto(day.id, "event-1"))
        val back = slot<UndoChangeRequest>()
        coEvery { api.undoChange(plan.id, day.id, capture(back)) } returns swapped
        val model = model(api)

        model.removeMeal(other.id)

        assertEquals(ChangeUndo(day.id, "event-1"), model.state.value.changeUndo)
        // Nothing was sized: the card stands for the way back alone.
        assertNull(model.state.value.rebalance)

        model.undoChange()

        assertEquals(UndoChangeRequest("event-1"), back.captured)
        assertNull(model.state.value.changeUndo)
        assertNull(model.state.value.rebalance)
    }

    @Test
    fun `a day made again whose answer can take it back whole gets its card for that alone, and the card put away takes the offer with it`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days[2]
        coEvery { api.regenerateDay(plan.id, day.id, any()) } returns
            plan.copy(revision = plan.revision + 1, undo = ChangeUndoDto(day.id, "event-2")) andThen plan.copy(revision = plan.revision + 2)
        val model = model(api)

        model.reroll(Reroll(dayId = day.id))

        assertEquals("reroll", model.state.value.changed?.cause)
        assertEquals(ChangeUndo(day.id, "event-2"), model.state.value.changeUndo)
        assertNull(model.state.value.effects)

        model.dismissRebalance()

        assertNull(model.state.value.changeUndo)
        assertNull(model.state.value.changed)

        // An answer that names no way back leaves none on the card.
        model.reroll(Reroll(dayId = day.id))

        assertNull(model.state.value.changeUndo)
    }

    @Test
    fun `a meal of one's own put in whose answer can take it back whole offers that on its card`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days.first()
        coEvery { api.addCustomMeal(plan.id, day.date, any(), any()) } returns swapped.copy(undo = ChangeUndoDto(day.id, "event-3"))
        val model = model(api)

        model.addCustomMeal(day.date, CustomMeal("Soup", "snack", 300.0, 12.0, 8.0, 40.0, 2.0))

        assertEquals(ChangeUndo(day.id, "event-3"), model.state.value.changeUndo)
    }

    @Test
    fun `a swap taken after a change that could be taken back whole offers its own way back, not that change's`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days[2]
        coEvery { api.regenerateDay(plan.id, day.id, any()) } returns plan.copy(revision = plan.revision + 1, undo = ChangeUndoDto(day.id, "event-4"))
        coEvery { api.offerSwap(any()) } returns preview
        coEvery { api.swapMeal(any()) } returns swapped
        val model = model(api)

        model.reroll(Reroll(dayId = day.id))
        model.offerSwap(meal.id)
        model.takeOffer()

        assertNull(model.state.value.changeUndo)
        assertEquals(PlanDetailViewModel.LastSwap(meal.id, swapped.plan.revision), model.state.value.lastSwap)
    }

    @Test
    fun `a way back refused is not offered again`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val day = plan.days.first()
        val other = day.meals.last { it.id != meal.id }
        coEvery { api.removeMeal(plan.id, other.id) } returns swapped.copy(undo = ChangeUndoDto(day.id, "event-5"))
        coEvery { api.undoChange(plan.id, day.id, any()) } throws refused(409, "CHANGE_NOT_UNDOABLE")
        val model = model(api)

        model.removeMeal(other.id)
        model.undoChange()

        assertNull(model.state.value.changeUndo)
        assertEquals("CHANGE_NOT_UNDOABLE", (model.state.value.error as? ApiException)?.code)
    }

    @Test
    fun `a portion is held and let go from its meal, and letting it go says on the card what sizing its day moved`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val asked = mutableListOf<HoldPortionRequest>()
        coEvery { api.holdPortion(plan.id, meal.id, capture(asked)) } returns swapped andThen swapped.copy(rebalance = scaled)
        val model = model(api)

        model.holdPortion(meal.id, held = true)

        assertNull(model.state.value.rebalance)

        model.holdPortion(meal.id, held = false)

        assertEquals(listOf(HoldPortionRequest(true), HoldPortionRequest(false)), asked)
        assertEquals(listOf(meal.id), model.state.value.rebalance?.changes?.map { it.mealId })
    }

    @Test
    fun `a week evened out that made a list stop matching says so on a card named as the history names it, and one that did not says nothing`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val list = EffectListDto("list-1", plan.id, plan.profileId, plan.startDate, plan.days.last().date)
        coEvery { api.evenWeek(plan.id, any()) } returns plan.copy(revision = plan.revision + 1, effects = PlanChangeEffectsDto(lists = listOf(list))) andThen
            plan.copy(revision = plan.revision + 2)
        val model = model(api)
        val week = PlanWeek(plan.startDate, plan.days.last().date, target = 2135.0, average = 2179.0, uneven = true)

        model.evenWeek(week)

        assertEquals("week-evened", model.state.value.changed?.cause)
        assertEquals(listOf("list-1"), model.state.value.effects?.lists?.map { it.id })

        model.dismissRebalance()
        model.evenWeek(week)

        assertNull(model.state.value.changed)
        assertNull(model.state.value.effects)
        assertEquals(plan.revision + 2, model.state.value.plan?.revision)
    }

    @Test
    fun `what a pot cooked already will have left goes to the next day from its own window, the meal kept as it is`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.leftoverOffer(plan.id, meal.id, true) } returns LeftoverOfferDto(
            planId = plan.id,
            date = plan.days[1].date,
            portion = LeftoverPortionDto(0.4, 180.0),
            places = listOf(LeftoverPlaceDto("lunch", "Soup", 600.0, cookedWith = emptyList())),
        )
        val sent = slot<PutLeftoverRequest>()
        coEvery { api.putLeftover(plan.id, meal.id, capture(sent)) } returns swapped
        val model = model(api)

        model.openLeftover(model.shownMeal(), plan.days.first().date, fromPot = true)

        assertTrue(model.state.value.leftoverWindow!!.fromPot)
        assertEquals(0.4, model.state.value.leftoverWindow?.offer?.portion?.servings)

        model.putLeftover("lunch", 1.0)

        assertEquals(PutLeftoverRequest(mealType = "lunch", left = 1.0, fromPot = true), sent.captured)
        assertNull(model.state.value.leftoverWindow)
    }

    @Test
    fun `a re-roll refused for a lock that no longer holds, or for days that have all passed, is asked again with that allowed`() {
        val api = mockk<DietApiService>()
        val asked = mutableListOf<RegenerateRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.regeneratePlan(plan.id, capture(asked)) } throws refused(400, "LOCKED_RECIPE_INELIGIBLE") andThenThrows refused(409, "NOTHING_TO_REGENERATE") andThen plan
        val model = model(api)

        model.reroll(Reroll(from = "2026-10-13", to = "2026-10-14"))

        assertEquals(PlanDetailViewModel.DROP_LOCKS, model.state.value.refused?.allow)
        assertEquals("LOCKED_RECIPE_INELIGIBLE", (model.state.value.error as ApiException).code)

        model.allowRefused()

        assertEquals(PlanDetailViewModel.INCLUDE_PAST, model.state.value.refused?.allow)

        model.allowRefused()

        assertEquals(RegenerateRequest(from = "2026-10-13", to = "2026-10-14", includePast = true, dropIneligibleLocks = true), asked.last())
        assertNull(model.state.value.refused)
        assertNull(model.state.value.error)
    }

    @Test
    fun `why a change was not made is put away with the way it could be asked for again`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.regeneratePlan(plan.id, any()) } throws refused(400, "LOCKED_RECIPE_INELIGIBLE")
        val model = model(api)
        model.reroll(Reroll())
        assertEquals("LOCKED_RECIPE_INELIGIBLE", (model.state.value.error as ApiException).code)

        model.failureSeen()

        assertNull(model.state.value.error)
        assertNull(model.state.value.refused)
        assertEquals(plan.id, model.state.value.plan?.id)
    }

    @Test
    fun `a re-roll that could only go outside the plan's limits says what stands in the way, and is asked again with them let give way in their order`() {
        val api = mockk<DietApiService>()
        val asked = mutableListOf<RegenerateRequest>()
        val needs = """{"needs":["weekly_cap","cook_time"],"meals":[{"date":"2026-10-13","slot":"lunch","gaveWay":["weekly_cap"]}]}"""
        coEvery { api.mealPlan(plan.id) } returns plan.copy(options = plan.options.copy(allowRelaxations = listOf("ingredient_cap")))
        coEvery { api.regeneratePlan(plan.id, capture(asked)) } throws refused(422, "PLAN_NEEDS_RELAXATION", needs) andThen plan
        val model = model(api)

        model.reroll(Reroll())

        val inTheWay = model.state.value.inTheWay!!
        assertEquals(listOf("weekly_cap", "cook_time"), inTheWay.needed.needs)
        // Left out by the window: the limits the plan may already let give way.
        assertEquals(listOf("ingredient_cap"), inTheWay.allowed)
        assertNull(model.state.value.error)

        model.letGiveWay()

        assertEquals(listOf("ingredient_cap", "cook_time", "weekly_cap"), asked.last().allowRelaxations)
        assertNull(model.state.value.inTheWay)
    }

    /** A swap the API found that would use up a pack the plan opens, for the plan at [revision]; put first by a model where [weighed]. */
    private fun usingUp(revision: Int, weighed: Boolean = false) = UseUpSuggestionsDto(
        revision = revision,
        suggestions = listOf(
            UseUpSuggestionDto(
                plannedMealId = meal.id,
                date = plan.days.first().date,
                mealType = meal.mealType,
                from = RecipeRefDto(meal.recipe!!.id, meal.recipe!!.title),
                to = RecipeRefDto("recipe-feta", "Feta salad"),
                servings = 1.0,
                before = NutritionDto(500.0, 30.0, 20.0, 50.0),
                after = NutritionDto(480.0, 28.0, 22.0, 45.0),
                takes = listOf(UseUpTakeDto("feta", "Feta", "g", 60, 40)),
                packs = PacksBeforeAfterDto(PackTallyDto(400.0, 260.0, 1), PackTallyDto(400.0, 320.0, 0)),
                reason = "Uses the feta.".takeIf { weighed },
                pick = "note".takeIf { weighed },
            ),
        ),
        aiMeta = AiGenerationMetaDto(provider = "openrouter", usedDeterministicFallback = false).takeIf { weighed },
    )

    @Test
    fun `swaps that would use up the opened packs are weighed by a model on request, and the one taken is written with the revision they were found for and the model's note`() {
        val api = mockk<DietApiService>()
        val asking = mockk<ModelApiService>()
        val asked = mutableListOf<WeighRequest>()
        val taken = slot<ApplyMealSwapRequest>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { asking.useUp(plan.id, capture(asked)) } returns usingUp(plan.revision) andThen usingUp(plan.revision, weighed = true)
        coEvery { api.swapMeal(capture(taken)) } returns swapped.copy(rebalance = scaled)
        val model = model(api, asking = asking)

        model.findUseUp()
        model.findUseUp(weigh = true)
        val found = model.state.value.useUp!!
        model.takeUseUp(found.swaps.single())

        assertEquals(listOf(WeighRequest(false), WeighRequest(true)), asked)
        assertTrue(found.weighed)
        assertEquals("Uses the feta.", found.swaps.single().reason)
        assertEquals(ApplyMealSwapRequest(plan.id, meal.id, "recipe-feta", plan.revision, "random", together = true, pick = "note"), taken.captured)
        assertNull(model.state.value.useUp)
        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        assertEquals(listOf(ScaleChange(meal.id, 1.0, 0.8)), model.state.value.rebalance?.changes)
    }

    @Test
    fun `an account without a model is not asked to weigh, and swaps found for the plan before it changed are not offered`() {
        val api = mockk<DietApiService>()
        val asking = mockk<ModelApiService>()
        val asked = mutableListOf<WeighRequest>()
        coEvery { users.me() } returns account("none")
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { asking.useUp(plan.id, capture(asked)) } returns usingUp(plan.revision)
        coEvery { api.setMealEaten(any(), any(), any()) } returns swapped
        val model = model(api, asking = asking)

        model.findUseUp(weigh = true)

        assertEquals(listOf(WeighRequest(false)), asked)
        assertEquals(1, model.state.value.useUp?.swaps?.size)

        model.setEaten(meal.id, true)

        assertNull(model.state.value.useUp)
    }

    @Test
    fun `a use-up swap refused because the plan changed meanwhile puts the swaps away, loads the plan again and says why`() {
        val api = mockk<DietApiService>()
        val asking = mockk<ModelApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { asking.useUp(plan.id, any()) } returns usingUp(plan.revision)
        coEvery { api.swapMeal(any()) } throws refused(409, "PLAN_CHANGED")
        val model = model(api, asking = asking)

        model.findUseUp()
        model.takeUseUp(model.state.value.useUp!!.swaps.single())

        assertNull(model.state.value.useUp)
        assertEquals("PLAN_CHANGED", (model.state.value.error as ApiException).code)
        coVerify(exactly = 2) { api.mealPlan(plan.id) }
    }

    private val weekday = FavoriteSet("weekday", "Weekday", mapOf("breakfast" to "oats"))

    @Test
    fun `a favourite set is put on the days picked in its window, which reads the profile's sets and closes on the plan it leaves`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { favorites.sets(plan.profileId) } returns listOf(weekday)
        val asked = slot<ApplyFavoriteSetRequest>()
        val applied = plan.copy(revision = plan.revision + 1)
        coEvery { api.applyFavoriteSet("weekday", capture(asked)) } returns applied
        val model = model(api)
        val first = plan.days.first().date

        model.openSetWindow()
        assertEquals(listOf(weekday), model.state.value.setWindow?.sets)
        model.applySet("weekday", listOf(first))

        assertEquals(ApplyFavoriteSetRequest(plan.id, listOf(first)), asked.captured)
        assertNull(model.state.value.setWindow)
        assertEquals(applied.revision, model.state.value.plan?.revision)
    }

    @Test
    fun `a set the API refuses keeps its window open with the reason, and the sets that cannot be read are said there`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { favorites.sets(plan.profileId) } returns listOf(weekday)
        coEvery { api.applyFavoriteSet(any(), any()) } throws refused(409, "MEAL_EATEN")
        val model = model(api)

        model.openSetWindow()
        model.applySet("weekday", listOf(plan.days.first().date))

        val window = model.state.value.setWindow
        assertEquals("MEAL_EATEN", (window?.error as? ApiException)?.code)
        assertFalse(window!!.applying)
        model.closeSetWindow()
        assertNull(model.state.value.setWindow)

        coEvery { favorites.sets(plan.profileId) } throws IOException("no answer")
        model.openSetWindow()
        assertEquals(emptyList<FavoriteSet>(), model.state.value.setWindow?.sets)
        assertTrue(model.state.value.setWindow?.readError is IOException)
    }

    @Test
    fun `a meal of one's own is added and its window is done, and one the API refuses keeps it open with the fields it named`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val date = plan.days.first().date
        // As the API's own answer had it: a name too long, and every number past its bounds.
        val tooMuch = CustomMeal("A".repeat(121), "snack", 6000.0, 600.0, 600.0, 1200.0, 30.0)
        val soup = CustomMeal("Soup", "snack", 300.0, 12.0, 8.0, 40.0, 2.0)
        coEvery { api.addCustomMeal(plan.id, date, any(), match { it.name == tooMuch.name }) } throws
            HttpException(Response.error<Any>(400, fixture("custom-meal-refused").toResponseBody("application/json".toMediaType())))
        coEvery { api.addCustomMeal(plan.id, date, any(), match { it.name == "Soup" }) } returns swapped
        val model = model(api)

        model.addCustomMeal(date, tooMuch)

        val refused = model.state.value.customMeal!!
        assertFalse(refused.added)
        assertNull(refused.error)
        assertEquals(FieldRefusal.TooBig(120.0, inclusive = true), refused.refused["name"])
        assertEquals(FieldRefusal.TooBig(20.0, inclusive = true), refused.refused["servings"])
        assertEquals(6, refused.refused.size)
        // The window says why; the screen behind it says nothing of it.
        assertNull(model.state.value.error)

        model.addCustomMeal(date, soup)

        assertEquals(PlanDetailViewModel.CustomMealSent(added = true), model.state.value.customMeal)
        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        model.customMealClosed()
        assertNull(model.state.value.customMeal)
    }

    @Test
    fun `a meal of one's own answered once its window was put away closes no other, and one refused then is said on the page`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val asked = List(3) { CompletableDeferred<RebalanceResultDto>() }
        val answers = asked.toMutableList()
        coEvery { api.addCustomMeal(plan.id, any(), any(), any()) } coAnswers { answers.removeAt(0).await() }
        val model = model(api)
        val date = plan.days.first().date
        val soup = CustomMeal("Soup", "snack", 300.0, 12.0, 8.0, 40.0, 2.0)
        val bar = NewDiaryEntry.OfProduct("lunch", "6f1d2a40-0000-4000-8000-0000000000aa", "Granola bar", "g", 60.0, 270.0)

        model.openMealWindow()
        model.addCustomMeal(date, soup)
        model.customMealClosed()
        model.openMealWindow()
        asked[0].complete(swapped)
        // The plan has it; the window open now is another's, and is not told that it is done.
        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        assertNull(model.state.value.customMeal)

        model.addCustomMeal(date, soup)
        model.customMealClosed()
        model.openMealWindow()
        asked[1].completeExceptionally(refused(409, "PLAN_DAY_FULL"))
        assertNull(model.state.value.customMeal)
        assertEquals("PLAN_DAY_FULL", (model.state.value.error as ApiException).code)

        model.addMealOf(date, "snack", bar)
        model.customMealClosed()
        model.openMealWindow()
        asked[2].completeExceptionally(refused(409, "PLAN_DAY_FULL"))
        assertNull(model.mealWindowState.value.windowError)
        assertEquals("PLAN_DAY_FULL", (model.state.value.error as ApiException).code)
    }

    @Test
    fun `a meal of one's own of a product goes as what it is of at the window's time of day, and a refusal under it names the window's field`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val date = plan.days.first().date
        val sent = mutableListOf<AddCustomMealRequest>()
        val tooMuch = """{"statusCode":400,"error":"VALIDATION_FAILED","message":"Request payload failed validation.","issues":[{"path":"of.quantity","message":"Too big: expected number to be <=5000","code":"too_big","maximum":5000,"inclusive":true}]}"""
        coEvery { api.addCustomMeal(plan.id, date, any(), capture(sent)) } throws
            HttpException(Response.error<Any>(400, tooMuch.toResponseBody("application/json".toMediaType()))) andThen swapped
        val model = model(api)
        model.openMealWindow()
        val bar = NewDiaryEntry.OfProduct("lunch", "6f1d2a40-0000-4000-8000-0000000000aa", "Granola bar", "g", 6000.0, 2700.0)

        model.addMealOf(date, "breakfast", bar, replaces = "m1")

        assertEquals(
            AddCustomMealRequest(mealType = "breakfast", replaces = "m1", of = CustomMealOfDto("product", productId = bar.productId, quantity = 6000.0)),
            sent.single(),
        )
        assertEquals(FieldRefusal.TooBig(5000.0, inclusive = true), model.mealWindowState.value.refused["quantity"])
        assertNull(model.mealWindowState.value.windowError)
        assertNull(model.state.value.customMeal)

        model.addMealOf(date, "breakfast", bar.copy(quantity = 60.0))

        assertEquals(PlanDetailViewModel.CustomMealSent(added = true), model.state.value.customMeal)
        assertEquals(swapped.plan.revision, model.state.value.plan?.revision)
        model.customMealClosed()
        assertNull(model.mealWindowState.value.form)
    }

    @Test
    fun `the window of a meal of one's own that Android ends the app with comes back with the recipe it is of and the servings typed`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        val oats = mockk<Recipe>(relaxed = true) { every { id } returns "oats" }
        val recipes = mockk<RecipeRepository> { coEvery { byId("oats") } returns oats }
        val state = SavedStateHandle(mapOf("planId" to plan.id))
        val before = model(api, kept = state, recipes = recipes)
        before.openMealWindow()
        before.mealWindow.chooseKind(EntryKind.RECIPE)
        before.mealWindow.pickRecipe(oats)
        before.mealWindow.typeEntry(EntryField.SERVINGS) { it.copy(servings = "2") }

        // The process is ended: the view model goes, the saved state stays.
        val after = model(api, kept = state, recipes = recipes)

        assertEquals(EntryKind.RECIPE, after.mealWindowState.value.form?.kind)
        assertSame(oats, after.mealWindowState.value.form?.recipe)
        assertEquals("2", after.mealWindowState.value.form?.servings)
    }

    @Test
    fun `a meal of one's own that waits goes among its day's meals by its time of day, or in the place of the meal it replaces`() {
        val read = plan.toDomain()
        val day = read.days.first()
        val beside = QueuedChange.OwnMealAdded(read.id, day.date, "Soup", "snack", 300.0, 12.0, 8.0, 40.0, 1.0, key = "soup")
        val instead = beside.copy(name = "Stew", replaces = day.meals.first().id, key = "stew")

        val besideThem = read.withWaiting(listOf(beside)).days.first().meals
        val inThePlace = read.withWaiting(listOf(instead)).days.first().meals

        assertEquals(day.meals.size + 1, besideThem.size)
        assertEquals(besideThem.map { it.slot }.sortedBy { MEAL_TYPES.indexOf(it) }, besideThem.map { it.slot })
        assertEquals(listOf("stew") + day.meals.drop(1).map { it.id }, inThePlace.map { it.id })
        assertEquals(read.days.drop(1), read.withWaiting(listOf(beside)).days.drop(1))
    }

    @Test
    fun `without a network a meal of one's own is shown on its day, waiting, and a meal taken off it left out, each going once the network is back`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.addCustomMeal(any(), any(), any(), any()) } throws IOException("no network")
        coEvery { api.removeMeal(any(), any()) } throws IOException("no network")
        val queue = changeQueue()
        val model = model(api, queue = queue)
        val day = plan.days.first()
        val other = day.meals.last { it.id != meal.id }

        model.addCustomMeal(day.date, CustomMeal("Soup", "snack", 300.0, 12.0, 8.0, 40.0, 2.0))
        assertEquals(PlanDetailViewModel.CustomMealSent(added = true), model.state.value.customMeal)
        model.customMealClosed()
        model.removeMeal(other.id)

        val shownDay = model.state.value.shown!!.days.first()
        val own = shownDay.meals.single { it.custom && it.name == "Soup" }
        assertEquals(Nutrition(600.0, 24.0, 16.0, 80.0), own.nutrition)
        assertTrue(own.id in model.state.value.waitingAdditions)
        assertTrue(own.id in model.state.value.waitingMeals)
        assertTrue(shownDay.meals.none { it.id == other.id })
        assertTrue(model.state.value.offline)
        // What was read stays as read.
        assertEquals(day.meals.size, model.state.value.plan!!.days.first().meals.size)

        // Not marked eaten before the server has it, and taken back out of the queue when taken off its day.
        model.setEaten(own.id, true)
        coVerify(exactly = 0) { api.setMealEaten(any(), own.id, any()) }
        model.removeMeal(own.id)

        assertTrue(model.state.value.shown!!.days.first().meals.none { it.name == "Soup" })
        assertEquals(listOf(QueuedChange.MealRemoved(plan.id, other.id)), runBlocking { queue.waiting.first() }.map { it.change })
    }

    @Test
    fun `a day resized that moves something says how, one that moves nothing says what is left, until another day is chosen`() {
        val plans = mockk<MealPlanRepository>(relaxed = true)
        coEvery { plans.cachedPlan(any()) } returns null
        val plan = json.decodeFromString<MealPlanDto>(fixture("meal-plan-with-diary")).toDomain()
        coEvery { plans.refreshPlan(any()) } returns plan
        val moved = Rebalance("day", false, listOf(ScaleChange("m", 1.0, 0.9)), 0.0, 2400.0, 2000.0)
        coEvery { plans.resizeDay(plan.id, "2026-10-31") } returns Rebalanced(plan, moved, null)
        val users = mockk<UserRepository>(relaxed = true)
        val favorites = mockk<FavoriteRepository>(relaxed = true)
        val model = PlanDetailViewModel(SavedStateHandle(mapOf("planId" to plan.id)), plans, favorites, users, mockk(relaxed = true), changeQueue(), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))

        model.resizeDay("2026-10-31")

        assertEquals(moved, model.state.value.rebalance)
        assertNull(model.state.value.resizeLeft)

        coEvery { plans.resizeDay(plan.id, "2026-10-31") } returns Rebalanced(plan, moved.copy(changes = emptyList(), unabsorbedKcal = 120.0), null)
        model.dismissRebalance()
        model.resizeDay("2026-10-31")

        assertNull(model.state.value.rebalance)
        assertEquals("2026-10-31" to 120.0, model.state.value.resizeLeft)

        model.selectDay(1)
        assertNull(model.state.value.resizeLeft)
    }

    @Test
    fun `a substitution no model worded offers to correct the words of the recipe it made, and one a model worded does not`() {
        val plans = mockk<MealPlanRepository>(relaxed = true)
        coEvery { plans.cachedPlan(any()) } returns null
        val plan = json.decodeFromString<MealPlanDto>(fixture("meal-plan-with-diary")).toDomain()
        coEvery { plans.refreshPlan(any()) } returns plan
        val model = PlanDetailViewModel(SavedStateHandle(mapOf("planId" to plan.id)), plans, mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), changeQueue(), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
        val meal = plan.days.flatMap { it.meals }.first { it.recipeId != null }

        model.substituted(Rebalanced(plan, null, null), meal.id)
        assertEquals(meal.recipeId, model.state.value.lastSwap?.reword)

        model.reword(meal.recipeId!!)
        assertEquals(meal.recipeId, model.state.value.rewording)
        assertNull(model.state.value.lastSwap)

        model.reworded()
        assertNull(model.state.value.rewording)
        model.substituted(Rebalanced(plan, null, null, worded = true), meal.id)
        assertNull(model.state.value.lastSwap?.reword)
    }

    @Test
    fun `a plan's day reads what the diary adds to it, and a day it adds nothing to reads none`() {
        val plan = json.decodeFromString<MealPlanDto>(fixture("meal-plan-with-diary")).toDomain()

        assertEquals(DayDiary(5, Nutrition(1554.0, 84.0, 59.0, 167.0)), plan.days[0].diary)
        assertNull(plan.days[1].diary)
    }

    /** A plan whose first meal both people of a joint plan eat, and the other person's plan, its meal of the same place. */
    private fun jointPlans(): Pair<MealPlan, MealPlan> {
        val read = plan.toDomain()
        val day = read.days.first()
        val mine = day.meals.first()
        val other = OtherPortion(mealId = "meal-9", planId = "plan-2", profileName = "Ewa", servings = 1.0, calories = 500.0, eaten = false)
        val joint = read.copy(days = read.days.map { d -> if (d != day) d else d.copy(meals = d.meals.map { if (it.id == mine.id) it.copy(shared = SharedMeal("shared-1", false, other, emptyList())) else it }) })
        val theirs = read.copy(
            id = "plan-2",
            days = read.days.map { d ->
                if (d != day) d else d.copy(meals = d.meals.map {
                    if (it.id == mine.id) it.copy(id = "meal-9", shared = SharedMeal("shared-1", false, other.copy(mealId = mine.id, planId = read.id, profileName = "Adam"), emptyList())) else it
                })
            },
        )
        return joint to theirs
    }

    @Test
    fun `a mark for both people that waits shows on both meals, the other's portion marked too, in either plan`() {
        val (joint, theirs) = jointPlans()
        val mine = joint.days.first().meals.first()
        val both = QueuedChange.Eaten(joint.id, mine.id, eaten = true, also = QueuedChange.OtherMeal("plan-2", "meal-9"))

        val here = joint.withWaiting(listOf(both)).days.first().meals.first { it.id == mine.id }
        val there = theirs.withWaiting(listOf(both)).days.first().meals.first { it.id == "meal-9" }
        val alone = theirs.withWaiting(listOf(both.copy(also = null))).days.first().meals.first { it.id == "meal-9" }

        assertTrue(here.eaten && here.shared!!.with.eaten)
        assertTrue(there.eaten && there.shared!!.with.eaten)
        assertFalse(alone.eaten)
    }

    @Test
    fun `a removal for both people that waits takes both meals off, in either plan`() {
        val (joint, theirs) = jointPlans()
        val mine = joint.days.first().meals.first()
        val both = QueuedChange.MealRemoved(joint.id, mine.id, also = QueuedChange.OtherMeal("plan-2", "meal-9"))

        assertTrue(joint.withWaiting(listOf(both)).days.first().meals.none { it.id == mine.id })
        assertTrue(theirs.withWaiting(listOf(both)).days.first().meals.none { it.id == "meal-9" })
        assertTrue(theirs.withWaiting(listOf(both.copy(also = null))).days.first().meals.any { it.id == "meal-9" })
    }

    /** A plan, and where what is left of its first meal with a recipe can go: the meal at lunch of its second day, of [planId]. */
    private fun leftoverApi(planId: String = plan.id): DietApiService = mockk<DietApiService>().also { api ->
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.leftoverOffer(plan.id, meal.id) } returns LeftoverOfferDto(
            planId = planId,
            date = plan.days[1].date,
            portion = LeftoverPortionDto(1.0, 500.0),
            places = listOf(LeftoverPlaceDto("lunch", "Soup", 600.0, cookedWith = emptyList())),
        )
    }

    /** The meal of the first day the leftovers are of, as the screen shows it. */
    private fun PlanDetailViewModel.shownMeal() = state.value.plan!!.days.first().meals.first { it.id == meal.id }

    @Test
    fun `what is left of a meal goes to the next day as its window says, and the plan comes back on that day`() {
        val api = leftoverApi()
        val sent = slot<PutLeftoverRequest>()
        coEvery { api.putLeftover(plan.id, meal.id, capture(sent)) } returns swapped
        val model = model(api)

        model.openLeftover(model.shownMeal(), plan.days.first().date)
        assertEquals(plan.days[1].date, model.state.value.leftoverWindow?.offer?.date)
        model.putLeftover("lunch", 0.5)

        assertEquals(PutLeftoverRequest(mealType = "lunch", left = 0.5), sent.captured)
        assertNull(model.state.value.leftoverWindow)
        assertEquals(PlanDetailViewModel.LeftoverWent(plan.days[1].date, "lunch", otherPlan = false), model.state.value.leftoverWent)
        assertEquals(1, model.state.value.selectedDay)

        model.leftoverWentSeen()

        assertNull(model.state.value.leftoverWent)
    }

    @Test
    fun `a leftover for both sends the other person's part, and one that went to the next plan leaves this plan on its day`() {
        val api = leftoverApi(planId = "plan-next")
        val sent = slot<PutLeftoverRequest>()
        coEvery { api.putLeftover(plan.id, meal.id, capture(sent)) } returns swapped
        val model = model(api)

        model.openLeftover(model.shownMeal(), plan.days.first().date)
        model.putLeftover("lunch", 1.0, theirLeft = 0.25)

        assertEquals(PutLeftoverRequest(mealType = "lunch", left = 1.0, forAll = true, theirLeft = 0.25), sent.captured)
        assertEquals(PlanDetailViewModel.LeftoverWent(plan.days[1].date, "lunch", otherPlan = true), model.state.value.leftoverWent)
        assertEquals(0, model.state.value.selectedDay)
    }

    @Test
    fun `a leftover the API refuses keeps its window, which says why, and one it cannot say where to go says that`() {
        val api = leftoverApi()
        coEvery { api.putLeftover(plan.id, meal.id, any()) } throws refused(409, "LEFTOVER_NO_PLACE")
        val model = model(api)

        model.openLeftover(model.shownMeal(), plan.days.first().date)
        model.putLeftover("lunch", 1.0)

        val window = model.state.value.leftoverWindow!!
        assertEquals("LEFTOVER_NO_PLACE", (window.error as ApiException).code)
        assertFalse(window.sending)

        coEvery { api.leftoverOffer(plan.id, meal.id) } throws refused(409, "LEFTOVER_NO_DAY")
        model.leftoverClosed()
        model.openLeftover(model.shownMeal(), plan.days.first().date)

        assertNull(model.state.value.leftoverWindow?.offer)
        assertEquals("LEFTOVER_NO_DAY", (model.state.value.leftoverWindow?.error as ApiException).code)
    }

    @Test
    fun `a leftover answered once its window was put away leaves the window of another as it is`() {
        val api = leftoverApi()
        val asked = List(2) { CompletableDeferred<RebalanceResultDto>() }
        val answers = asked.toMutableList()
        coEvery { api.putLeftover(plan.id, meal.id, any()) } coAnswers { answers.removeAt(0).await() }
        coEvery { api.leftoverOffer(plan.id, meal.id, true) } coAnswers { awaitCancellation() }
        val model = model(api)
        val date = plan.days.first().date

        model.openLeftover(model.shownMeal(), date)
        model.putLeftover("lunch", 1.0)
        model.leftoverClosed()
        model.openLeftover(model.shownMeal(), date, fromPot = true)
        asked[0].complete(swapped)
        assertEquals(true, model.state.value.leftoverWindow?.fromPot)

        model.leftoverClosed()
        model.openLeftover(plan.toDomain().days.first().meals.first { it.id == meal.id }, date)
        model.putLeftover("lunch", 1.0)
        model.leftoverClosed()
        model.openLeftover(plan.toDomain().days.first().meals.first { it.id == meal.id }, date, fromPot = true)
        asked[1].completeExceptionally(refused(409, "LEFTOVER_NO_PLACE"))
        assertNull(model.state.value.leftoverWindow?.error)
        assertEquals("LEFTOVER_NO_PLACE", (model.state.value.error as ApiException).code)
    }

    @Test
    fun `a leftover is undone as asked, for both or for one, and the question is put away`() {
        val api = leftoverApi()
        coEvery { api.undoLeftover(plan.id, meal.id, any()) } returns swapped
        val model = model(api)

        model.askUndoLeftover(model.shownMeal())
        model.undoLeftover(forAll = true)

        coVerify { api.undoLeftover(plan.id, meal.id, true) }
        assertNull(model.state.value.undoingLeftover)

        model.askUndoLeftover(model.shownMeal())
        model.undoLeftover(forAll = false)

        coVerify { api.undoLeftover(plan.id, meal.id, null) }
    }

    // ── What eating takes off the pantry ────────────────────────────────

    private val oats = EatenFromPantryDto("oats", "Rolled oats", DisplayAmountDto(60.0, "g"), DisplayAmountDto(500.0, "g"), DisplayAmountDto(60.0, "g"))

    @Test
    fun `a meal marked eaten asks, once the server has the mark, what eating it takes off the pantry, and its mark taken back what to give back, each only on a press`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(plan.id, meal.id, any()) } returns swapped
        coEvery { api.mealPantry(plan.id, meal.id) } returns EatenPantryDto("Ala", offer = listOf(oats))
        coEvery { api.takeMealPantry(plan.id, meal.id) } just runs
        coEvery { api.returnMealPantry(plan.id, meal.id) } just runs
        val model = model(api, pantry = PantryRepository(api, json, changeQueue()))

        model.setEaten(meal.id, true)

        val window = model.pantryWindow.value!!
        assertEquals(PantryQuestion.TAKE, window.question)
        assertEquals(
            listOf(EatenFood("oats", "Rolled oats", ShownAmount(60.0, "g"), ShownAmount(500.0, "g"), ShownAmount(60.0, "g"))),
            window.foods(window.pantries.single()),
        )
        coVerify(exactly = 0) { api.takeMealPantry(any(), any()) }
        model.confirmPantry()
        coVerify(exactly = 1) { api.takeMealPantry(plan.id, meal.id) }
        assertNull(model.pantryWindow.value)

        coEvery { api.mealPantry(plan.id, meal.id) } returns EatenPantryDto("Ala", taken = listOf(oats))
        model.setEaten(meal.id, false)

        assertEquals(PantryQuestion.GIVE_BACK, model.pantryWindow.value!!.question)
        coVerify(exactly = 0) { api.returnMealPantry(any(), any()) }
        model.confirmPantry()
        coVerify(exactly = 1) { api.returnMealPantry(plan.id, meal.id) }
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `a mark kept to be sent asks nothing of the pantry`() {
        val api = mockk<DietApiService>()
        coEvery { api.mealPlan(plan.id) } returns plan
        coEvery { api.setMealEaten(plan.id, meal.id, any()) } throws IOException("no network")
        val model = model(api, pantry = PantryRepository(api, json, changeQueue()))

        model.setEaten(meal.id, true)

        assertTrue(model.state.value.offline)
        coVerify(exactly = 0) { api.mealPantry(any(), any()) }
        assertNull(model.pantryWindow.value)
    }

    @Test
    fun `a meal both people ate, marked for both, asks of both portions at once and takes both on one press, and marked for one, of that one's alone`() {
        val api = mockk<DietApiService>()
        val first = plan.days.first()
        val joint = plan.copy(
            days = plan.days.map { day ->
                if (day != first) day else day.copy(
                    meals = day.meals.map {
                        if (it.id != meal.id) it else it.copy(
                            shared = SharedMealOfDto("shared-1", false, OtherPortionDto("meal-9", "plan-2", "Ewa", 1.0, 500.0, false), emptyList()),
                        )
                    },
                )
            },
        )
        coEvery { api.mealPlan(plan.id) } returns joint
        coEvery { api.setMealEaten(plan.id, meal.id, any()) } returns swapped.copy(plan = joint)
        coEvery { api.mealPantry(plan.id, meal.id) } returns EatenPantryDto("Ala", offer = listOf(oats))
        // What Ala's pantry lacks of her portion comes off Ewa's, and the line says so.
        val lent = oats.copy(borrowed = BorrowedFromPantryDto(DisplayAmountDto(20.0, "g"), "Ewa"))
        coEvery { api.mealPantries(plan.id, meal.id) } returns listOf(EatenPantryDto("Ala", offer = listOf(lent)), EatenPantryDto("Ewa", offer = listOf(oats)))
        coEvery { api.takeMealPantry(any(), any()) } just runs
        coEvery { api.takeMealPantries(any(), any()) } just runs
        val model = model(api, pantry = PantryRepository(api, json, changeQueue()))

        model.setEaten(meal.id, true)

        assertEquals(listOf("Ala"), model.pantryWindow.value!!.pantries.map { it.profileName })
        model.closePantry()
        coVerify(exactly = 0) { api.mealPantries(any(), any()) }

        model.setEaten(meal.id, true, forAll = true)

        val window = model.pantryWindow.value!!
        assertEquals(listOf("Ala", "Ewa"), window.pantries.map { it.profileName })
        assertEquals(Borrowed(ShownAmount(20.0, "g"), "Ewa"), window.pantries.first().offer.single().borrowed)
        coVerify(exactly = 1) { api.mealPantry(any(), any()) }
        coVerify(exactly = 0) { api.takeMealPantries(any(), any()) }
        model.confirmPantry()
        coVerify(exactly = 1) { api.takeMealPantries(plan.id, meal.id) }
        coVerify(exactly = 0) { api.takeMealPantry(any(), any()) }
        assertNull(model.pantryWindow.value)
    }
}
