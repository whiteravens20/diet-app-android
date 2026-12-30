// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.config.appLanguage
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.PreferencesChange
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.ProfilePreferences
import net.whiteravens.dietapp.domain.allergensOffered
import net.whiteravens.dietapp.domain.cuisinesOffered
import net.whiteravens.dietapp.ui.common.ReadingAnew
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.common.attempt
import java.io.IOException
import javax.inject.Inject

/**
 * The account's profiles: the list, a profile deleted, the first one's steps when there is none,
 * and each profile's preferences changed in place. A change of preferences sends the part that
 * changed alone, and is shown from the moment it was chosen; it is taken back when it is refused.
 */
@HiltViewModel
class ProfilesViewModel @Inject constructor(
    private val profiles: ProfileRepository,
    private val users: UserRepository,
    private val units: WeightUnits,
    private val server: ServerRepository,
) : ViewModel() {

    /** A list of ingredients a profile keeps among its preferences. */
    enum class IngredientList { FAVOURITE, DISLIKED, AVOIDED }

    /**
     * What a picker of ingredients has typed, what the catalogue found for it, and the results
     * ticked to be added together. A tick outlives a new search, but only what the search shows
     * is added.
     */
    data class Search(
        val text: String = "",
        val found: List<IngredientChoice> = emptyList(),
        val searched: Boolean = false,
        /** Why the catalogue could not be asked about the words as they are typed now. */
        val failed: Throwable? = null,
        val ticked: Set<String> = emptySet(),
    ) {
        /** What the search shows of the catalogue: none the list holds already, [SHOWN_RESULTS] at most. */
        fun shown(saved: List<String>): List<IngredientChoice> = found.filter { it.id !in saved }.take(SHOWN_RESULTS)

        /** The ticked ones the search shows: what "Add the ticked" adds. */
        fun chosen(saved: List<String>): List<IngredientChoice> = shown(saved).filter { it.id in ticked }
    }

    data class UiState(
        val loading: Boolean = true,
        val list: List<ProfileDetails> = emptyList(),
        val loadError: Throwable? = null,
        /** A change refused outside the form: a preference, or a profile that could not be deleted. */
        val error: Throwable? = null,
        val deleting: Boolean = false,
        /** A change of preferences on its way to the API, and the profile it is for. */
        val sending: Pair<String, PreferencesChange>? = null,
        /** The names of the ingredients the profiles keep, by their ids. */
        val names: Map<String, String> = emptyMap(),
        val searches: Map<Pair<String, IngredientList>, Search> = emptyMap(),
        /** The profile the first profile's steps have just made: the screen says what comes next. */
        val made: Profile? = null,
        val unit: WeightUnit,
        /** A read asked for by pulling the screen down is under way. */
        val pulled: Boolean = false,
        /** When what is shown was read, in the phone's milliseconds; null before the first answer. */
        val readAt: Long? = null,
        /** Reading it anew failed for want of a network: what is shown is as it was at [readAt]. */
        val offline: Boolean = false,
        /**
         * The kin of what was last added to a list of foods to avoid or not liked, by the profile and the list: offered
         * until each is taken or the offer is declined.
         */
        val kin: Map<Pair<String, IngredientList>, List<IngredientChoice>> = emptyMap(),
    ) {
        /** The preferences of [profile] as the screen shows them: what is kept, with what is being sent on top. */
        fun preferencesOf(profile: ProfileDetails): Shown {
            val change = sending?.takeIf { it.first == profile.id }?.second
            val kept = profile.preferences
            return Shown(
                allergens = change?.allergens ?: profile.figures.allergens,
                favourite = change?.favoriteIngredientIds ?: kept.favoriteIngredientIds,
                disliked = change?.dislikedIngredientIds ?: kept.dislikedIngredientIds,
                avoided = change?.excludedIngredientIds ?: kept.excludedIngredientIds,
                cuisines = change?.preferredCuisines ?: kept.preferredCuisines,
                breakfasts = BreakfastChoice(
                    meatless = change?.meatlessBreakfasts ?: kept.meatlessBreakfasts,
                    sweet = change?.sweetBreakfasts ?: kept.sweetBreakfasts,
                ),
            )
        }
    }

    /** A profile's preferences as they are shown. */
    data class Shown(
        val allergens: List<String>,
        val favourite: List<String>,
        val disliked: List<String>,
        val avoided: List<String>,
        val cuisines: List<String>,
        val breakfasts: BreakfastChoice = BreakfastChoice(),
    ) {
        fun ids(list: IngredientList): List<String> = when (list) {
            IngredientList.FAVOURITE -> favourite
            IngredientList.DISLIKED -> disliked
            IngredientList.AVOIDED -> avoided
        }
    }

    private val _state = MutableStateFlow(UiState(unit = units.of(null)))
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** How many profiles the instance allows an account, and what its catalogue holds; null until it has said. */
    val rules: StateFlow<InstanceRules?> = server.rules.asScreenState(viewModelScope)

    private val searching = mutableMapOf<Pair<String, IngredientList>, Job>()
    private val again = ReadingAnew()

    /** The read of the profiles under way, which one asked for later ends: the older answer is not what is shown last. */
    private var reading: Job? = null

    init {
        load()
    }

    /** Reads the profiles again: on opening, on coming back from a form, and on asking. */
    fun load() {
        again.begun()
        reading?.cancel()
        reading = viewModelScope.launch {
            if (server.rules.value == null) launch { server.refresh() }
            val before = _state.value.list
            val unit = attempt { users.me() }.getOrNull()?.let { units.of(it.weightUnit) }
            attempt { profiles.profiles() }
                .onSuccess { list ->
                    // A preference changed or a profile deleted while this was read was answered after it: what is shown is newer.
                    val current = _state.value.loading || _state.value.list === before
                    _state.update {
                        if (current) it.copy(loading = false, list = list, loadError = null, unit = unit ?: it.unit, pulled = false, readAt = System.currentTimeMillis(), offline = false)
                        else it.copy(pulled = false)
                    }
                    if (current) nameIngredientsOf(list)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, loadError = e, unit = unit ?: it.unit, pulled = false, offline = e is IOException && it.list.isNotEmpty()) } }
        }
    }

    /**
     * Reads the profiles again when the screen is shown again, from a form that saved one among others;
     * on coming back to the front only as often as [ReadingAnew] lets it.
     */
    fun shownAgain(cameToTheFront: Boolean) {
        if (again.due(cameToTheFront)) load()
    }

    /** Reads the profiles again at once, the screen pulled down. */
    fun pull() {
        if (_state.value.pulled) return
        _state.update { it.copy(pulled = true) }
        load()
    }

    /** The first profile's steps made [profile]: the list is read again, and says what comes next. */
    fun made(profile: Profile) {
        _state.update { it.copy(made = profile) }
        load()
    }

    /** Why a change was not made is put away. */
    fun failureSeen() = _state.update { it.copy(error = null) }

    fun delete(profile: ProfileDetails) {
        if (_state.value.deleting) return
        _state.update { it.copy(deleting = true, error = null) }
        viewModelScope.launch {
            attempt { profiles.delete(profile.id) }
                .onSuccess {
                    _state.update { state ->
                        state.copy(
                            deleting = false,
                            list = state.list.filterNot { it.id == profile.id },
                            made = state.made?.takeUnless { it.id == profile.id },
                        )
                    }
                    load()
                }
                .onFailure { e -> _state.update { it.copy(deleting = false, error = e) } }
        }
    }

    /** The allergens in the order the instance lists them, whatever order they were ticked in, and after them those it does not list to this app. */
    fun changeAllergens(profile: ProfileDetails, allergens: List<String>) {
        val listed = server.rules.value.allergensOffered
        change(profile, PreferencesChange(allergens = listed.filter { it in allergens } + allergens.filterNot { it in listed }))
    }

    fun changeMeatless(profile: ProfileDetails, meatless: Boolean) =
        change(profile, PreferencesChange(meatlessBreakfasts = meatless))

    fun changeSweet(profile: ProfileDetails, sweet: Boolean) =
        change(profile, PreferencesChange(sweetBreakfasts = sweet))

    /** The cuisines in the order the instance lists them, whatever order they were ticked in. */
    fun changeCuisines(profile: ProfileDetails, cuisines: List<String>) =
        change(profile, PreferencesChange(preferredCuisines = server.rules.value.cuisinesOffered.filter { it in cuisines }))

    /** A result of a picker's search ticked, or unticked. */
    fun tick(profileId: String, list: IngredientList, id: String) {
        val key = profileId to list
        _state.update { state ->
            val now = state.searches[key] ?: Search()
            state.copy(searches = state.searches + (key to now.copy(ticked = if (id in now.ticked) now.ticked - id else now.ticked + id)))
        }
    }

    /** The ticked results the search shows, added to the list at once; the search starts afresh. */
    fun addTicked(profile: ProfileDetails, list: IngredientList) {
        val ids = _state.value.preferencesOf(profile).ids(list)
        val chosen = _state.value.searches[profile.id to list]?.chosen(ids).orEmpty()
        if (_state.value.sending != null || chosen.isEmpty()) return
        _state.update { state ->
            state.copy(
                names = state.names + chosen.associate { it.id to it.name },
                searches = state.searches + ((profile.id to list) to Search()),
            )
        }
        searching.remove(profile.id to list)?.cancel()
        change(profile, list.change(ids + chosen.map { it.id }))
        if (list != IngredientList.FAVOURITE) offerKin(profile.id, list, chosen, ids + chosen.map { it.id })
    }

    /** Offers the kin of what was [added] to a list of foods to avoid or not liked that the list does not [hold], by their names. */
    private fun offerKin(profileId: String, list: IngredientList, added: List<IngredientChoice>, hold: List<String>) {
        val key = profileId to list
        val kinIds = added.flatMap { it.kin }.distinct().filterNot { it in hold }
        _state.update { it.copy(kin = it.kin - key) }
        if (kinIds.isEmpty()) return
        viewModelScope.launch {
            attempt { profiles.ingredientsOf(kinIds) }.onSuccess { found ->
                _state.update { state ->
                    state.copy(kin = state.kin + (key to found), names = state.names + found.associate { it.id to it.name })
                }
            }
        }
    }

    /** A food of the kin offered, added to the list as well; the rest stays offered. */
    fun addKin(profile: ProfileDetails, list: IngredientList, kin: IngredientChoice) {
        val ids = _state.value.preferencesOf(profile).ids(list)
        if (_state.value.sending != null || kin.id in ids) return
        val key = profile.id to list
        _state.update { state -> state.copy(kin = state.kin + (key to state.kin[key].orEmpty().filterNot { it.id == kin.id })) }
        change(profile, list.change(ids + kin.id))
    }

    /** The kin offered are not wanted: the offer goes. */
    fun declineKin(profileId: String, list: IngredientList) = _state.update { it.copy(kin = it.kin - (profileId to list)) }

    fun remove(profile: ProfileDetails, list: IngredientList, id: String) {
        change(profile, list.change(_state.value.preferencesOf(profile).ids(list) - id))
    }

    private fun IngredientList.change(ids: List<String>) = when (this) {
        IngredientList.FAVOURITE -> PreferencesChange(favoriteIngredientIds = ids)
        IngredientList.DISLIKED -> PreferencesChange(dislikedIngredientIds = ids)
        IngredientList.AVOIDED -> PreferencesChange(excludedIngredientIds = ids)
    }

    private fun change(profile: ProfileDetails, change: PreferencesChange) {
        if (_state.value.sending != null) return
        _state.update { it.copy(sending = profile.id to change, error = null) }
        viewModelScope.launch {
            attempt { profiles.updatePreferences(profile.id, change) }
                // The answer is the profile as it is now: shown in place of the one kept, so that nothing flickers back.
                .onSuccess { saved -> _state.update { state -> state.copy(sending = null, list = state.list.map { if (it.id == saved.id) saved else it }) } }
                .onFailure { e -> _state.update { it.copy(sending = null, error = e) } }
        }
    }

    /** What the catalogue has for [text], typed into one of a profile's pickers: asked once two letters are typed and typing pauses. */
    fun search(profileId: String, list: IngredientList, text: String) {
        val key = profileId to list
        _state.update { it.copy(searches = it.searches + (key to Search(text = text, ticked = it.searches[key]?.ticked.orEmpty()))) }
        searching.remove(key)?.cancel()
        if (text.trim().length < SEARCH_FROM) return
        searching[key] = viewModelScope.launch {
            delay(SEARCH_DELAY_MS)
            val found = attempt { profiles.ingredients(text.trim()) }
            _state.update { state ->
                val now = state.searches[key]
                if (now?.text != text) state
                else state.copy(searches = state.searches + (key to now.copy(found = found.getOrDefault(emptyList()), searched = found.isSuccess, failed = found.exceptionOrNull())))
            }
        }
    }

    /** The language the names of the ingredients the profiles keep were last asked for in. */
    private var namedIn = appLanguage()

    /**
     * Asks for the names of the ingredients the profiles keep that the screen has no name for: for all of them where the
     * application speaks another language than when they were asked for. What it has stays until the answer is there.
     */
    private suspend fun nameIngredientsOf(list: List<ProfileDetails>) {
        val language = appLanguage()
        val known = if (language == namedIn) _state.value.names else emptyMap()
        val ids = list.flatMap { it.preferences.ingredientIds() }.distinct().filterNot { it in known }
        if (ids.isEmpty()) return
        attempt { profiles.ingredientsOf(ids) }.onSuccess { found ->
            namedIn = language
            _state.update { state -> state.copy(names = state.names + found.associate { it.id to it.name }) }
        }
    }

    private fun ProfilePreferences.ingredientIds() = favoriteIngredientIds + dislikedIngredientIds + excludedIngredientIds

    companion object {
        /** How many letters a search of the catalogue starts at. */
        const val SEARCH_FROM = 2

        /** The most results of a search a picker shows. */
        const val SHOWN_RESULTS = 20

        /** How long typing pauses before the catalogue is searched. */
        const val SEARCH_DELAY_MS = 300L
    }
}
