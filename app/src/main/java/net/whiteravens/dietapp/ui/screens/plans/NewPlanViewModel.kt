// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.config.appLanguage
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.FavoriteRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.PerKgSplit
import net.whiteravens.dietapp.domain.inGiveWayOrder
import net.whiteravens.dietapp.domain.meatFreeDiet
import net.whiteravens.dietapp.domain.perKgSplit
import net.whiteravens.dietapp.domain.PlanAsk
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.RelaxationNeeded
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.common.attempt
import net.whiteravens.dietapp.ui.screens.profiles.OwnFault
import net.whiteravens.dietapp.ui.screens.profiles.OwnTargetsTyped
import net.whiteravens.dietapp.ui.screens.profiles.ProfileField
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * A new plan for the profile of the route ([PROFILE_ID]), from the day the route names
 * ([START_DATE]) or from today: its days, what it is made for where that differs from the
 * profile, the preferences it applies and each day's own options. A plan that could only be
 * filled outside its limits is not made: what stands in the way is said, and the same plan is
 * asked for again once the user lets those limits give way. A field the API refuses is marked
 * with the reason it gives until it is changed.
 */
@HiltViewModel
class NewPlanViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val profiles: ProfileRepository,
    private val users: UserRepository,
    private val favorites: FavoriteRepository,
    private val plans: MealPlanRepository,
    private val server: ServerRepository,
) : ViewModel() {

    /** A plan refused for its limits: what stands in the way, what was let give way already, and what was asked. */
    data class InTheWay(val needed: RelaxationNeeded, val allowed: List<String>, val ask: PlanAsk)

    data class UiState(
        val loading: Boolean = true,
        val profile: ProfileDetails? = null,
        /** The profile's own daily target, which an empty field of the form stands for. */
        val profileTarget: Int? = null,
        /** The recipes the profile marked and did not mark to avoid: what a meal can be locked to. */
        val liked: List<MarkedRecipe> = emptyList(),
        val sets: List<FavoriteSet> = emptyList(),
        /** Why the favourites or their sets could not be read. */
        val favoritesFailed: Throwable? = null,
        val form: NewPlanForm = NewPlanForm(startDate = LocalDate.now()),
        val showProblems: Boolean = false,
        /** The fields the API refused in the last plan asked for, until each is changed. */
        val refusals: PlanRefusals = PlanRefusals(),
        val generating: Boolean = false,
        val error: Throwable? = null,
        val inTheWay: InTheWay? = null,
        /** The plan made: the form is done. */
        val made: String? = null,
        /** Another plan of the profile holds some of the days chosen. */
        val overlaps: Boolean = false,
        /** The account's other profiles, by id and name: whom a plan can be made together with. */
        val others: List<Pair<String, String>> = emptyList(),
        /** Of [others], those that prefer breakfasts without meat or fish: a plan made together with one starts with them. */
        val othersMeatless: Set<String> = emptySet(),
        /** Of [others], those that prefer sweet breakfasts, which are of their own plan alone. */
        val othersSweet: Set<String> = emptySet(),
        /** The fields of the custom diet's targets the API refused when they were to be kept, until each is changed. */
        val ownRefusals: Map<ProfileField, FieldRefusal> = emptyMap(),
        /** The custom diet's targets could not be kept in the profile, so no plan was made. */
        val targetsFailed: Throwable? = null,
    ) {
        /** The diet and the number of meals the plan is made for: the form's, or the profile's. */
        val planDiet: String get() = form.dietType ?: profile?.figures?.dietType ?: "balanced"
        val planMealCount: Int get() = form.mealCount ?: profile?.figures?.mealCount ?: 3

        /**
         * What the form holds the breakfasts to: as chosen, else as the profile prefers. Of a plan made together, without
         * meat or fish is for both plans, on where either profile prefers it, and sweet is this profile's alone.
         */
        val breakfasts: BreakfastChoice
            get() = BreakfastChoice(
                meatless = form.meatless ?: (profile?.preferences?.meatlessBreakfasts == true || form.withProfileId in othersMeatless),
                sweet = form.sweet ?: (profile?.preferences?.sweetBreakfasts == true),
            )

        /** Whether every plan made has sweet breakfasts where this one does: of a plan made together, the other's as well. */
        val sweetForAll: Boolean get() = form.withProfileId == null || form.withProfileId in othersSweet

        /** What the plan is asked for: as the form holds it, and off on a diet whose catalogue has too few such breakfasts for a week. */
        fun breakfastsSent(rules: InstanceRules?): BreakfastChoice = BreakfastChoice(
            meatless = breakfasts.meatless && (meatFreeDiet(planDiet) || rules?.meatlessBreakfasts?.tooFew(planDiet) == null),
            sweet = breakfasts.sweet && rules?.sweetBreakfasts?.tooFew(planDiet) == null,
        )

        /** The plan is made to the custom diet and the profile has no targets for it: the form asks for them. */
        val asksTargets: Boolean get() = form.dietType == "custom" && profile != null && profile.figures.customMacroSplit == null

        /** A calorie target of the plan's own, where the form holds one a plan may be made to. */
        val planTarget: Int?
            get() = form.calorieTarget.trim().toIntOrNull()?.takeIf { it in PlanChoices.CALORIE_TARGETS }

        /**
         * Protein per kilogram of the custom diet held at a limit at the plan's own target: the profile's, or the one
         * the form asks for while it fits the profile's target. The plan holds it there, and the form says so.
         */
        val heldAtPlan: PerKgSplit?
            get() {
                val target = planTarget ?: return null
                val figures = profile?.figures ?: return null
                if (planDiet != "custom") return null
                val at = if (asksTargets) {
                    if (form.own.fault(profileTarget, figures.weightKg) != null) return null
                    form.own.perKgAt(target, figures.weightKg)
                } else {
                    val perKg = figures.customProteinPerKg ?: return null
                    val split = figures.customMacroSplit ?: return null
                    perKgSplit(perKg, split.fat, figures.weightKg, target)
                }
                return at?.takeIf { it.held }
            }

        /** What is wrong with the targets asked for, once making the plan was refused for it, at the profile's own target and weight. */
        val ownFault: OwnFault?
            get() = if (showProblems && asksTargets) form.own.fault(profileTarget, profile?.figures?.weightKg) else null
    }

    private val profileId: String = checkNotNull(savedStateHandle[PROFILE_ID]) { "A new plan is made for a profile" }

    /** The day the plan begins on, where the route names one: the calendar's free day that was chosen. */
    private val startDate: LocalDate = savedStateHandle.get<String>(START_DATE)?.let(LocalDate::parse) ?: LocalDate.now()

    private val _state = MutableStateFlow(UiState(form = NewPlanForm(startDate = startDate)))
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** What the instance's catalogue holds and the most a recipe repeats where it sets one; null until it has said. */
    val rules: StateFlow<InstanceRules?> = server.rules.asScreenState(viewModelScope)

    private var askingOverlap: Job? = null

    init {
        load()
        askOverlap(pause = false)
        if (server.rules.value == null) viewModelScope.launch { server.refresh() }
    }

    /** The language the recipes a meal can be locked to are named in. */
    private var likedIn = appLanguage()

    /**
     * The form shown again: the recipes a meal can be locked to are named in the language the application speaks now, where
     * it went over to another one meanwhile. What the form holds stays.
     */
    fun shownAgain() {
        val language = appLanguage()
        if (likedIn == language) return
        viewModelScope.launch {
            val marked = attempt { favorites.marked(profileId) }.getOrNull() ?: return@launch
            likedIn = language
            _state.update { it.copy(liked = marked.filter(::mayBePlanned)) }
        }
    }

    /** What a profile marked to avoid is nothing to put into a plan: the API would refuse it. */
    private fun mayBePlanned(marked: MarkedRecipe) = marked.sentiment != "avoid"

    /** Reads the favourites and their sets again, which the form could not read with the profile. */
    fun readFavorites() {
        _state.update { it.copy(favoritesFailed = null) }
        viewModelScope.launch {
            val sets = async { attempt { favorites.sets(profileId) } }
            val marked = attempt { favorites.marked(profileId) }
            _state.update {
                it.copy(
                    liked = marked.getOrNull()?.filter(::mayBePlanned) ?: it.liked,
                    sets = sets.await().getOrDefault(it.sets),
                    favoritesFailed = marked.exceptionOrNull() ?: sets.await().exceptionOrNull(),
                )
            }
        }
    }

    fun load() {
        likedIn = appLanguage()
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val target = async { attempt { users.calorieTarget(profileId) }.getOrNull() }
            val marked = async { attempt { favorites.marked(profileId) } }
            val sets = async { attempt { favorites.sets(profileId) } }
            // Whom the plan can be made together with: what fails to come leaves the field out.
            val others = async { attempt { profiles.profiles() }.getOrDefault(emptyList()).filter { it.id != profileId } }
            attempt { profiles.profile(profileId) }
                .onSuccess { profile ->
                    _state.update {
                        it.copy(
                            loading = false,
                            profile = profile,
                            // The days start from the kinds of the profile's week.
                            form = it.form.copy(week = profile.figures.weekKinds),
                            profileTarget = target.await()?.dailyTarget?.roundToInt(),
                            liked = marked.await().getOrDefault(emptyList()).filter(::mayBePlanned),
                            sets = sets.await().getOrDefault(emptyList()),
                            favoritesFailed = marked.await().exceptionOrNull() ?: sets.await().exceptionOrNull(),
                            others = others.await().map { other -> other.id to other.figures.name },
                            othersMeatless = others.await().filter { other -> other.preferences.meatlessBreakfasts }.map { it.id }.toSet(),
                            othersSweet = others.await().filter { other -> other.preferences.sweetBreakfasts }.map { it.id }.toSet(),
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e) } }
        }
    }

    fun edit(change: (NewPlanForm) -> NewPlanForm) {
        val before = _state.value.form.dates
        _state.update {
            val now = change(it.form)
            // The targets' refusal is said until they are changed.
            val ownChanged = now.own != it.form.own
            it.copy(
                form = now,
                error = null,
                refusals = it.refusals.after(it.form, now),
                ownRefusals = if (ownChanged) emptyMap() else it.ownRefusals,
                targetsFailed = if (ownChanged) null else it.targetsFailed,
            )
        }
        if (_state.value.form.dates != before) askOverlap(pause = true)
    }

    /** Whether another plan holds days of the form, asked once the choice has paused; what fails to come says nothing. */
    private fun askOverlap(pause: Boolean) {
        askingOverlap?.cancel()
        val dates = _state.value.form.dates
        if (dates.isEmpty()) {
            _state.update { it.copy(overlaps = false) }
            return
        }
        askingOverlap = viewModelScope.launch {
            if (pause) delay(ASK_PAUSE_MILLIS)
            val overlaps = attempt { plans.holdsDays(profileId, dates.first().toString(), dates.last().toString()) }.getOrDefault(false)
            _state.update { it.copy(overlaps = overlaps) }
        }
    }

    fun editDay(date: LocalDate, change: (DayDraft) -> DayDraft) = edit { form -> form.copy(days = form.days + (date to change(form.day(date)))) }

    fun generate() {
        val current = _state.value
        val profile = current.profile
        if (current.generating || profile == null) return
        val own = current.form.own
        // Targets the form says are wrong are not kept, and no plan is made to them.
        if (current.asksTargets && (own.notNumbers.isNotEmpty() || own.fault(current.profileTarget, profile.figures.weightKg) != null)) {
            _state.update { it.copy(showProblems = true) }
            return
        }
        _state.update { it.copy(generating = true, error = null, inTheWay = null, targetsFailed = null) }
        viewModelScope.launch {
            // The meals of a day are the instance's to say: read where they have not been yet.
            if (server.rules.value == null) server.refresh()
            val ask = current.form.ask(
                profileId,
                current.planMealCount,
                current.sets,
                server.rules.value?.mealSlots.orEmpty(),
                current.breakfastsSent(server.rules.value),
            )
            if (ask == null) {
                _state.update { it.copy(generating = false, showProblems = true) }
                return@launch
            }
            if (current.asksTargets && !keepTargets(profile, own)) return@launch
            send(ask)
        }
    }

    /**
     * Keeps the custom diet's targets the form asked for in the profile, as its own form keeps them, before a plan is
     * made to them: protein per kilogram only where it is the way, so that a split named alone is the split's. What
     * the API refuses is said at its field, and nothing more is done.
     */
    private suspend fun keepTargets(profile: ProfileDetails, own: OwnTargetsTyped): Boolean {
        val perKg = own.perKgValue()
        val parts = if (perKg != null) setOf("customMacroSplit", "customProteinPerKg") else setOf("customMacroSplit")
        val figures = profile.figures.copy(customMacroSplit = own.split(), customProteinPerKg = perKg)
        return attempt { profiles.change(profileId, figures, parts) }
            .onSuccess { kept -> _state.update { it.copy(profile = kept) } }
            .onFailure { e ->
                val refused = (e as? ApiException)?.fieldRefusals.orEmpty()
                    .mapNotNull { (path, refusal) -> ProfileField.entries.firstOrNull { it.path == path }?.let { it to refusal } }
                    .toMap()
                _state.update { it.copy(generating = false, ownRefusals = refused, targetsFailed = e) }
            }
            .isSuccess
    }

    /** Asks for the same plan again, letting the limits that stood in the way give way too. */
    fun letGiveWay() {
        val inTheWay = _state.value.inTheWay ?: return
        val allowed = inGiveWayOrder(server.rules.value?.relaxations.orEmpty(), inTheWay.allowed + inTheWay.needed.needs)
        // The form says from here on what the plan was let do.
        edit { it.copy(mayGiveWay = allowed) }
        send(inTheWay.ask.copy(allowRelaxations = allowed))
    }

    fun dismissInTheWay() {
        _state.update { it.copy(inTheWay = null) }
    }

    private fun send(ask: PlanAsk) {
        _state.update { it.copy(generating = true, error = null, inTheWay = null, refusals = PlanRefusals()) }
        viewModelScope.launch {
            attempt { plans.generate(ask) }
                .onSuccess { plan -> _state.update { it.copy(generating = false, made = plan.id) } }
                .onFailure { e ->
                    val needed = plans.relaxationNeeded(e)
                    val refusals = PlanRefusals.of((e as? ApiException)?.fieldRefusals.orEmpty(), ask)
                    _state.update {
                        when {
                            needed != null -> it.copy(generating = false, inTheWay = InTheWay(needed, ask.allowRelaxations, ask))
                            // The fields say why; what the form has no field for is said as well.
                            refusals != PlanRefusals() -> it.copy(generating = false, refusals = refusals, error = e.takeIf { refusals.elsewhere.isNotEmpty() })
                            else -> it.copy(generating = false, error = e)
                        }
                    }
                }
        }
    }

    companion object {
        /** How long a choice of days has to pause before the API is asked about them. */
        const val ASK_PAUSE_MILLIS = 400L

        /** The route's argument naming the profile the plan is made for. */
        const val PROFILE_ID = "profileId"

        /** The route's argument naming the day the plan begins on, if it is not today. */
        const val START_DATE = "startDate"
    }
}
