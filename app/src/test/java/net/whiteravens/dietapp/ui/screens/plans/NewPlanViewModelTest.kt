// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.CalorieCalculationDto
import net.whiteravens.dietapp.data.remote.MealPlanDto
import net.whiteravens.dietapp.data.remote.ProfileDto
import net.whiteravens.dietapp.data.repository.FavoriteRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.remote.PublicConfigDto
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.repository.toDetails
import net.whiteravens.dietapp.data.repository.toDomain
import net.whiteravens.dietapp.di.AppModule
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.FieldRefusal.TooBig
import net.whiteravens.dietapp.domain.FieldRefusal.TooSmall
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.BreakfastsOffer
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.MacroSplit
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.PlanAsk
import net.whiteravens.dietapp.domain.ProfileFigures
import net.whiteravens.dietapp.domain.RelaxationNeeded
import net.whiteravens.dietapp.domain.RelaxedMeal
import net.whiteravens.dietapp.testing.fixture
import net.whiteravens.dietapp.ui.screens.profiles.OwnFault
import net.whiteravens.dietapp.ui.screens.profiles.OwnTargetsTyped
import net.whiteravens.dietapp.ui.screens.profiles.OwnWay
import net.whiteravens.dietapp.ui.screens.profiles.SplitTyped
import net.whiteravens.dietapp.testing.refusal
import net.whiteravens.dietapp.testing.speaking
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
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
class NewPlanViewModelTest {
    private val json = AppModule.json()

    @Before
    fun mainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private val profile = json.decodeFromString<ProfileDto>(fixture("profile")).toDetails()
    private val target = json.decodeFromString<CalorieCalculationDto>(fixture("profile-calories")).toDomain()
    private val made = json.decodeFromString<MealPlanDto>(fixture("meal-plan")).toDomain()
    private val asked = mutableListOf<PlanAsk>()
    private val plans = mockk<MealPlanRepository>()
    private val profiles = mockk<ProfileRepository>().also { coEvery { it.profile(profile.id) } returns profile }
    private val users = mockk<UserRepository>().also { coEvery { it.calorieTarget(profile.id) } returns target }
    private val favorites = mockk<FavoriteRepository>().also {
        coEvery { it.marked(profile.id) } returns listOf(
            MarkedRecipe("oats", "Oats", listOf("breakfast"), "favorite", emptyList()),
            MarkedRecipe("liver", "Liver", listOf("lunch"), "avoid", emptyList()),
        )
        coEvery { it.sets(profile.id) } returns listOf(FavoriteSet("s", "Weekday", mapOf("breakfast" to "oats")))
    }
    /** The instance as a running backend describes it (`config.json`): the meals of a day and the order limits give way in. */
    private val server = mockk<ServerRepository>().also {
        val plans = AppModule.json().decodeFromString<PublicConfigDto>(fixture("config")).plans
        val rules = InstanceRules(
            maxProfiles = 2,
            catalogueSupply = emptyMap(),
            mealSlots = plans.mealSlots.mapKeys { (count, _) -> count.toInt() },
            relaxations = plans.relaxations,
        )
        every { it.rules } returns MutableStateFlow<InstanceRules?>(rules)
        coEvery { it.refresh() } just runs
    }

    private fun model() = NewPlanViewModel(SavedStateHandle(mapOf(NewPlanViewModel.PROFILE_ID to profile.id)), profiles, users, favorites, plans, server)

    @Test
    fun `the form begins with the profile, its target and the favourites it can lock, those to avoid left out`() {
        val model = model()

        val state = model.state.value
        assertEquals(profile, state.profile)
        assertEquals(target.dailyTarget.roundToInt(), state.profileTarget)
        assertEquals(listOf("oats"), state.liked.map { it.recipeId })
        assertEquals(profile.figures.mealCount, state.planMealCount)
        assertEquals(profile.figures.dietType, state.planDiet)
    }

