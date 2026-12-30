// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.CookingChange
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.MealLine
import net.whiteravens.dietapp.domain.MealPlace
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.ServingsMove
import net.whiteravens.dietapp.domain.SessionUser
import net.whiteravens.dietapp.domain.Substitution
import net.whiteravens.dietapp.domain.SubstitutionPreview
import net.whiteravens.dietapp.domain.SuggestedSubstitute
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** One ingredient of a meal put in the place of another, as the web's window walks through it. */
@OptIn(ExperimentalCoroutinesApi::class)
class SubstituteViewModelTest {
    private val scheduler = TestCoroutineScheduler()

    @Before
    fun mainThread() = Dispatchers.setMain(StandardTestDispatcher(scheduler))

    @After
    fun reset() = Dispatchers.resetMain()

    private val butter = IngredientChoice("butter", "Butter", "dairy")
    private val oil = IngredientChoice("oil", "Olive oil", "oils")
    private val ghee = IngredientChoice("ghee", "Ghee", "dairy")
    private val margarine = IngredientChoice("margarine", "Margarine", "fats")
    private val asked = mutableListOf<Substitution>()

    private fun preview(valid: Boolean = true, moved: List<String> = emptyList()) = SubstitutionPreview(
        before = Nutrition(500.0, 20.0, 25.0, 40.0),
        after = Nutrition(480.0, 20.0, 23.0, 40.0),
        from = MealLine("butter", "Butter", 20.0, "g"),
        to = MealLine("oil", "Olive oil", 18.0, "g"),
        sizing = "energy",
        merged = false,
        violations = if (valid) emptyList() else listOf("allergen"),
        moved = moved,
        valid = valid,
    )

    private val plans = mockk<MealPlanRepository>().also {
        coEvery { it.substitutes("plan", "meal") } returns mapOf("butter" to oil)
        coEvery { it.previewSubstitution(capture(asked)) } returns preview()
        coEvery { it.suggestSubstitute("plan", "meal", "butter") } returns SuggestedSubstitute(ghee, pick = "note", reason = "Keeps the taste.", fallbackReason = null)
        coEvery { it.substitute(capture(asked)) } returns mockk()
    }
    private val catalogue = mockk<ProfileRepository>().also { coEvery { it.ingredients("mar") } returns listOf(butter, margarine, oil) }
    private val users = mockk<UserRepository>().also { coEvery { it.me() } returns account("admin") }

    private fun account(aiMode: String) = SessionUser("u", "ala@example.test", "Ala", true, "en", aiMode = aiMode)

    private fun opened(): SubstituteViewModel = SubstituteViewModel(plans, catalogue, users).also {
        it.open("plan", "meal")
        scheduler.advanceUntilIdle()
    }

    @Test
    fun `what is offered for a line is the catalogue's suggestion first, then what the search found, never the line itself`() = runTest(scheduler) {
        val model = opened()

        model.pickLine("butter")
        model.search("m")
        advanceUntilIdle()
        assertEquals(listOf(oil), model.state.value.candidates)

        model.search("mar")
        advanceTimeBy(100)
        // Asked once typing pauses.
        coVerify(exactly = 0) { catalogue.ingredients(any()) }
        advanceUntilIdle()

        assertEquals(listOf(oil, margarine), model.state.value.candidates)
    }

    @Test
    fun `a search says that nothing matches once it is answered, and why where it could not be asked`() = runTest(scheduler) {
        val model = opened()
        model.pickLine("butter")

        model.search("mar")
        assertFalse(model.state.value.searched)
        advanceUntilIdle()
        assertTrue(model.state.value.searched)

        val failure = IOException("no network")
        coEvery { catalogue.ingredients("marg") } throws failure
        model.search("marg")
        advanceUntilIdle()
        assertEquals(failure, model.state.value.searchFailed)
        assertFalse(model.state.value.searched)
        // What the catalogue suggests is offered all the same, and what an earlier search found is not.
        assertEquals(listOf(oil), model.state.value.candidates)
        assertNull(model.state.value.error)

        model.pickLine("butter")
        assertNull(model.state.value.searchFailed)
    }

    @Test
    fun `a substitute is previewed at once, and made only where nothing stands in its way and a moved serving is taken`() = runTest(scheduler) {
        coEvery { plans.previewSubstitution(any()) } returns preview(moved = listOf("fat")) andThen preview(valid = false)
        val model = opened()
        model.pickLine("butter")

        model.pickSubstitute(oil)
        advanceUntilIdle()

        assertFalse(model.state.value.canApply)
        model.setAcceptChange(true)
        assertTrue(model.state.value.canApply)

        model.pickSubstitute(margarine)
        advanceUntilIdle()

        // Another substitute takes back what was taken for the first.
        assertFalse(model.state.value.acceptChange)
        assertFalse(model.state.value.canApply)
    }

    @Test
    fun `a model's pick is chosen at once, and its note goes with that substitution and with no other`() = runTest(scheduler) {
        val model = opened()
        model.pickLine("butter")

        model.suggest()
        advanceUntilIdle()
        assertEquals(ghee, model.state.value.to)
        assertEquals(ghee, model.state.value.candidates[1])
        model.setRewriteWithAi(true)
        model.apply()
        advanceUntilIdle()

        val made = asked.last()
        assertEquals(Substitution("plan", "meal", "butter", "ghee", rewriteWithAi = true, acceptChange = false, pick = "note"), made)

        model.pickSubstitute(oil)
        advanceUntilIdle()
        model.apply()
        advanceUntilIdle()

        assertNull(asked.last().pick)
    }

