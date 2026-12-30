// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.testing.refusal
import net.whiteravens.dietapp.testing.speaking
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.RecipeFilter
import net.whiteravens.dietapp.domain.RecipePage
import net.whiteravens.dietapp.domain.SessionUser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The recipe library as the screen keeps it: narrowed, a page at a time, and one's own recipes with what can be done with them. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecipesViewModelTest {
    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun recipe(id: String) =
        Recipe(id, id, "", 2, listOf("lunch"), emptyList(), emptyList(), emptyList(), 10, 10, "easy", Nutrition(500.0, 30.0, 20.0, 50.0), byModel = null, cuisine = null, allergens = emptyList(), source = null, own = false, fromSwap = false, submitted = false)

    private val users = mockk<UserRepository>().also {
        coEvery { it.profiles() } returns listOf(Profile("ada", "Ada", "balanced", 3, 70.0, null))
        coEvery { it.me() } throws IOException("not asked here")
        every { it.aiModeChanges } returns emptyFlow()
    }
    private val profiles = mockk<ProfileRepository>()
    /** The instance as the screens ask it: one that names nothing. */
    private val server = mockk<ServerRepository>().also { every { it.rules } returns MutableStateFlow<InstanceRules?>(null) }

    @Test
    fun `a search cancelled by the next one leaves no error on the screen`() {
        val recipes = mockk<RecipeRepository>()
        val first = CompletableDeferred<RecipePage>()
        val second = CompletableDeferred<RecipePage>()
        val answers = mutableListOf(first, second)
        coEvery { recipes.search(any(), any()) } coAnswers { answers.removeAt(0).await() }

        val model = RecipesViewModel(recipes, users, profiles, server)
        model.retry()
        assertNull(model.state.value.error)

        second.complete(RecipePage(emptyList(), 1, 0))

        assertFalse(model.state.value.loading)
        assertNull(model.state.value.error)
    }

    @Test
    fun `a page or a pull on its way is waited for no longer once the library is narrowed, and the next page can be read`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup")), 1, 2)
        coEvery { recipes.search(any(), 2) } coAnswers { awaitCancellation() }
        val model = RecipesViewModel(recipes, users, profiles, server)
        model.loadMore()
        assertTrue(model.state.value.loadingMore)

        model.narrow(RecipeFilter(dietType = "vegan"))
        assertFalse(model.state.value.loadingMore)
        coEvery { recipes.search(any(), 2) } returns RecipePage(listOf(recipe("stew")), 2, 2)
        model.loadMore()
        assertEquals(listOf("soup", "stew"), model.state.value.items.map { it.id })

        coEvery { recipes.search(any(), any()) } coAnswers { awaitCancellation() }
        model.pull()
        assertTrue(model.state.value.pulled)
        coEvery { recipes.search(any(), any()) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        model.narrow(RecipeFilter(dietType = "keto"))
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `a profile made since the list was last shown is there when it is shown again, and stays where it cannot be read`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        coEvery { users.profiles() } throws IOException("not yet")
        val model = RecipesViewModel(recipes, users, profiles, server)
        assertNull("Until they are read, whether there is one is not known", model.state.value.profiles)

        coEvery { users.profiles() } returns emptyList()
        model.shownAgain(cameToTheFront = false)
        assertEquals(emptyList<Profile>(), model.state.value.profiles)

        val ada = Profile("ada", "Ada", "balanced", 3, 70.0, null)
        coEvery { users.profiles() } returns listOf(ada)
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada), model.state.value.profiles)
        assertEquals("ada", model.state.value.filter.profileId)

        coEvery { users.profiles() } throws IOException("no network")
        model.shownAgain(cameToTheFront = false)
        assertEquals(listOf(ada), model.state.value.profiles)
    }

    @Test
    fun `the recipes read again as the first profile is found are shown, and what a profile deleted elsewhere narrowed is read without`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        coEvery { users.profiles() } returns emptyList()
        val model = RecipesViewModel(recipes, users, profiles, server)

        val found = CompletableDeferred<List<Profile>>()
        val read = CompletableDeferred<RecipePage>()
        coEvery { users.profiles() } coAnswers { found.await() }
        coEvery { recipes.search(any(), any()) } coAnswers { read.await() }
        model.shownAgain(cameToTheFront = false)
        // The profiles answer first, while the recipes are still being read.
        found.complete(listOf(Profile("ada", "Ada", "balanced", 3, 70.0, null)))
        read.complete(RecipePage(listOf(recipe("soup"), recipe("stew")), 1, 1))
        assertEquals("ada", model.state.value.filter.profileId)
        assertEquals(listOf("soup", "stew"), model.state.value.items.map { it.id })

        model.narrow(RecipeFilter(dietType = "vegan", marked = "often", favoriteIngredients = true, profileId = "ada"))
        // What a profile the account no longer has narrows is refused first, and the profiles answer after it.
        val left = CompletableDeferred<List<Profile>>()
        coEvery { users.profiles() } coAnswers { left.await() }
        coEvery { recipes.search(any(), any()) } throws ApiException(404, "PROFILE_NOT_FOUND", "Profile not found.")
        coEvery { recipes.search(RecipeFilter(dietType = "vegan", profileId = "bo"), 1) } returns RecipePage(listOf(recipe("stew")), 1, 1)
        model.shownAgain(cameToTheFront = false)
        left.complete(listOf(Profile("bo", "Bo", "vegan", 4, 70.0, null)))

        assertEquals(RecipeFilter(dietType = "vegan", profileId = "bo"), model.state.value.filter)
        assertEquals(listOf("stew"), model.state.value.items.map { it.id })
        assertNull(model.state.value.error)
    }

    @Test
    fun `pulled down, every page shown is read again and put in the place of what was shown, so that the list keeps its place`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup")), 1, 3)
        coEvery { recipes.search(any(), 2) } returns RecipePage(listOf(recipe("stew")), 2, 3)
        val model = RecipesViewModel(recipes, users, profiles, server)
        model.loadMore()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup again")), 1, 3)
        coEvery { recipes.search(any(), 2) } returns RecipePage(listOf(recipe("stew again")), 2, 3)

        model.pull()

        assertEquals(listOf("soup again", "stew again"), model.state.value.items.map { it.id })
        assertEquals(2, model.state.value.page)
        assertTrue(model.state.value.hasMore)
        assertFalse(model.state.value.pulled)
        coVerify(exactly = 0) { recipes.search(any(), 3) }
    }

    @Test
    fun `a next page that cannot be read is said apart from the list, which stays, and asked for again it is the same page`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup")), 1, 2)
        val refused = ApiException(500, "INTERNAL_ERROR", "Something went wrong.")
        coEvery { recipes.search(any(), 2) } throws refused
        val model = RecipesViewModel(recipes, users, profiles, server)

        model.loadMore()

        assertEquals(refused, model.state.value.moreError)
        assertNull(model.state.value.error)
        assertEquals(listOf("soup"), model.state.value.items.map { it.id })

        coEvery { recipes.search(any(), 2) } returns RecipePage(listOf(recipe("stew")), 2, 2)
        model.loadMore()

        assertNull(model.state.value.moreError)
        assertEquals(listOf("soup", "stew"), model.state.value.items.map { it.id })
        coVerify(exactly = 1) { recipes.search(any(), 1) }
    }

    @Test
    fun `pulled down while a page cannot be read, the list stays as it was`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        val model = RecipesViewModel(recipes, users, profiles, server)
        coEvery { recipes.search(any(), 1) } throws IOException("no network")

        model.pull()

        assertEquals(listOf("soup"), model.state.value.items.map { it.id })
        assertNull(model.state.value.error)
        assertFalse(model.state.value.pulled)
    }

    @Test
    fun `the library narrowed is asked for from its first page with the profile's marks, and cleared it keeps the words and the profile`() {
        val recipes = mockk<RecipeRepository>()
        val asked = mutableListOf<RecipeFilter>()
        coEvery { recipes.search(capture(asked), 1) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        val model = RecipesViewModel(recipes, users, profiles, server)

        model.narrow(RecipeFilter(dietType = "vegan", marked = "often", profileId = "ada"))
        model.clearFilters()

        assertEquals(RecipeFilter(dietType = "vegan", marked = "often", profileId = "ada"), asked[1])
        assertEquals(RecipeFilter(profileId = "ada"), asked.last())
        assertEquals(listOf("soup"), model.state.value.items.map { it.id })
    }

    @Test
    fun `the ingredients the library is narrowed by are named in the language the application went over to, asked for until they are read and no more`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        val model = speaking("en") { RecipesViewModel(recipes, users, profiles, server) }
        model.narrow(RecipeFilter(ingredients = listOf(IngredientChoice("leek", "Leek", "vegetables")), profileId = "ada"))
        speaking("en") { model.shownAgain(cameToTheFront = false) }
        coVerify(exactly = 0) { profiles.ingredientsOf(any()) }

        coEvery { profiles.ingredientsOf(listOf("leek")) } throws IOException("no network")
        speaking("pl") { model.shownAgain(cameToTheFront = false) }
        assertEquals(listOf("Leek"), model.state.value.filter.ingredients.map { it.name })

        coEvery { profiles.ingredientsOf(listOf("leek")) } returns listOf(IngredientChoice("leek", "Por", "vegetables"))
        coEvery { recipes.search(any(), any()) } returns RecipePage(listOf(recipe("soup"), recipe("stew")), 1, 1)
        repeat(2) { speaking("pl") { model.shownAgain(cameToTheFront = false) } }
        assertEquals(listOf("Por"), model.state.value.filter.ingredients.map { it.name })
        assertEquals(listOf("soup", "stew"), model.state.value.items.map { it.id })
        coVerify(exactly = 2) { profiles.ingredientsOf(listOf("leek")) }
    }

    @Test
    fun `figures of the filters the API refuses are kept for the window of filters, not said as the library's failure`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), 1) } returns RecipePage(listOf(recipe("soup")), 1, 1)
        // As the API's answer had it: every figure past its bounds.
        val pastTheBounds = RecipeFilter(maxCalories = 20_000, maxPrepMinutes = 2_000, minProtein = 600.0, maxFat = 600.0, maxCarbs = 1_200.0, profileId = "ada")
        coEvery { recipes.search(pastTheBounds, 1) } throws refusal("recipes-refused")
        val model = RecipesViewModel(recipes, users, profiles, server)

        model.narrow(pastTheBounds)

        assertEquals(FieldRefusal.TooBig(10_000.0, inclusive = true), model.state.value.filterRefused["maxCalories"])
        assertEquals(5, model.state.value.filterRefused.size)
        assertNull(model.state.value.error)

        model.narrow(RecipeFilter(profileId = "ada"))

        assertEquals(emptyMap<String, FieldRefusal>(), model.state.value.filterRefused)
        assertEquals(listOf("soup"), model.state.value.items.map { it.id })
    }

    @Test
    fun `a search of an ingredient to narrow by that could not be asked says why, not that nothing matches`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(emptyList(), 1, 0)
        val failure = IOException("no network")
        coEvery { profiles.ingredients("to") } throws failure
        val model = RecipesViewModel(recipes, users, profiles, server)

        model.searchIngredients("to")
        advanceUntilIdle()
        assertEquals(failure, model.state.value.ingredientSearch.failed)
        assertFalse(model.state.value.ingredientSearch.searched)

        coEvery { profiles.ingredients("to") } returns listOf(IngredientChoice("tofu", "Tofu", "legumes"))
        model.searchIngredients("to")
        assertNull(model.state.value.ingredientSearch.failed)
        advanceUntilIdle()
        assertEquals(listOf("tofu"), model.state.value.ingredientSearch.found.map { it.id })
        assertTrue(model.state.value.ingredientSearch.searched)
    }

    @Test
    fun `one's own recipes are a tab of their own, and one deleted leaves it`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(emptyList(), 1, 0)
        coEvery { recipes.mine(1) } returns RecipePage(listOf(recipe("mine"), recipe("kept")), 1, 1)
        coEvery { recipes.delete("mine") } just runs
        val model = RecipesViewModel(recipes, users, profiles, server)

        model.selectTab(RecipesViewModel.Tab.MINE)
        model.delete("mine")

        coVerify { recipes.delete("mine") }
        assertEquals(listOf("kept"), model.state.value.items.map { it.id })
        assertNull(model.state.value.changing)
    }

    @Test
    fun `a recipe suggested for the shared library says it was sent, or why not`() {
        val recipes = mockk<RecipeRepository>()
        val refusal = ApiException(403, "FORBIDDEN", "Not yours.")
        coEvery { recipes.search(any(), any()) } returns RecipePage(emptyList(), 1, 0)
        coEvery { recipes.mine(1) } returns RecipePage(listOf(recipe("mine")), 1, 1)
        coEvery { recipes.submit("mine") } returns Unit andThenThrows refusal
        val model = RecipesViewModel(recipes, users, profiles, server)
        model.selectTab(RecipesViewModel.Tab.MINE)

        model.submit("mine")

        assertTrue(model.state.value.submitted!!.isSuccess)

        model.submit("mine")

        assertEquals(refusal, model.state.value.submitted!!.exceptionOrNull())
        model.outcomeSeen()
        assertNull(model.state.value.submitted)
    }

    @Test
    fun `a recipe sent to the curators is offered to them no more, and one refused still is`() {
        val recipes = mockk<RecipeRepository>()
        coEvery { recipes.search(any(), any()) } returns RecipePage(emptyList(), 1, 0)
        coEvery { recipes.mine(1) } returns RecipePage(listOf(recipe("sent"), recipe("refused")), 1, 1)
        coEvery { recipes.submit("sent") } just runs
        coEvery { recipes.submit("refused") } throws ApiException(409, "RECIPE_NOT_SUBMITTABLE", "Not in the catalogue.")
        val model = RecipesViewModel(recipes, users, profiles, server)
        model.selectTab(RecipesViewModel.Tab.MINE)

        model.submit("sent")
        model.submit("refused")

        assertEquals(listOf(true, false), model.state.value.items.map { it.submitted })
    }

    @Test
    fun `AI turned on in the account's settings meanwhile offers the draft at once, and turned off takes it away`() {
        val recipes = mockk<RecipeRepository>()
        val changes = MutableSharedFlow<String>(extraBufferCapacity = 2)
        coEvery { recipes.search(any(), any()) } returns RecipePage(emptyList(), 1, 0)
        coEvery { users.me() } returns SessionUser("u", "ala@example.test", "Ala", true, "en", aiMode = "none")
        every { users.aiModeChanges } returns changes
        val model = RecipesViewModel(recipes, users, profiles, server)
        assertEquals(false, model.state.value.aiOn)

        changes.tryEmit("admin")
        assertEquals(true, model.state.value.aiOn)

        changes.tryEmit("none")
        assertEquals(false, model.state.value.aiOn)
    }
}
