// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.profiles

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.ProfileDto
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.repository.toDetails
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.PreferencesChange
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.SessionUser
import net.whiteravens.dietapp.testing.fixture
import net.whiteravens.dietapp.testing.speaking
import net.whiteravens.dietapp.ui.screens.profiles.ProfilesViewModel.IngredientList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ProfilesViewModelTest {
    private val main = StandardTestDispatcher()
    private val json = AppModule.json()

    @Before
    fun mainThread() = Dispatchers.setMain(main)

    @After
    fun reset() = Dispatchers.resetMain()

    private val kept: ProfileDetails = json.decodeFromString<ProfileDto>(fixture("profile")).toDetails().let {
        it.copy(preferences = it.preferences.copy(favoriteIngredientIds = listOf("apple")))
    }
    private val profiles = mockk<ProfileRepository>().also {
        coEvery { it.profiles() } returns listOf(kept)
        coEvery { it.ingredientsOf(listOf("apple")) } returns listOf(IngredientChoice("apple", "Apple", "fruits"))
    }
    private val users = mockk<UserRepository>().also {
        coEvery { it.me() } returns SessionUser("u", "ala@example.test", "Ala", true, "en", weightUnit = "lb", aiMode = "none")
    }
    private val server = mockk<ServerRepository>().also {
        every { it.rules } returns MutableStateFlow<InstanceRules?>(InstanceRules(2, emptyMap()))
        coEvery { it.refresh() } just runs
    }

    private fun loaded(): ProfilesViewModel = ProfilesViewModel(profiles, users, WeightUnits { Locale.forLanguageTag("pl-PL") }, server)

    @Test
    fun `the profiles are read with the names of the ingredients they keep, in the account's unit`() = runTest(main) {
        val model = loaded()
        runCurrent()

        assertEquals(listOf(kept), model.state.value.list)
        assertEquals("Apple", model.state.value.names["apple"])
        assertEquals(WeightUnit.LB, model.state.value.unit)
    }

    @Test
    fun `the ingredients the profiles keep are named again once the application speaks another language, as often as it takes, and no more`() = runTest(main) {
        val model = speaking("en") { loaded().also { runCurrent() } }
        speaking("en") {
            model.load()
            runCurrent()
        }
        coVerify(exactly = 1) { profiles.ingredientsOf(listOf("apple")) }

        coEvery { profiles.ingredientsOf(listOf("apple")) } throws IOException("no network")
        speaking("pl") {
            model.load()
            runCurrent()
        }
        assertEquals("Apple", model.state.value.names["apple"])

        coEvery { profiles.ingredientsOf(listOf("apple")) } returns listOf(IngredientChoice("apple", "Jabłko", "fruits"))
        repeat(2) {
            speaking("pl") {
                model.load()
                runCurrent()
            }
        }
        assertEquals("Jabłko", model.state.value.names["apple"])
        coVerify(exactly = 3) { profiles.ingredientsOf(listOf("apple")) }
    }

    @Test
    fun `read again from a form while the first read is on its way, the profiles are those of the later answer`() = runTest(main) {
        val (first, later) = CompletableDeferred<List<ProfileDetails>>() to CompletableDeferred<List<ProfileDetails>>()
        val asked = ArrayDeque(listOf(first, later))
        coEvery { profiles.profiles() } coAnswers { asked.removeFirst().await() }
        val model = loaded()
        runCurrent()
        model.load()
        runCurrent()

        val renamed = kept.copy(figures = kept.figures.copy(name = "Ola"))
        first.complete(listOf(kept))
        runCurrent()
        later.complete(listOf(renamed))
        runCurrent()

        assertEquals(listOf(renamed), model.state.value.list)
        assertFalse(model.state.value.loading)
    }

    @Test
    fun `an allergen this app is not told of stays through a change of the others`() = runTest(main) {
        coEvery { profiles.updatePreferences(kept.id, any()) } returns kept
        val model = loaded()
        runCurrent()

        model.changeAllergens(kept, listOf("lupin", "eggs", "dairy"))
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(allergens = listOf("dairy", "eggs", "lupin"))) }
    }

    @Test
    fun `a change of preferences is shown at once, sends the part that changed alone and keeps the profile as the API answered`() = runTest(main) {
        val answered = CompletableDeferred<ProfileDetails>()
        val saved = kept.copy(figures = kept.figures.copy(allergens = listOf("dairy", "eggs")))
        coEvery { profiles.updatePreferences(kept.id, any()) } coAnswers { answered.await() }
        val model = loaded()
        runCurrent()

        model.changeAllergens(kept, listOf("eggs", "dairy"))
        runCurrent()
        // In the order the application lists them, whatever order they were chosen in.
        assertEquals(listOf("dairy", "eggs"), model.state.value.preferencesOf(kept).allergens)
        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(allergens = listOf("dairy", "eggs"))) }

        // While one change is on its way, another is not sent.
        model.changeCuisines(kept, listOf("polish"))
        coVerify(exactly = 0) { profiles.updatePreferences(kept.id, PreferencesChange(preferredCuisines = listOf("polish"))) }

        answered.complete(saved)
        runCurrent()
        assertNull(model.state.value.sending)
        assertSame(saved, model.state.value.list.single())
    }

    @Test
    fun `breakfasts without meat or fish are shown at once and sent alone`() = runTest(main) {
        val answered = CompletableDeferred<ProfileDetails>()
        val saved = kept.copy(preferences = kept.preferences.copy(meatlessBreakfasts = true))
        coEvery { profiles.updatePreferences(kept.id, any()) } coAnswers { answered.await() }
        val model = loaded()
        runCurrent()

        model.changeMeatless(kept, true)
        runCurrent()
        assertTrue(model.state.value.preferencesOf(kept).breakfasts.meatless)
        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(meatlessBreakfasts = true)) }

        answered.complete(saved)
        runCurrent()
        assertTrue(model.state.value.preferencesOf(saved).breakfasts.meatless)
    }

    @Test
    fun `sweet breakfasts are shown at once and sent alone, what is kept of meat and fish with them unchanged`() = runTest(main) {
        val answered = CompletableDeferred<ProfileDetails>()
        coEvery { profiles.updatePreferences(kept.id, any()) } coAnswers { answered.await() }
        val model = loaded()
        runCurrent()

        model.changeSweet(kept, true)
        runCurrent()

        assertEquals(BreakfastChoice(meatless = false, sweet = true), model.state.value.preferencesOf(kept).breakfasts)
        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(sweetBreakfasts = true)) }
        answered.complete(kept.copy(preferences = kept.preferences.copy(sweetBreakfasts = true)))
        runCurrent()
    }

    @Test
    fun `the cuisines go in the order the instance lists them, Greek among them where it names Greek`() = runTest(main) {
        every { server.rules } returns MutableStateFlow<InstanceRules?>(
            InstanceRules(2, emptyMap(), cuisines = listOf("polish", "italian", "greek", "asian", "mediterranean")),
        )
        coEvery { profiles.updatePreferences(kept.id, any()) } returns kept
        val model = loaded()
        runCurrent()

        model.changeCuisines(kept, listOf("mediterranean", "greek", "polish"))
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(preferredCuisines = listOf("polish", "greek", "mediterranean"))) }
    }

    @Test
    fun `a change the API refuses is taken back and said`() = runTest(main) {
        val refusal = ApiException(400, "VALIDATION_FAILED", "Request payload failed validation.")
        coEvery { profiles.updatePreferences(kept.id, any()) } throws refusal
        val model = loaded()
        runCurrent()

        model.changeCuisines(kept, listOf("italian"))
        runCurrent()

        assertEquals(emptyList<String>(), model.state.value.preferencesOf(kept).cuisines)
        assertSame(refusal, model.state.value.error)
        model.failureSeen()
        assertNull(model.state.value.error)
    }

    @Test
    fun `the catalogue is searched once two letters are typed and typing pauses, and the ingredients ticked are added at once by name`() = runTest(main) {
        val bean = IngredientChoice("bean", "Bean", "legumes")
        val beet = IngredientChoice("beet", "Beet", "vegetables")
        val beef = IngredientChoice("beef", "Beef", "meat")
        coEvery { profiles.ingredients("be") } returns listOf(bean, beet, beef)
        coEvery { profiles.updatePreferences(kept.id, any()) } returns kept
        val model = loaded()
        runCurrent()

        model.search(kept.id, IngredientList.AVOIDED, "b")
        advanceTimeBy(1_000)
        coVerify(exactly = 0) { profiles.ingredients(any()) }

        model.search(kept.id, IngredientList.AVOIDED, "be")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        assertEquals(listOf(bean, beet, beef), model.state.value.searches[kept.id to IngredientList.AVOIDED]?.found)

        model.tick(kept.id, IngredientList.AVOIDED, "bean")
        model.tick(kept.id, IngredientList.AVOIDED, "beef")
        model.tick(kept.id, IngredientList.AVOIDED, "beet")
        model.tick(kept.id, IngredientList.AVOIDED, "beef")
        model.addTicked(kept, IngredientList.AVOIDED)
        runCurrent()

        coVerify(exactly = 1) { profiles.updatePreferences(kept.id, any()) }
        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(excludedIngredientIds = listOf("bean", "beet"))) }
        assertEquals("Bean", model.state.value.names["bean"])
        assertEquals("Beet", model.state.value.names["beet"])
        assertEquals(ProfilesViewModel.Search(), model.state.value.searches[kept.id to IngredientList.AVOIDED])
    }

    @Test
    fun `a food added to the foods to avoid offers its kin by name, each taken on its own until the offer is declined, and a favourite offers none`() = runTest(main) {
        val onion = IngredientChoice("onion", "Onion", "vegetables", kin = listOf("shallot", "leek"))
        val shallot = IngredientChoice("shallot", "Shallot", "vegetables", kin = listOf("onion"))
        val leek = IngredientChoice("leek", "Leek", "vegetables", kin = listOf("onion"))
        coEvery { profiles.ingredients("on") } returns listOf(onion)
        coEvery { profiles.ingredientsOf(listOf("shallot", "leek")) } returns listOf(shallot, leek)
        // The API answers the profile as the change leaves it.
        var now = kept
        coEvery { profiles.updatePreferences(kept.id, any()) } answers {
            val change = secondArg<PreferencesChange>()
            now = now.copy(
                preferences = now.preferences.copy(
                    excludedIngredientIds = change.excludedIngredientIds ?: now.preferences.excludedIngredientIds,
                    favoriteIngredientIds = change.favoriteIngredientIds ?: now.preferences.favoriteIngredientIds,
                ),
            )
            now
        }
        val avoided = kept.preferences.excludedIngredientIds
        val model = loaded()
        runCurrent()

        model.search(kept.id, IngredientList.AVOIDED, "on")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        model.tick(kept.id, IngredientList.AVOIDED, "onion")
        model.addTicked(kept, IngredientList.AVOIDED)
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(excludedIngredientIds = avoided + "onion")) }
        assertEquals(listOf(shallot, leek), model.state.value.kin[kept.id to IngredientList.AVOIDED])
        assertEquals("Leek", model.state.value.names["leek"])

        model.addKin(now, IngredientList.AVOIDED, leek)
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(excludedIngredientIds = avoided + "onion" + "leek")) }
        assertEquals(listOf(shallot), model.state.value.kin[kept.id to IngredientList.AVOIDED])

        model.declineKin(kept.id, IngredientList.AVOIDED)
        assertNull(model.state.value.kin[kept.id to IngredientList.AVOIDED])

        // A favourite brings no kin with it.
        model.search(kept.id, IngredientList.FAVOURITE, "on")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        model.tick(kept.id, IngredientList.FAVOURITE, "onion")
        model.addTicked(now, IngredientList.FAVOURITE)
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(favoriteIngredientIds = listOf("apple", "onion"))) }
        assertNull(model.state.value.kin[kept.id to IngredientList.FAVOURITE])
        coVerify(exactly = 1) { profiles.ingredientsOf(listOf("shallot", "leek")) }
    }

    @Test
    fun `a search that could not be asked says why, not that nothing was found, until it is asked again`() = runTest(main) {
        val failure = IOException("no network")
        coEvery { profiles.ingredients("be") } throws failure
        val model = loaded()
        runCurrent()
        val search = { model.state.value.searches[kept.id to IngredientList.AVOIDED]!! }

        model.search(kept.id, IngredientList.AVOIDED, "be")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        assertEquals(failure, search().failed)
        assertFalse(search().searched)

        coEvery { profiles.ingredients("be") } returns emptyList()
        model.search(kept.id, IngredientList.AVOIDED, "be")
        assertNull(search().failed)
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        assertTrue(search().searched)
        assertNull(search().failed)
    }

    @Test
    fun `a tick outlives a new search, but only what the search shows is added`() = runTest(main) {
        val bean = IngredientChoice("bean", "Bean", "legumes")
        val pear = IngredientChoice("pear", "Pear", "fruits")
        coEvery { profiles.ingredients("be") } returns listOf(bean)
        coEvery { profiles.ingredients("pe") } returns listOf(pear)
        coEvery { profiles.updatePreferences(kept.id, any()) } returns kept
        val model = loaded()
        runCurrent()

        model.search(kept.id, IngredientList.DISLIKED, "be")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()
        model.tick(kept.id, IngredientList.DISLIKED, "bean")
        model.search(kept.id, IngredientList.DISLIKED, "pe")
        advanceTimeBy(ProfilesViewModel.SEARCH_DELAY_MS + 1)
        runCurrent()

        assertEquals(setOf("bean"), model.state.value.searches[kept.id to IngredientList.DISLIKED]?.ticked)
        model.addTicked(kept, IngredientList.DISLIKED)
        runCurrent()
        coVerify(exactly = 0) { profiles.updatePreferences(any(), any()) }

        model.tick(kept.id, IngredientList.DISLIKED, "pear")
        model.addTicked(kept, IngredientList.DISLIKED)
        runCurrent()
        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(dislikedIngredientIds = listOf("pear"))) }
    }

    @Test
    fun `an ingredient is removed from its list alone`() = runTest(main) {
        coEvery { profiles.updatePreferences(kept.id, any()) } returns kept
        val model = loaded()
        runCurrent()

        model.remove(kept, IngredientList.FAVOURITE, "apple")
        runCurrent()

        coVerify { profiles.updatePreferences(kept.id, PreferencesChange(favoriteIngredientIds = emptyList())) }
    }

    @Test
    fun `a profile deleted leaves the list, and the first profile's steps say what comes next`() = runTest(main) {
        coEvery { profiles.delete(kept.id) } just runs
        val model = loaded()
        runCurrent()

        coEvery { profiles.profiles() } returns emptyList()
        model.delete(kept)
        runCurrent()
        assertEquals(emptyList<ProfileDetails>(), model.state.value.list)

        coEvery { profiles.profiles() } returns listOf(kept)
        val made = Profile(kept.id, kept.figures.name, "balanced", 5, kept.figures.weightKg, kept.figures.targetWeightKg)
        model.made(made)
        runCurrent()
        assertEquals(made, model.state.value.made)
        assertEquals(listOf(kept), model.state.value.list)
    }
}