    @Test
    fun `favourites or their sets that could not be read are said, not taken for none, until they are read again`() {
        val failure = IOException("no network")
        coEvery { favorites.sets(profile.id) } throws failure
        val model = model()

        assertFalse(model.state.value.loading)
        assertEquals(failure, model.state.value.favoritesFailed)
        assertEquals(listOf("oats"), model.state.value.liked.map { it.recipeId })

        coEvery { favorites.marked(profile.id) } throws failure
        coEvery { favorites.sets(profile.id) } returns listOf(FavoriteSet("s", "Weekday", mapOf("breakfast" to "oats")))
        model.readFavorites()
        assertEquals(failure, model.state.value.favoritesFailed)
        // What was read before stays.
        assertEquals(listOf("oats"), model.state.value.liked.map { it.recipeId })
        assertEquals(listOf("Weekday"), model.state.value.sets.map { it.label })

        coEvery { favorites.marked(profile.id) } returns listOf(MarkedRecipe("soup", "Soup", listOf("lunch"), "favorite", emptyList()))
        model.readFavorites()
        assertNull(model.state.value.favoritesFailed)
        assertEquals(listOf("soup"), model.state.value.liked.map { it.recipeId })
    }

    @Test
    fun `the form shown again names the favourites in the language the application went over to, and keeps what it holds`() {
        val model = speaking("en") { model() }
        model.edit { it.copy(durationDays = "5") }
        speaking("en") { model.shownAgain() }
        coVerify(exactly = 1) { favorites.marked(profile.id) }

        coEvery { favorites.marked(profile.id) } throws IOException("no network")
        speaking("pl") { model.shownAgain() }
        assertEquals(listOf("Oats"), model.state.value.liked.map { it.title })

        coEvery { favorites.marked(profile.id) } returns listOf(
            MarkedRecipe("oats", "Owsianka", listOf("breakfast"), "favorite", emptyList()),
            MarkedRecipe("liver", "Wątróbka", listOf("lunch"), "avoid", emptyList()),
        )
        repeat(2) { speaking("pl") { model.shownAgain() } }

        assertEquals(listOf("Owsianka"), model.state.value.liked.map { it.title })
        assertEquals("5", model.state.value.form.durationDays)
        coVerify(exactly = 3) { favorites.marked(profile.id) }
    }

    @Test
    fun `a plan made opens, made as the form asked with the profile's meals for its locks`() {
        coEvery { plans.generate(capture(asked)) } returns made
        val model = model()

        model.editDay(model.state.value.form.startDate) { it.copy(setId = "s") }
        model.generate()

        assertEquals(made.id, model.state.value.made)
        assertEquals(mapOf("breakfast" to "oats"), asked.single().days.single().locks)
        assertEquals(profile.id, asked.single().profileId)
    }

    @Test
    fun `breakfasts without meat or fish start as the profile prefers and are sent as the form says`() {
        coEvery { plans.generate(capture(asked)) } returns made
        coEvery { profiles.profile(profile.id) } returns profile.copy(preferences = profile.preferences.copy(meatlessBreakfasts = true))
        val model = model()

        assertTrue(model.state.value.breakfasts.meatless)
        model.generate()
        assertEquals(true, asked.last().meatlessBreakfasts)

        model.edit { it.copy(meatless = false) }
        assertFalse(model.state.value.breakfasts.meatless)
        model.generate()
        assertEquals(false, asked.last().meatlessBreakfasts)
    }

    @Test
    fun `breakfasts without meat or fish of a plan made together start on where the other profile prefers them`() {
        coEvery { plans.generate(capture(asked)) } returns made
        val other = profile.copy(id = "other-profile", preferences = profile.preferences.copy(meatlessBreakfasts = true))
        coEvery { profiles.profiles() } returns listOf(profile, other)
        val model = model()
        assertFalse(model.state.value.breakfasts.meatless)

        model.edit { it.copy(withProfileId = other.id) }

        assertTrue(model.state.value.breakfasts.meatless)
        model.generate()
        assertEquals(true, asked.last().meatlessBreakfasts)
    }