    @Test
    fun `what a model answers for a line is not said once another line is picked, which can be asked about at once`() = runTest(scheduler) {
        val late = CompletableDeferred<SuggestedSubstitute>()
        coEvery { plans.suggestSubstitute("plan", "meal", "butter") } coAnswers { late.await() }
        coEvery { plans.suggestSubstitute("plan", "meal", "oil") } returns SuggestedSubstitute(ghee, pick = "note", reason = "Keeps the taste.", fallbackReason = null)
        val model = opened()
        model.pickLine("butter")
        model.suggest()
        runCurrent()
        assertTrue(model.state.value.suggesting)

        model.pickLine("oil")
        assertFalse(model.state.value.suggesting)
        late.completeExceptionally(IOException("no network"))
        advanceUntilIdle()
        assertNull(model.state.value.suggestFailed)

        model.suggest()
        advanceUntilIdle()
        assertEquals(ghee, model.state.value.to)
    }

    @Test
    fun `what the user picks while a model is asked stays picked`() = runTest(scheduler) {
        val late = CompletableDeferred<SuggestedSubstitute>()
        coEvery { plans.suggestSubstitute("plan", "meal", "butter") } coAnswers { late.await() }
        val model = opened()
        model.pickLine("butter")
        model.suggest()
        runCurrent()

        model.pickSubstitute(oil)
        assertFalse(model.state.value.suggesting)
        late.complete(SuggestedSubstitute(ghee, pick = "note", reason = "Keeps the taste.", fallbackReason = null))
        advanceUntilIdle()

        assertEquals(oil, model.state.value.to)
        assertEquals(listOf("oil"), asked.map { it.toIngredientId })
    }

    @Test
    fun `that a model suggested nothing is told apart from a substitution that failed, and goes once one is picked or it answers`() = runTest(scheduler) {
        val failure = IOException("no network")
        coEvery { plans.suggestSubstitute("plan", "meal", "butter") } throws failure
        val model = opened()
        model.pickLine("butter")
        model.suggest()
        advanceUntilIdle()
        assertEquals(failure, model.state.value.suggestFailed)
        assertNull(model.state.value.error)
        assertNull(model.state.value.to)

        model.pickSubstitute(oil)
        assertNull(model.state.value.suggestFailed)

        // Asked again with one picked, which stays when nothing comes of it.
        model.suggest()
        advanceUntilIdle()
        assertEquals(failure, model.state.value.suggestFailed)
        assertEquals(oil, model.state.value.to)

        coEvery { plans.suggestSubstitute("plan", "meal", "butter") } returns SuggestedSubstitute(ghee, pick = "note", reason = "Keeps the taste.", fallbackReason = null)
        model.suggest()
        advanceUntilIdle()
        assertNull(model.state.value.suggestFailed)
        assertEquals(ghee, model.state.value.to)
    }

    @Test
    fun `what it does is asked for as it would be made, and again once it is kept to this meal, what was said staying meanwhile`() = runTest(scheduler) {
        val onAll = preview().copy(cooking = CookingChange(changes = listOf(MealPlace("2026-12-28", "lunch")), stays = emptyList()))
        val alone = onAll.copy(after = Nutrition(470.0, 20.0, 22.0, 40.0), servings = ServingsMove(now = 2.0, then = 1.5))
        coEvery { plans.previewSubstitution(match { it.together }) } returns onAll
        coEvery { plans.previewSubstitution(match { !it.together }) } returns alone
        val model = opened()
        model.pickLine("butter")
        model.pickSubstitute(oil)
        advanceUntilIdle()
        assertEquals(onAll, model.state.value.preview)

        model.setOnly(true)
        // The box that was ticked stands under what was said, which stays with it.
        assertEquals(onAll, model.state.value.preview)
        advanceUntilIdle()
        assertEquals(alone, model.state.value.preview)

        model.apply()
        advanceUntilIdle()
        assertFalse(asked.last().together)
    }

    @Test
    fun `what the other choice would do is not left where the one made could not be asked about`() = runTest(scheduler) {
        val failure = IOException("no network")
        coEvery { plans.previewSubstitution(match { !it.together }) } throws failure
        val model = opened()
        model.pickLine("butter")
        model.pickSubstitute(oil)
        advanceUntilIdle()
        assertTrue(model.state.value.canApply)

        model.setOnly(true)
        advanceUntilIdle()

        assertNull(model.state.value.preview)
        assertEquals(failure, model.state.value.error)
        assertFalse(model.state.value.canApply)
    }

    @Test
    fun `an account without a model asks none, and the text is not reworded by one`() = runTest(scheduler) {
        coEvery { users.me() } returns account("none")
        val model = opened()
        model.pickLine("butter")

        model.suggest()
        model.pickSubstitute(oil)
        advanceUntilIdle()
        model.setRewriteWithAi(true)
        model.apply()
        advanceUntilIdle()

        assertEquals(false, model.state.value.aiOn)
        coVerify(exactly = 0) { plans.suggestSubstitute(any(), any(), any()) }
        assertFalse(asked.last().rewriteWithAi)
    }
}
