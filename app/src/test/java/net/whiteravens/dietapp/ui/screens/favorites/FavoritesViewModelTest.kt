// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.favorites

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.FavoriteRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.FavoriteFilter
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.testing.HeldChanges
import net.whiteravens.dietapp.testing.changeQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** A profile's marked recipes as the screen keeps them: narrowed, in order, and each mark changed or taken off where it is shown. */
@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModelTest {
    private val main = UnconfinedTestDispatcher()

    /** The application's scope, which outlives a screen: where a removal still held when the model is cleared is sent. */
    private val application = CoroutineScope(main)

    @Before
    fun mainThread() = Dispatchers.setMain(main)

    @After
    fun reset() = Dispatchers.resetMain()

    private val oats = MarkedRecipe("oats", "Oats", listOf("breakfast"), "favorite", emptyList(), tags = listOf("quick", "cheap"), calories = 320.0)
    private val soup = MarkedRecipe("soup", "Soup", listOf("lunch"), "often", emptyList(), tags = listOf("warm"), calories = 410.0)

    private val users = mockk<UserRepository>().also {
        coEvery { it.profiles() } returns listOf(Profile("ada", "Ada", "balanced", 3, 70.0, null), Profile("bo", "Bo", "vegan", 4, 70.0, null))
    }

    private fun favorites(vararg kept: MarkedRecipe) = mockk<FavoriteRepository>().also {
        coEvery { it.marked(any(), any()) } returns kept.toList()
    }

    /** The changes made on the phone that wait to be sent: none, unless a test makes one without a network. */
    private val queue = changeQueue()

    private val offline: suspend () -> Nothing = { throw IOException("no network") }

    @Test
    fun `the first profile's marks are read, and where a filter leaves some out, every mark too for the tags to choose from`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.marked("ada", FavoriteFilter(sentiment = "often")) } returns listOf(soup)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.narrow(FavoriteFilter(sentiment = "often"))

        assertEquals("ada", model.state.value.profileId)
        assertEquals(listOf(soup), model.state.value.items)
        assertEquals(listOf("cheap", "quick", "warm"), model.state.value.tags)
        coVerify { favorites.marked("ada", FavoriteFilter()) }
    }

    @Test
    fun `another profile shows its own marks, and a tag of the first narrows nothing there`() {
        val favorites = favorites(oats, soup)
        val model = FavoritesViewModel(favorites, users, queue, application)
        model.narrow(FavoriteFilter(tag = "quick", sort = "title"))

        model.pickProfile("bo")

        assertEquals("bo", model.state.value.profileId)
        assertEquals(FavoriteFilter(sort = "title"), model.state.value.filter)
        coVerify { favorites.marked("bo", FavoriteFilter(sort = "title")) }
    }

    @Test
    fun `a profile made elsewhere is there with its marks once the screen is shown again, which says until then that there is none`() {
        coEvery { users.profiles() } returns emptyList()
        val model = FavoritesViewModel(favorites(oats), users, queue, application)
        assertNull(model.state.value.profileId)

        val found = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { found.await() }
        model.pull()
        assertFalse(model.state.value.loadingProfiles)
        assertTrue(model.state.value.pulled)
        found.complete(listOf(Profile("ada", "Ada", "balanced", 3, 70.0, null)))

        assertEquals("ada", model.state.value.profileId)
        assertEquals(listOf(oats), model.state.value.items)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `shown again, the profile shown stays beside one made since, stays where none can be read, and deleted elsewhere gives way to the first`() {
        val favorites = favorites(oats, soup)
        val model = FavoritesViewModel(favorites, users, queue, application)
        val (ada, bo) = model.state.value.profiles
        val cy = Profile("cy", "Cy", "balanced", 3, 70.0, null)
        model.pickProfile("bo")
        model.narrow(FavoriteFilter(tag = "quick"))

        coEvery { users.profiles() } returns listOf(ada, bo, cy)
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada, bo, cy), model.state.value.profiles)
        assertEquals("bo", model.state.value.profileId)

        coEvery { users.profiles() } throws IOException("no network")
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada, bo, cy), model.state.value.profiles)
        assertEquals("bo", model.state.value.profileId)

        // The marks of a profile the account no longer has are refused first, and the profiles answer after them.
        val left = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { left.await() }
        coEvery { favorites.marked("bo", any()) } throws ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        coEvery { favorites.marked("ada", FavoriteFilter()) } returns listOf(soup)
        model.shownAgain(cameToTheFront = false)
        left.complete(listOf(ada, cy))
        assertEquals("ada", model.state.value.profileId)
        assertEquals(listOf(soup), model.state.value.items)
        assertNull(model.state.value.error)
    }

    @Test
    fun `a change of a mark is shown at once and sent whole, with the tags the recipe has`() {
        val favorites = favorites(oats, soup)
        val sent = CompletableDeferred<Unit>()
        coEvery { favorites.mark("ada", "oats", "avoid", listOf("quick", "cheap")) } coAnswers {
            sent.await()
            Submitted.Sent(Unit)
        }
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.setSentiment(oats, "avoid")

        assertEquals("avoid", model.state.value.shown(oats).sentiment)
        coEvery { favorites.marked("ada", FavoriteFilter()) } returns listOf(oats.copy(sentiment = "avoid"), soup)
        sent.complete(Unit)
        assertNull(model.state.value.sending)
        assertEquals("avoid", model.state.value.items.first().sentiment)
    }

    @Test
    fun `a change the API refuses is taken back and said, and the list is read again`() {
        val favorites = favorites(oats, soup)
        val refused = ApiException(404, "RECIPE_NOT_FOUND", "Recipe not found.")
        coEvery { favorites.mark(any(), any(), any(), any()) } throws refused
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.setSentiment(oats, "often")

        assertEquals("favorite", model.state.value.shown(oats).sentiment)
        assertEquals(FavoritesViewModel.Failure.SAVE to refused, model.state.value.failed)
        coVerify(exactly = 2) { favorites.marked("ada", FavoriteFilter()) }
    }

    @Test
    fun `a tag is put on trimmed and once, up to the most a recipe holds, and one taken off is sent without it`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.mark(any(), any(), any(), any()) } returns Submitted.Sent(Unit)
        val full = oats.copy(tags = (1..FavoriteFilter.MOST_TAGS).map { "t$it" })
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.addTag(oats, " quick ")
        model.addTag(oats, "   ")
        model.addTag(full, "one more")
        model.addTag(oats, " for two ")
        model.removeTag(oats, "quick")

        coVerify(exactly = 1) { favorites.mark("ada", "oats", "favorite", listOf("quick", "cheap", "for two")) }
        coVerify(exactly = 1) { favorites.mark("ada", "oats", "favorite", listOf("cheap")) }
        coVerify(exactly = 2) { favorites.mark(any(), any(), any(), any()) }
    }

    @Test
    fun `a mark taken off leaves the list, and one the API no longer has is said and the list read again`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } returns Submitted.Sent(Unit)
        val model = FavoritesViewModel(favorites, users, queue, application)
        coEvery { favorites.marked("ada", FavoriteFilter()) } returns listOf(oats)

        model.remove(soup)

        assertEquals(listOf(oats), model.state.value.items)
        assertNull(model.state.value.failed)

        val gone = ApiException(404, "FAVORITE_NOT_FOUND", "That recipe is not marked for this profile.")
        coEvery { favorites.unmark("ada", "oats") } throws gone
        coEvery { favorites.marked("ada", FavoriteFilter()) } returns emptyList()

        model.remove(oats)

        assertEquals(FavoritesViewModel.Failure.REMOVE to gone, model.state.value.failed)
        assertEquals(emptyList<MarkedRecipe>(), model.state.value.items)
        model.failureSeen()
        assertNull(model.state.value.failed)
    }

    @Test
    fun `without a network a change of a mark is shown over it, waiting, and a mark taken off is left out, until they are sent and the list read again`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.mark("ada", "oats", "avoid", listOf("quick", "cheap")) } coAnswers {
            queue.submit(QueuedChange.Marked("ada", "oats", "avoid", listOf("quick", "cheap")), offline)
        }
        coEvery { favorites.unmark("ada", "soup") } coAnswers { queue.submit(QueuedChange.Unmarked("ada", "soup"), offline) }
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.setSentiment(oats, "avoid")
        model.remove(soup)

        assertEquals(listOf(oats), model.state.value.shownItems)
        assertEquals("avoid", model.state.value.shown(oats).sentiment)
        assertEquals(setOf("oats"), model.state.value.waitingRecipes)
        assertTrue(model.state.value.offline)
        // What was read stays as read, and is not read again without a network.
        assertEquals(listOf(oats, soup), model.state.value.items)
        coVerify(exactly = 1) { favorites.marked("ada", FavoriteFilter()) }

        coEvery { favorites.marked("ada", FavoriteFilter()) } returns listOf(oats.copy(sentiment = "avoid"))
        runBlocking { queue.drain { } }

        assertEquals(listOf(oats.copy(sentiment = "avoid")), model.state.value.shownItems)
        assertEquals(emptySet<String>(), model.state.value.waitingRecipes)
        assertFalse(model.state.value.offline)
    }

    // ── A mark taken off, held to be taken back ─────────────────────────

    @Test
    fun `a mark taken off is gone at once and sent once the moments to take it back are over`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } returns Submitted.Sent(Unit)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(soup, after = 6_000)

        assertEquals("soup", model.removedLater.value?.item?.recipeId)
        coVerify(exactly = 0) { favorites.unmark(any(), any()) }
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()
        coVerify(exactly = 1) { favorites.unmark("ada", "soup") }
        assertNull(model.removedLater.value)
    }

    @Test
    fun `a mark taken off and taken back is never sent`() {
        val favorites = favorites(oats, soup)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(soup, after = 6_000)
        model.keepRemoved()
        main.scheduler.advanceTimeBy(12_000)
        main.scheduler.runCurrent()

        assertNull(model.removedLater.value)
        coVerify(exactly = 0) { favorites.unmark(any(), any()) }
    }

    @Test
    fun `a mark still held when the screen is closed is sent all the same`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } returns Submitted.Sent(Unit)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(soup, after = 6_000)
        model.javaClass.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(model)
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { favorites.unmark("ada", "soup") }
    }

    @Test
    fun `marks taken off one after another while the first is answered are all sent, in turn`() {
        val favorites = favorites(oats, soup)
        val answer = CompletableDeferred<Unit>()
        coEvery { favorites.unmark("ada", any()) } coAnswers { answer.await(); Submitted.Sent(Unit) }
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(oats, after = 6_000)
        model.remove(soup, after = 6_000)
        model.remove(oats.copy(recipeId = "rice", title = "Rice"), after = 6_000)
        coVerify(exactly = 1) { favorites.unmark("ada", "oats") }
        coVerify(exactly = 0) { favorites.unmark("ada", "soup") }
        answer.complete(Unit)
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        listOf("oats", "soup", "rice").forEach { coVerify(exactly = 1) { favorites.unmark("ada", it) } }
    }

    @Test
    fun `a mark goes from the profile it was taken off for, whichever is chosen when it is sent`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } returns Submitted.Sent(Unit)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(soup, after = 6_000)
        model.pickProfile("bo")
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        coVerify(exactly = 1) { favorites.unmark("ada", "soup") }
        coVerify(exactly = 0) { favorites.unmark("bo", any()) }
    }

    @Test
    fun `nothing is marked once the marks are read and none is there, whatever the filters were left at, and they ask for nothing then`() {
        val none = favorites()
        coEvery { none.marked("ada", any()) } answers { listOf(oats, soup).filter { secondArg<FavoriteFilter>().sentiment in setOf(null, it.sentiment) } }
        val model = FavoritesViewModel(none, users, queue, application)
        assertFalse(model.state.value.nothingMarked)

        // A filter that leaves none of the marks is no sign that there are none.
        model.narrow(FavoriteFilter(sentiment = "avoid"))
        assertEquals(emptyList<MarkedRecipe>(), model.state.value.items)
        assertFalse(model.state.value.nothingMarked)

        // The other profile marked nothing: it is told so, the filter still as it was left.
        model.pickProfile("bo")
        assertTrue(model.state.value.filter.narrowed)
        assertTrue(model.state.value.nothingMarked)
    }

    @Test
    fun `a tag the last recipe that had it has lost narrows nothing, and the list is read again without it`() {
        val kept = mutableListOf(oats, soup)
        val favorites = favorites()
        coEvery { favorites.marked("ada", any()) } answers { kept.filter { secondArg<FavoriteFilter>().tag in setOf<String?>(null) + it.tags } }
        coEvery { favorites.mark("ada", "soup", "often", emptyList()) } answers {
            kept[1] = soup.copy(tags = emptyList())
            Submitted.Sent(Unit)
        }
        val model = FavoritesViewModel(favorites, users, queue, application)
        model.narrow(FavoriteFilter(tag = "warm", sort = "title"))
        assertEquals(listOf(soup), model.state.value.items)

        model.removeTag(soup, "warm")

        assertEquals(FavoriteFilter(sort = "title"), model.state.value.filter)
        assertEquals(listOf(oats, kept[1]), model.state.value.items)
        assertEquals(listOf("cheap", "quick"), model.state.value.tags)
        assertFalse(model.state.value.loading)
    }

    @Test
    fun `a mark taken off for one profile leaves another profile's mark of the same recipe in its list`() {
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } returns Submitted.Sent(Unit)
        val model = FavoritesViewModel(favorites, users, queue, application)

        model.remove(soup, after = 6_000)
        model.pickProfile("bo")
        assertEquals(setOf<Any>("ada" to "soup"), model.hidden.value)

        // The list cannot be read again as the removal is sent: what is shown of it is what stays.
        coEvery { favorites.marked(any(), any()) } throws IOException("no network")
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        coVerify { favorites.unmark("ada", "soup") }
        assertEquals(listOf(oats, soup), model.state.value.items)
        assertEquals(2, model.state.value.marks)
        assertTrue(model.hidden.value.isEmpty())
    }

    @Test
    fun `a mark taken off without a network stays out of sight until the changes waiting say so`() {
        val held = HeldChanges()
        val heldQueue = changeQueue(held)
        val favorites = favorites(oats, soup)
        coEvery { favorites.unmark("ada", "soup") } coAnswers { heldQueue.submit(QueuedChange.Unmarked("ada", "soup"), offline) }
        val model = FavoritesViewModel(favorites, users, heldQueue, application)
        held.open.value = false

        model.remove(soup, after = 6_000)
        main.scheduler.advanceTimeBy(6_000)
        main.scheduler.runCurrent()

        // Kept to be sent, and the queue has not said it waits yet: the list still holds it, and it is not shown.
        assertTrue(model.state.value.shownItems.any { it.recipeId == "soup" })
        assertTrue(("ada" to "soup") in model.hidden.value)
        held.open.value = true
        assertEquals(listOf("oats"), model.state.value.shownItems.map { it.recipeId })
        assertTrue(model.hidden.value.isEmpty())
    }
}