    @Test
    fun `breakfasts without meat or fish are sent off on a diet whose catalogue has too few of them`() {
        coEvery { plans.generate(capture(asked)) } returns made
        coEvery { profiles.profile(profile.id) } returns profile.copy(preferences = profile.preferences.copy(meatlessBreakfasts = true))
        val rules = checkNotNull(server.rules.value)
        every { server.rules } returns MutableStateFlow<InstanceRules?>(
            rules.copy(meatlessBreakfasts = BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 3, "keto" to 3, "vegan" to 3))),
        )
        val model = model()
        model.edit { it.copy(dietType = "balanced") }

        model.generate()

        assertEquals(false, asked.last().meatlessBreakfasts)

        // The vegan diet has neither at any meal: what the profile keeps goes as it is, however few they are.
        model.edit { it.copy(dietType = "vegan") }
        model.generate()
        assertEquals(true, asked.last().meatlessBreakfasts)
    }

    @Test
    fun `sweet breakfasts start as the profile prefers, are sent as the form says, and leave the setting of meat and fish as it is kept`() {
        coEvery { plans.generate(capture(asked)) } returns made
        coEvery { profiles.profile(profile.id) } returns profile.copy(preferences = profile.preferences.copy(sweetBreakfasts = true))
        val model = model()

        assertEquals(BreakfastChoice(meatless = false, sweet = true), model.state.value.breakfasts)
        assertTrue(model.state.value.sweetForAll)
        model.generate()
        assertEquals(true, asked.last().sweetBreakfasts)
        assertEquals(false, asked.last().meatlessBreakfasts)

        model.edit { it.copy(sweet = false) }
        model.generate()
        assertEquals(false, asked.last().sweetBreakfasts)
    }

    @Test
    fun `sweet breakfasts of a plan made together are this profile's alone`() {
        coEvery { plans.generate(capture(asked)) } returns made
        val savoury = profile.copy(id = "savoury-profile")
        val sweet = profile.copy(id = "sweet-profile", preferences = profile.preferences.copy(sweetBreakfasts = true))
        coEvery { profiles.profiles() } returns listOf(profile, savoury, sweet)
        val model = model()

        // The other's preference is of the other's plan: it neither ticks the box here nor is sent.
        model.edit { it.copy(withProfileId = sweet.id) }
        assertFalse(model.state.value.breakfasts.sweet)
        assertTrue(model.state.value.sweetForAll)
        model.generate()
        assertEquals(false, asked.last().sweetBreakfasts)

        // With one whose breakfasts are not sweet, the box of meat and fish still says something of the other plan.
        model.edit { it.copy(withProfileId = savoury.id, sweet = true) }
        assertFalse(model.state.value.sweetForAll)
        model.generate()
        assertEquals(true, asked.last().sweetBreakfasts)
    }

    @Test
    fun `sweet breakfasts are sent off on a diet whose catalogue has too few of them`() {
        coEvery { plans.generate(capture(asked)) } returns made
        coEvery { profiles.profile(profile.id) } returns profile.copy(preferences = profile.preferences.copy(sweetBreakfasts = true))
        val rules = checkNotNull(server.rules.value)
        every { server.rules } returns MutableStateFlow<InstanceRules?>(
            rules.copy(sweetBreakfasts = BreakfastsOffer(least = 6, byDiet = mapOf("balanced" to 16, "keto" to 1))),
        )
        val model = model()

        model.edit { it.copy(dietType = "keto") }
        model.generate()
        assertEquals(false, asked.last().sweetBreakfasts)

        model.edit { it.copy(dietType = "balanced") }
        model.generate()
        assertEquals(true, asked.last().sweetBreakfasts)
    }

    @Test
    fun `a field that holds no whole number asks for nothing, and one the API refuses is marked with its reason until it is changed`() {
        val refused = refusal("plan-refused")
        coEvery { plans.generate(capture(asked)) } throws refused
        every { plans.relaxationNeeded(refused) } returns null
        val model = model()

        model.edit { it.copy(durationDays = "forty") }
        model.generate()

        assertEquals(true, model.state.value.showProblems)
        coVerify(exactly = 0) { plans.generate(any()) }

        // As the API's answer had it: forty days, a target of 100, fifty repeats, and a first day sent with 7000 kcal and 700 minutes.
        val first = model.state.value.form.startDate
        model.edit { it.copy(durationDays = "40", calorieTarget = "100", maxRepeats = "50", days = mapOf(first to DayDraft(calorieTarget = "7000", cookTime = "700"))) }
        model.generate()

        val refusals = model.state.value.refusals
        assertEquals(TooBig(28.0, inclusive = true), refusals.plan[PlanField.DURATION])
        assertEquals(TooSmall(800.0, inclusive = true), refusals.plan[PlanField.CALORIE_TARGET])
        assertEquals(TooBig(600.0, inclusive = true), refusals.days[first]?.get(DayField.COOK_TIME))
        // Every field the API named is on the form, so the form says it alone.
        assertNull(model.state.value.error)

        model.edit { it.copy(durationDays = "28") }

        assertNull(model.state.value.refusals.plan[PlanField.DURATION])
        assertEquals(TooSmall(800.0, inclusive = true), model.state.value.refusals.plan[PlanField.CALORIE_TARGET])
    }

    @Test
    fun `a plan that cannot be filled inside its limits says what stands in the way, and is asked for again with them let give way`() {
        val day = LocalDate.of(2026, 10, 12)
        val needed = RelaxationNeeded(listOf("weekly_cap", "cook_time"), listOf(RelaxedMeal(day, "lunch", listOf("weekly_cap"))))
        val refusal = ApiException(422, "PLAN_NEEDS_RELAXATION", "The plan cannot be filled inside its limits.")
        coEvery { plans.generate(capture(asked)) } throws refusal andThen made
        every { plans.relaxationNeeded(refusal) } returns needed
        val model = model()

        model.edit { it.copy(mayGiveWay = listOf("ingredient_cap")) }
        model.generate()

        val inTheWay = model.state.value.inTheWay!!
        assertSame(needed, inTheWay.needed)
        assertEquals(listOf("ingredient_cap"), inTheWay.allowed)
        assertNull(model.state.value.error)

        model.letGiveWay()

        // In the order limits give way, whatever order they were named in.
        val allowed = listOf("ingredient_cap", "cook_time", "weekly_cap")
        assertEquals(allowed, asked.last().allowRelaxations)
        assertEquals(allowed, model.state.value.form.mayGiveWay)
        assertEquals(made.id, model.state.value.made)
        assertNull(model.state.value.inTheWay)
    }

    @Test
    fun `any other refusal is said as it is`() {
        val refusal = ApiException(400, "NO_ELIGIBLE_RECIPE", "No recipe is left.")
        coEvery { plans.generate(any()) } throws refusal
        every { plans.relaxationNeeded(refusal) } returns null
        val model = model()

        model.generate()

        assertSame(refusal, model.state.value.error)
        assertNull(model.state.value.inTheWay)
    }

    /** What the targets kept in the profile were sent with, and by which parts. */
    private val keptFigures = mutableListOf<ProfileFigures>()
    private val keptParts = mutableListOf<Set<String>>()

    /** The API keeps the targets it is sent, and answers the profile with them. */
    private fun keepsTargets() {
        coEvery { profiles.change(profile.id, capture(keptFigures), capture(keptParts)) } answers {
            profile.copy(figures = keptFigures.last())
        }
    }

    @Test
    fun `the custom diet for a profile without targets asks for them, keeps them in the profile, and then makes the plan to them`() {
        keepsTargets()
        coEvery { plans.generate(capture(asked)) } returns made
        val model = model()

        model.edit { it.copy(dietType = "custom") }
        assertTrue(model.state.value.asksTargets)
        model.edit { it.copy(own = it.own.copy(percent = SplitTyped("30", "30", "40"))) }
        model.generate()

        assertEquals(MacroSplit(30, 30, 40), keptFigures.single().customMacroSplit)
        assertNull(keptFigures.single().customProteinPerKg)
        // A split sent alone is the split's way: protein per kilogram is not named.
        assertEquals(setOf("customMacroSplit"), keptParts.single())
        coVerifyOrder {
            profiles.change(profile.id, any(), any())
            plans.generate(any())
        }
        assertEquals("custom", asked.single().dietType)
        assertEquals(made.id, model.state.value.made)
        // The profile has its targets now, and the form does not ask for them again.
        assertFalse(model.state.value.asksTargets)
    }

    @Test
    fun `protein per kilogram held at the profile's target is neither kept nor planned to, and one that fits is kept with its fat`() {
        keepsTargets()
        coEvery { plans.generate(capture(asked)) } returns made
        val model = model()

        // 3 g a kilogram of 66 kg is 792 kcal: 49 % of the profile's 1603, past the 45 % of protein.
        model.edit { it.copy(dietType = "custom", own = OwnTargetsTyped(way = OwnWay.PER_KG, perKg = "3")) }
        model.generate()

        assertEquals(OwnFault.PER_KG, model.state.value.ownFault)
        coVerify(exactly = 0) { profiles.change(any(), any(), any()) }
        coVerify(exactly = 0) { plans.generate(any()) }

        model.edit { it.copy(own = it.own.copy(perKg = "1,6")) }
        model.generate()

        assertEquals(1.6, keptFigures.single().customProteinPerKg!!, 0.0)
        assertEquals(30, keptFigures.single().customMacroSplit!!.fat)
        assertEquals(setOf("customMacroSplit", "customProteinPerKg"), keptParts.single())
        assertEquals(made.id, model.state.value.made)
    }

    @Test
    fun `no plan is made when the targets could not be kept, and the form says so until they change`() {
        coEvery { profiles.change(profile.id, any(), any()) } throws IOException("down")
        val model = model()

        model.edit { it.copy(dietType = "custom") }
        model.generate()

        assertNotNull(model.state.value.targetsFailed)
        assertFalse(model.state.value.generating)
        coVerify(exactly = 0) { plans.generate(any()) }
        model.edit { it.copy(own = it.own.copy(percent = SplitTyped("30", "30", "40"))) }
        assertNull(model.state.value.targetsFailed)
    }

    @Test
    fun `a target of the plan's own that holds the profile's protein per kilogram at a limit is said, and one it fits is not`() {
        coEvery { profiles.profile(profile.id) } returns
            profile.copy(figures = profile.figures.copy(customMacroSplit = MacroSplit(35, 30, 35), customProteinPerKg = 3.0))
        val model = model()

        // 3 g a kilogram of 66 kg is 792 kcal: 32 % of 2500, and 53 % of 1500, held at 45 %, 169 g.
        model.edit { it.copy(dietType = "custom", calorieTarget = "2500") }
        assertNull(model.state.value.heldAtPlan)
        model.edit { it.copy(calorieTarget = "1500") }
        assertEquals(169, model.state.value.heldAtPlan!!.keptGrams.roundToInt())
        // Another diet holds nothing, and a target no plan may have is not judged.
        model.edit { it.copy(dietType = null) }
        assertNull(model.state.value.heldAtPlan)
        model.edit { it.copy(dietType = "custom", calorieTarget = "150") }
        assertNull(model.state.value.heldAtPlan)
    }

    @Test
    fun `protein per kilogram the form asks for that fits the profile's target is said held at the plan's own`() {
        val model = model()

        // 2.5 g a kilogram of 66 kg is 660 kcal: 41 % of the profile's 1603, and 55 % of 1200, held at 45 %, 135 g.
        model.edit { it.copy(dietType = "custom", own = OwnTargetsTyped(way = OwnWay.PER_KG, perKg = "2,5"), calorieTarget = "1200") }

        assertEquals(135, model.state.value.heldAtPlan!!.keptGrams.roundToInt())
    }

    @Test
    fun `a plan begun from a day of the calendar starts on that day`() {
        val day = LocalDate.of(2026, 11, 2)
        val model = NewPlanViewModel(
            SavedStateHandle(mapOf(NewPlanViewModel.PROFILE_ID to profile.id, NewPlanViewModel.START_DATE to day.toString())),
            profiles,
            users,
            favorites,
            plans,
            server,
        )

        assertEquals(day, model.state.value.form.startDate)
        assertEquals(LocalDate.now(), model().state.value.form.startDate)
    }
}

