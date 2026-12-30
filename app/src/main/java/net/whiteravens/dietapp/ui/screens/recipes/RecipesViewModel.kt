// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.config.appLanguage
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.domain.AiModes
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.RecipeFilter
import net.whiteravens.dietapp.domain.RecipePage
import net.whiteravens.dietapp.ui.common.ReadingAnew
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.common.attempt
import java.io.IOException
import javax.inject.Inject

/**
 * The recipe library as the web's page has it: the shared recipes and the account's own, narrowed
 * by every filter the API takes, a page at a time; the words are looked for once typing pauses. The
 * account's own recipes are a tab of their own, each to be suggested for the shared library or
 * deleted. What a profile marked and favours narrows the library for the profile chosen.
 */
@HiltViewModel
class RecipesViewModel @Inject constructor(
    private val recipes: RecipeRepository,
    private val users: UserRepository,
    private val profiles: ProfileRepository,
    server: ServerRepository,
) : ViewModel() {

    /** What the instance names: the cuisines a recipe may be of among them. */
    val rules: StateFlow<InstanceRules?> = server.rules.asScreenState(viewModelScope)

    enum class Tab { LIBRARY, MINE }

    /** What the catalogue has for the words typed into the filter of ingredients. */
    data class IngredientSearch(
        val text: String = "",
        val found: List<IngredientChoice> = emptyList(),
        val searched: Boolean = false,
        /** Why it could not be asked. */
        val failed: Throwable? = null,
    )

    data class UiState(
        val tab: Tab = Tab.LIBRARY,
        val filter: RecipeFilter = RecipeFilter(),
        val loading: Boolean = true,
        val items: List<Recipe> = emptyList(),
        val page: Int = 1,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
        /** Why the next page could not be read: it is asked for again from the end of the list, the pages read staying. */
        val moreError: Throwable? = null,
        /** The account's profiles, whose marks and favourite ingredients can narrow the library; null until they are read. */
        val profiles: List<Profile>? = null,
        /** Whether the account has a model to ask; null until that is known. */
        val aiOn: Boolean? = null,
        val ingredientSearch: IngredientSearch = IngredientSearch(),
        /** The recipe of one's own being suggested for the shared library or deleted. */
        val changing: String? = null,
        /** What came of suggesting a recipe for the shared library: sent, or why not. */
        val submitted: Result<Unit>? = null,
        val error: Throwable? = null,
        /** The figures of the filters the API refused in the last reading, by the name it gives them, with its reasons. */
        val filterRefused: Map<String, FieldRefusal> = emptyMap(),
        /** A read asked for by pulling the screen down is under way. */
        val pulled: Boolean = false,
        /** When what is shown was read, in the phone's milliseconds; null before the first answer. */
        val readAt: Long? = null,
        /** Reading it anew failed for want of a network: what is shown is as it was at [readAt]. */
        val offline: Boolean = false,
    )

    /** The words of the search field as typed; looked for once typing pauses. */
    val query = MutableStateFlow("")

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var ingredientJob: Job? = null
    private val again = ReadingAnew()

    init {
        readProfiles()
        viewModelScope.launch {
            val aiOn = attempt { users.me() }.getOrNull()?.let { it.aiMode != AiModes.NONE }
            _state.update { it.copy(aiOn = aiOn) }
        }
        followAiMode()
        load()
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            query.drop(1).debounce(350).distinctUntilChanged().collect { words ->
                _state.update { it.copy(filter = it.filter.copy(search = words)) }
                load()
            }
        }
    }

    /**
     * Reads the account's profiles; those read before stay where they cannot be. The marks and the favourites of a profile
     * the account no longer has narrow the library no more, and the first is the one to choose from.
     */
    private fun readProfiles() {
        viewModelScope.launch {
            val found = attempt { users.profiles() }.getOrNull() ?: return@launch
            val filter = _state.value.filter
            val stays = found.any { it.id == filter.profileId }
            _state.update {
                it.copy(profiles = found, filter = if (stays) it.filter else it.filter.copy(profileId = found.firstOrNull()?.id, marked = null, favoriteIngredients = false))
            }
            if (!stays && (filter.marked != null || filter.favoriteIngredients)) load()
        }
    }

    fun retry() = load()

    /**
     * Reads the recipes shown and the profiles again when the screen is shown again, a mark, a recipe
     * of one's own or a profile changed elsewhere; on coming back to the front only as often as
     * [ReadingAnew] lets it.
     */
    fun shownAgain(cameToTheFront: Boolean) {
        if (again.due(cameToTheFront)) readAnew()
    }

    /** Reads the recipes shown and the profiles again at once, the screen pulled down. */
    fun pull() {
        if (_state.value.pulled) return
        _state.update { it.copy(pulled = true) }
        readAnew()
    }

    /**
     * Reads again every page shown so far, so that the list keeps its place, and puts them in the
     * place of what is shown once all are there. Nothing while the list is being read anew from its
     * first page; what changed on this screen while they were read stays.
     */
    private fun readAnew() {
        readProfiles()
        val shown = _state.value
        if (shown.loading || shown.loadingMore || shown.error != null && shown.items.isEmpty()) {
            if (shown.error != null && !shown.loading) load()
            return _state.update { it.copy(pulled = false) }
        }
        again.begun()
        searchJob = viewModelScope.launch {
            attempt { (1..shown.page).map { page(shown, it) } }
                .onSuccess { pages ->
                    _state.update {
                        // The profiles read meanwhile may have named the first to choose from: nothing is narrowed by that alone.
                        val asAsked = it.filter.copy(profileId = shown.filter.profileId) == shown.filter
                        if (it.items !== shown.items || it.tab != shown.tab || !asAsked) return@update it.copy(pulled = false)
                        val last = pages.last()
                        it.copy(
                            items = pages.flatMap { page -> page.items },
                            page = last.page,
                            hasMore = last.page < last.totalPages,
                            moreError = null,
                            pulled = false,
                            readAt = System.currentTimeMillis(),
                            offline = false,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(pulled = false, offline = e is IOException) } }
            nameIngredients()
        }
    }

    /** The language the ingredients the library is narrowed by are named in. */
    private var namedIn = appLanguage()

    /**
     * Has the ingredients the library is narrowed by named in the language the application speaks now, where it went over to
     * another one since. Once the recipes are read, which are the ones asked for whatever the names are.
     */
    private suspend fun nameIngredients() {
        val language = appLanguage()
        if (language == namedIn) return
        val named = attempt { profiles.ingredientsOf(_state.value.filter.ingredients.map { it.id }) }.getOrNull()?.associateBy { it.id } ?: return
        namedIn = language
        _state.update { it.copy(filter = it.filter.copy(ingredients = it.filter.ingredients.map { one -> named[one.id] ?: one })) }
    }

    /** AI turned on or off in the account's settings shows here as soon as it is. */
    private fun followAiMode() {
        viewModelScope.launch { users.aiModeChanges.collect { mode -> _state.update { it.copy(aiOn = mode != AiModes.NONE) } } }
    }

    fun selectTab(tab: Tab) {
        if (_state.value.tab == tab) return
        _state.update { it.copy(tab = tab, submitted = null) }
        load()
    }

    /** Narrows the library as [filter] says, from its first page. */
    fun narrow(filter: RecipeFilter) {
        _state.update { it.copy(filter = filter.copy(search = it.filter.search)) }
        load()
    }

    fun clearFilters() = narrow(_state.value.filter.cleared())

    /** Reads the page after those shown, below them; asked again after it could not be read, the same page. */
    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || s.loading || !s.hasMore) return
        _state.update { it.copy(loadingMore = true, moreError = null) }
        searchJob = viewModelScope.launch {
            attempt { page(s, s.page + 1) }
                .onSuccess { pageResult ->
                    _state.update {
                        it.copy(
                            items = it.items + pageResult.items,
                            page = pageResult.page,
                            hasMore = pageResult.page < pageResult.totalPages,
                            loadingMore = false,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(loadingMore = false, moreError = e) } }
        }
    }

    /** What the catalogue has for [text]: asked once two letters are typed and typing pauses. */
    fun searchIngredients(text: String) {
        _state.update { it.copy(ingredientSearch = IngredientSearch(text = text)) }
        ingredientJob?.cancel()
        if (text.trim().length < SEARCH_FROM) return
        ingredientJob = viewModelScope.launch {
            delay(SEARCH_DELAY_MS)
            val found = attempt { profiles.ingredients(text.trim()) }
            _state.update {
                if (it.ingredientSearch.text != text) it
                else it.copy(ingredientSearch = IngredientSearch(text, found.getOrDefault(emptyList()), searched = found.isSuccess, failed = found.exceptionOrNull()))
            }
        }
    }

    /** Puts a recipe of one's own before the curators for the library everyone shares; it is offered to them no more. */
    fun submit(id: String) = change(id) {
        val sent = attempt { recipes.submit(id) }
        _state.update { state ->
            state.copy(
                changing = null,
                submitted = sent.map { },
                items = if (sent.isSuccess) state.items.map { if (it.id == id) it.copy(submitted = true) else it } else state.items,
            )
        }
    }

    /** What a recipe's removal or its suggestion came to is put away. */
    fun outcomeSeen() = _state.update { it.copy(error = null, submitted = null) }

    /** Deletes a recipe of one's own; the plans that hold it keep it. */
    fun delete(id: String) = change(id) {
        attempt { recipes.delete(id) }
            .onSuccess { _state.update { it.copy(changing = null, items = it.items.filterNot { recipe -> recipe.id == id }) } }
            .onFailure { e -> _state.update { it.copy(changing = null, error = e) } }
    }

    private fun change(id: String, block: suspend () -> Unit) {
        if (_state.value.changing != null) return
        _state.update { it.copy(changing = id, submitted = null, error = null) }
        viewModelScope.launch { block() }
    }

    /** Reads the list anew from its first page: the page or the reading again on its way is dropped, and waited for no longer. */
    private fun load() {
        again.begun()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    loadingMore = false,
                    pulled = false,
                    items = emptyList(),
                    page = 1,
                    hasMore = false,
                    error = null,
                    moreError = null,
                    filterRefused = emptyMap(),
                )
            }
            attempt { page(_state.value, 1) }
                .onSuccess { pageResult ->
                    _state.update {
                        it.copy(
                            loading = false,
                            items = pageResult.items,
                            readAt = System.currentTimeMillis(),
                            offline = false,
                            page = pageResult.page,
                            hasMore = pageResult.page < pageResult.totalPages,
                        )
                    }
                }
                .onFailure { e ->
                    // Figures of the filters the API refused are said in the window of filters, where they are typed.
                    val refused = (e as? ApiException)?.fieldRefusals.orEmpty()
                    _state.update { it.copy(loading = false, error = e.takeIf { refused.isEmpty() }, filterRefused = refused) }
                }
        }
    }

    private suspend fun page(state: UiState, page: Int): RecipePage =
        if (state.tab == Tab.MINE) recipes.mine(page) else recipes.search(state.filter, page)

    companion object {
        /** How many letters a search of the catalogue's ingredients starts at. */
        const val SEARCH_FROM = 2

        /** How long typing pauses before the catalogue is asked. */
        private const val SEARCH_DELAY_MS = 300L
    }
}
