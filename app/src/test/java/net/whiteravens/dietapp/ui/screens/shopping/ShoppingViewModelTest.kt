// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.ShoppingListRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.ListProposal
import net.whiteravens.dietapp.domain.ListProposals
import net.whiteravens.dietapp.domain.MealPlanPage
import net.whiteravens.dietapp.domain.MealPlanSummary
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.SessionUser
import net.whiteravens.dietapp.domain.ShoppingGroup
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.domain.ShoppingList
import net.whiteravens.dietapp.testing.changeQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The shopping lists of a plan as the screen keeps them: made for some days, made again, chosen among and deleted. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModelTest {
    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun list(id: String, from: String, to: String, made: String) =
        ShoppingList(id, "plan", from, to, emptyList(), 0.0, stale = false, createdAt = "2026-10-${made}T08:00:00.000Z", syncedAt = null)

    /** The plan's lists as the API has them, the newest first: one for the first three days, one for two days later on. */
    private val early = list("early", "2026-10-13", "2026-10-15", made = "12")
    private val later = list("later", "2026-10-18", "2026-10-19", made = "11")

    private val users = mockk<UserRepository>().also {
        coEvery { it.profiles() } returns listOf(Profile("ada", "Ada", "balanced", 3, 70.0, null))
        every { it.aiModeChanges } returns emptyFlow()
    }
    init {
        coEvery { users.profilesOrKept() } coAnswers { users.profiles() }
    }

    private val plans = mockk<MealPlanRepository>().also {
        coEvery { it.cachedPlans(any()) } returns null
        coEvery { it.plans(any(), any()) } returns
            MealPlanPage(listOf(MealPlanSummary("plan", "2026-10-13", 7, "balanced", Nutrition(2000.0, 100.0, 70.0, 220.0), 0.4, false)), 1, 1, null)
    }
    private val lists = mockk<ShoppingListRepository>().also {
        coEvery { it.cachedForPlan("plan") } returns emptyList()
        coEvery { it.refreshForPlan("plan") } returns listOf(early, later)
    }

    @Test
    fun `opens on the list a link names, of the profile and the plan it names`() {
        coEvery { users.profiles() } returns listOf(
            Profile("ada", "Ada", "balanced", 3, 70.0, null),
            Profile("ola", "Ola", "balanced", 3, 60.0, null),
        )
        coEvery { plans.plans("ola", any()) } returns MealPlanPage(
            listOf(
                MealPlanSummary("other", "2026-10-20", 7, "balanced", Nutrition(2000.0, 100.0, 70.0, 220.0), 0.4, false),
                MealPlanSummary("plan", "2026-10-13", 7, "balanced", Nutrition(2000.0, 100.0, 70.0, 220.0), 0.4, false),
            ),
            1,
            1,
            null,
        )
        coEvery { lists.cachedForPlan(any()) } returns emptyList()
        coEvery { lists.refreshForPlan("other") } returns emptyList()
        val linked = SavedStateHandle(mapOf("profileId" to "ola", "planId" to "plan", "listId" to "later"))

        val model = ShoppingViewModel(linked, users, plans, lists, changeQueue())

        assertEquals("ola", model.state.value.selectedProfileId)
        assertEquals("plan", model.state.value.selectedPlanId)
        // The newest list is shown where none is named (`early`, made last): here the older one, named.
        assertEquals(later, model.state.value.list)
    }

    @Test
    fun `a link from a plan made together asks once for the household list of both plans, the plan it names chosen`() {
        val linked = SavedStateHandle(mapOf("profileId" to "ada", "planId" to "plan", "together" to true))

        val model = ShoppingViewModel(linked, users, plans, lists, changeQueue())

        assertEquals("plan", model.state.value.selectedPlanId)
        assertTrue(model.state.value.togetherAsked)
        model.togetherProposed()
        assertFalse(model.state.value.togetherAsked)
        // Read again, the screen asks nothing more.
        model.load()
        assertFalse(model.state.value.togetherAsked)

        // A link that does not ask for it, or no link, asks nothing.
        assertFalse(ShoppingViewModel(SavedStateHandle(mapOf("profileId" to "ada", "planId" to "plan")), users, plans, lists, changeQueue()).state.value.togetherAsked)
        assertFalse(ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue()).state.value.togetherAsked)
    }

    @Test
    fun `why a list was not made is said of its own plan, and another plan chosen meanwhile can have its list made at once`() {
        fun summary(id: String) = MealPlanSummary(id, "2026-10-13", 7, "balanced", Nutrition(2000.0, 100.0, 70.0, 220.0), 0.4, false)
        coEvery { plans.plans(any(), any()) } returns MealPlanPage(listOf(summary("plan"), summary("other")), 1, 1, null)
        coEvery { lists.cachedForPlan("other") } returns emptyList()
        coEvery { lists.refreshForPlan("other") } returns emptyList()
        val refused = CompletableDeferred<ShoppingList>()
        coEvery { lists.generate("plan", null, null) } coAnswers { refused.await() }
        val made = list("made", "2026-10-13", "2026-10-19", made = "13").copy(planId = "other")
        coEvery { lists.generate("other", null, null) } returns made
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        model.generate()

        model.selectPlan("other")
        assertFalse(model.state.value.generating)
        model.generate()
        assertEquals(listOf(made), model.state.value.lists)
        refused.completeExceptionally(ApiException(503, "UNAVAILABLE", "No."))

        assertNull(model.state.value.error)
        assertEquals(listOf(made), model.state.value.lists)
    }

    @Test
    fun `a list made for some days stands in the place of the lists that share a day with it, and is the one shown`() {
        val made = list("made", "2026-10-14", "2026-10-16", made = "13")
        coEvery { lists.generate("plan", "2026-10-14", "2026-10-16") } returns made
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())

        assertEquals(early, model.state.value.list)

        model.generate("2026-10-14", "2026-10-16")

        assertEquals(listOf(made, later), model.state.value.lists)
        assertEquals(made, model.state.value.list)
    }

    @Test
    fun `the lists of a plan deleted elsewhere leave the screen, the copies shown first with them`() {
        coEvery { lists.cachedForPlan("plan") } returns listOf(early, later)
        coEvery { lists.refreshForPlan("plan") } throws ApiException(404, "PLAN_NOT_FOUND", "Meal plan not found.")

        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())

        assertEquals(emptyList<ShoppingList>(), model.state.value.lists)
        assertEquals("PLAN_NOT_FOUND", (model.state.value.readError as ApiException).code)
        assertNull(model.state.value.error)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `lists that cannot be read are said with a way to read them again, apart from a list that could not be made`() {
        val refused = ApiException(500, "INTERNAL_ERROR", "Something went wrong.")
        coEvery { lists.refreshForPlan("plan") } throws refused
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        assertEquals(refused, model.state.value.readError)

        coEvery { lists.refreshForPlan("plan") } returns listOf(early, later)
        model.retry()

        assertNull(model.state.value.readError)
        assertEquals(listOf(early, later), model.state.value.lists)

        coEvery { lists.generate(any(), any(), any()) } throws refused
        model.generate()

        assertEquals(refused, model.state.value.error)
        assertNull(model.state.value.readError)
        model.failureSeen()
        assertNull(model.state.value.error)
        assertEquals(listOf(early, later), model.state.value.lists)
    }

    @Test
    fun `a row changed while the lists were read again keeps its change, the older answer left aside`() {
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        val answer = CompletableDeferred<Unit>()
        coEvery { lists.refreshForPlan("plan") } coAnswers {
            answer.await()
            listOf(early, later)
        }
        val ticked = early.copy(totalEstimatedCalories = 1.0)
        coEvery { lists.change("early", "row", RowChange(checked = true)) } returns Submitted.Sent(ticked)

        model.pull()
        model.change("row", RowChange(checked = true))
        answer.complete(Unit)

        assertEquals(listOf(ticked, later), model.state.value.lists)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `the lists read again before the first answer for their plan came are those of the later answer`() {
        val (first, later) = CompletableDeferred<List<ShoppingList>>() to CompletableDeferred<List<ShoppingList>>()
        val asked = ArrayDeque(listOf(first, later))
        coEvery { lists.cachedForPlan("plan") } returns listOf(early)
        coEvery { lists.refreshForPlan("plan") } coAnswers { asked.removeFirst().await() }
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        assertEquals(listOf(early), model.state.value.lists)

        model.shownAgain(cameToTheFront = false)
        val renamed = early.copy(totalEstimatedCalories = 1.0)
        first.complete(listOf(early))
        later.complete(listOf(renamed))

        assertEquals(listOf(renamed), model.state.value.lists)
    }

    @Test
    fun `the lists read again while an earlier read of them is on its way are those of the later answer`() {
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        val (first, later) = CompletableDeferred<List<ShoppingList>>() to CompletableDeferred<List<ShoppingList>>()
        val asked = ArrayDeque(listOf(first, later))
        coEvery { lists.refreshForPlan("plan") } coAnswers { asked.removeFirst().await() }

        repeat(2) { model.shownAgain(cameToTheFront = false) }
        val renamed = early.copy(totalEstimatedCalories = 1.0)
        first.complete(listOf(early))
        later.complete(listOf(renamed))

        assertEquals(listOf(renamed), model.state.value.lists)
    }

    @Test
    fun `read again, a plan the profile no longer has gives way to its newest, whose lists are read`() {
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        val newer = MealPlanSummary("newer", "2026-10-20", 7, "balanced", Nutrition(2000.0, 100.0, 70.0, 220.0), 0.4, false)
        coEvery { plans.plans(any(), any()) } returns MealPlanPage(listOf(newer), 1, 1, null)
        coEvery { lists.cachedForPlan("newer") } returns emptyList()
        coEvery { lists.refreshForPlan("newer") } returns listOf(later.copy(id = "of-newer", planId = "newer"))

        model.shownAgain(cameToTheFront = false)

        assertEquals("newer", model.state.value.selectedPlanId)
        assertEquals(listOf("of-newer"), model.state.value.lists.map { it.id })
    }

    @Test
    fun `a profile made elsewhere is there with its plan's lists once the screen is shown again, which says until then that there is none`() {
        val ada = runBlocking { users.profiles() }.single()
        coEvery { users.profiles() } returns emptyList()
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        assertNull(model.state.value.selectedProfileId)

        val found = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { found.await() }
        model.pull()
        assertFalse(model.state.value.loading)
        assertTrue(model.state.value.pulled)
        found.complete(listOf(ada))

        assertEquals("ada", model.state.value.selectedProfileId)
        assertEquals(early, model.state.value.list)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `shown again, the profile shown stays beside one made since, stays where none can be read, and deleted elsewhere gives way to the first, or to none`() {
        val ada = Profile("ada", "Ada", "balanced", 3, 70.0, null)
        val bo = Profile("bo", "Bo", "vegan", 4, 70.0, null)
        val cy = Profile("cy", "Cy", "balanced", 3, 70.0, null)
        coEvery { users.profiles() } returns listOf(ada, bo)
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        model.selectProfile("bo")

        coEvery { users.profiles() } returns listOf(ada, bo, cy)
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada, bo, cy), model.state.value.profiles)
        assertEquals("bo", model.state.value.selectedProfileId)

        coEvery { users.profiles() } throws IOException("no network")
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada, bo, cy), model.state.value.profiles)
        assertEquals("bo", model.state.value.selectedProfileId)

        // The plans of a profile the account no longer has are refused first, and the profiles answer after them.
        val left = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { left.await() }
        coEvery { plans.plans("bo", any()) } throws ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        model.shownAgain(cameToTheFront = false)
        left.complete(listOf(ada, cy))
        assertEquals("ada", model.state.value.selectedProfileId)
        assertEquals(early, model.state.value.list)
        assertNull(model.state.value.readError)

        coEvery { users.profiles() } returns emptyList()
        model.shownAgain(cameToTheFront = false)
        assertNull(model.state.value.selectedProfileId)
        assertEquals(emptyList<MealPlanSummary>(), model.state.value.plans)
        assertNull(model.state.value.list)
    }

    @Test
    fun `a list the plan changed under is made again for its own days`() {
        coEvery { lists.generate("plan", later.fromDate, later.toDate) } returns later.copy(id = "again", createdAt = "2026-10-13T09:00:00.000Z")
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        model.selectList(later.id)

        model.update(later)

        coVerify { lists.generate("plan", "2026-10-18", "2026-10-19") }
        assertEquals(listOf("again", "early"), model.state.value.lists.map { it.id })
        assertEquals("again", model.state.value.list?.id)
    }

    @Test
    fun `a deleted list goes, and the newest list left is shown`() {
        coEvery { lists.delete(any()) } just runs
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())
        model.selectList(later.id)

        model.delete(later.id)

        coVerify { lists.delete("later") }
        assertEquals(listOf(early), model.state.value.lists)
        assertEquals(early, model.state.value.list)
    }

    @Test
    fun `what a list could do without is kept with the list it was asked of, and weighed only on an account with a model`() {
        val found = ListProposals(listOf(ListProposal.Leftover("Feta", "g", 80, 200.0, null)), weighed = false, fallbackReason = null)
        coEvery { users.me() } returns SessionUser("u", "ala@example.test", "Ala", true, "en", aiMode = "none")
        coEvery { lists.proposals(any(), any()) } returns found
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, changeQueue())

        model.findProposals(weigh = true)

        coVerify { lists.proposals("early", weigh = false) }
        assertEquals(found, model.state.value.shownProposals)

        model.selectList(later.id)

        assertNull(model.state.value.shownProposals)

        model.selectList(early.id)

        assertEquals(found, model.state.value.shownProposals)
    }

    @Test
    fun `a row changed without a network is shown changed and waiting, the screen offline, and the list read again from its copy once the change is sent`() {
        val bread = ShoppingItem("bread", "Bread", 400.0, 400.0, "g", "slice", 0.0, null, null, 1000.0, null, checked = false)
        val withBread = early.copy(groups = listOf(ShoppingGroup("bakery", listOf(bread), 1000.0)))
        coEvery { lists.refreshForPlan("plan") } returns listOf(withBread, later)
        val queue = changeQueue()
        // The repository keeps the change, as it does without a network.
        coEvery { lists.change("early", "bread", RowChange(checked = true, have = 400.0)) } coAnswers {
            queue.submit(QueuedChange.ShoppingRow("early", "bread", checked = true, have = 400.0)) { throw IOException("no network") }
        }
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, queue)

        model.change("bread", RowChange(checked = true, have = 400.0))

        val shown = model.state.value.shown!!.groups.single().items.single()
        assertTrue(shown.checked)
        assertEquals(400.0, shown.purchasedQuantity)
        assertEquals(setOf("bread"), model.state.value.waitingItems)
        assertTrue(model.state.value.offline)
        // What was read stays as read.
        assertFalse(model.state.value.list!!.groups.single().items.single().checked)

        val answered = withBread.copy(groups = listOf(ShoppingGroup("bakery", listOf(bread.copy(checked = true, purchasedQuantity = 400.0, toBuyQuantity = 0.0)), 1000.0)))
        coEvery { lists.cached("early") } returns answered
        runBlocking { queue.drain { } }

        assertEquals(answered, model.state.value.list)
        assertEquals(emptySet<String>(), model.state.value.waitingItems)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `a row changed without a network is shown changed and waiting on the next start as well, the queue heard before the profiles are read`() {
        val bread = ShoppingItem("bread", "Bread", 400.0, 400.0, "g", "slice", 0.0, null, null, 1000.0, null, checked = false)
        coEvery { lists.refreshForPlan("plan") } returns listOf(early.copy(groups = listOf(ShoppingGroup("bakery", listOf(bread), 1000.0))), later)
        val queue = changeQueue()
        runBlocking { queue.submit(QueuedChange.ShoppingRow("early", "bread", checked = true)) { throw IOException("no network") } }
        val profiles = runBlocking { users.profiles() }
        val read = CompletableDeferred<Unit>()
        coEvery { users.profilesOrKept() } coAnswers {
            read.await()
            profiles
        }
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, queue)

        read.complete(Unit)

        assertTrue(model.state.value.shown!!.groups.single().items.single().checked)
        assertEquals(setOf("bread"), model.state.value.waitingItems)
    }

    @Test
    fun `a row changed while another change waits is kept behind it, and the screen is not said to be offline`() {
        val queue = changeQueue()
        runBlocking { queue.submit(QueuedChange.ShoppingRow("later", "milk", checked = true)) { throw IOException("no network") } }
        coEvery { lists.change("early", "bread", RowChange(checked = true)) } coAnswers {
            queue.submit(QueuedChange.ShoppingRow("early", "bread", checked = true)) { error("sent before the change waiting") }
        }
        val model = ShoppingViewModel(SavedStateHandle(), users, plans, lists, queue)

        model.change("bread", RowChange(checked = true))

        assertEquals(setOf("bread"), model.state.value.waitingItems)
        assertFalse(model.state.value.offline)
    }

    @Test
    fun `everything bought is cleared by a nought over the list read, as the server clears it, and a change of another list is not shown`() {
        val bread = ShoppingItem("bread", "Bread", 400.0, 0.0, "g", "slice", 0.0, 400.0, null, 1000.0, null, checked = true)
        val read = early.copy(groups = listOf(ShoppingGroup("bakery", listOf(bread), 1000.0)))

        val shown = read.withWaiting(
            listOf(
                QueuedChange.ShoppingRow("early", "bread", checked = false, have = 0.0),
                QueuedChange.ShoppingRow("later", "bread", atHome = 100.0),
            ),
        ).groups.single().items.single()

        assertFalse(shown.checked)
        assertNull(shown.purchasedQuantity)
        assertEquals(0.0, shown.atHome, 0.0)
    }
}
