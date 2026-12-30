// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.pantry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.data.sync.Waiting
import net.whiteravens.dietapp.di.ApplicationScope
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.PantryChange
import net.whiteravens.dietapp.domain.PantryRow
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.StockableIngredient
import net.whiteravens.dietapp.domain.frozenUntil
import net.whiteravens.dietapp.domain.portionCount
import net.whiteravens.dietapp.domain.portionsOf
import net.whiteravens.dietapp.domain.portionsUpTo
import net.whiteravens.dietapp.domain.PantryPortion
import net.whiteravens.dietapp.ui.common.GONE_WITHIN_MILLIS
import net.whiteravens.dietapp.ui.common.LaterRemoval
import net.whiteravens.dietapp.ui.common.ReadingAnew
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.common.attempt
import net.whiteravens.dietapp.ui.screens.profiles.ProfilesViewModel
import java.io.IOException
import java.text.Collator
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * A profile's pantry, as the web's page keeps it: its rows, each changed or taken out where it is
 * shown, and some of an ingredient of the catalogue put in, found by a part of its name. What the
 * API answers to a change is shown at once, and the pantry is read again after it, as a shopping
 * list may have changed it in the meantime. Without a network a change waits to be sent, shown over
 * the rows read; something put in that waits is taken out of the queue when it is taken out.
 */
@HiltViewModel
class PantryViewModel @Inject constructor(
    private val pantry: PantryRepository,
    private val users: UserRepository,
    private val queue: ChangeQueue,
    @ApplicationScope private val application: CoroutineScope,
    private val savedStateHandle: SavedStateHandle,
    server: ServerRepository,
) : ViewModel() {

    /** What the instance names: whether its pantry may be cleared at once among it. */
    val rules: StateFlow<InstanceRules?> = server.rules.asScreenState(viewModelScope)

    /** What could not be done: something put in, a row changed, a row taken out, a row put into the freezer, a row said to be still good. */
    enum class Failure { ADD, CHANGE, REMOVE, FREEZE, KEEP }

    /**
     * The window that clears the profile's pantry, while it is open: whether the freezer's packages go too, whether the
     * clearing is on its way, and why it was refused.
     */
    data class Clearing(val frozen: Boolean = false, val sending: Boolean = false, val failure: Throwable? = null)

    /** What went in last: [amount] of [unit] (a piece by its name) of [name], into the freezer in [portions] or fresh. */
    data class Added(val name: String, val amount: Double, val unit: String, val frozen: Boolean, val portions: Int)

    /**
     * What is being put into the pantry: the ingredient looked for and picked, how much of it in which unit, until when,
     * and whether into the freezer, in how many portions there.
     */
    data class AddForm(
        val search: String = "",
        val found: List<StockableIngredient> = emptyList(),
        /** Whether the catalogue has answered the words as they are typed now. */
        val searched: Boolean = false,
        /** Why the catalogue could not be asked about the words as they are typed now. */
        val searchFailed: Throwable? = null,
        val picked: StockableIngredient? = null,
        val quantity: String = "",
        val unit: String = "g",
        val bestBefore: LocalDate? = null,
        val frozen: Boolean = false,
        /** The day the freezer's box wrote itself, taken away with the box while nobody changed it. */
        val boxDay: LocalDate? = null,
        /** How many packages what goes into the freezer is split into, as typed. */
        val portions: String = "1",
    ) {
        /** The form with [text] looked for, nothing said of it yet. */
        fun lookingFor(text: String) = copy(search = text, found = emptyList(), searched = false, searchFailed = null)

        /** The amount typed, where it is more than nothing. */
        val amount: Double? get() = amountOf(quantity)?.takeIf { it > 0 }

        /** How many packages it goes into the freezer in, where the number typed is one the freezer takes; one for what is fresh. */
        val portionCount: Int? get() = if (frozen) portionCount(portions) else 1

        /** What each package holds, where the amount goes into them in at least one of its unit each; null where it does not. */
        val parts: List<Double>? get() {
            val count = portionCount ?: return null
            return portionsOf(amount ?: return null, count)
        }
    }

    data class UiState(
        val loadingProfiles: Boolean = true,
        /** A read asked for by pulling the screen down is under way. */
        val pulled: Boolean = false,
        /** When what is shown was read, in the phone's milliseconds; null before the first answer. */
        val readAt: Long? = null,
        /** Reading it anew failed for want of a network: what is shown is as it was at [readAt]. */
        val offline: Boolean = false,
        val profiles: List<Profile> = emptyList(),
        val profilesError: Throwable? = null,
        /** The profile whose pantry is shown. */
        val profileId: String? = null,
        val loading: Boolean = false,
        val rows: List<PantryRow> = emptyList(),
        val error: Throwable? = null,
        val form: AddForm = AddForm(),
        /** Whether the window things are put in with is open: it stays open for the next until it is closed. */
        val addWindow: Boolean = false,
        /** What went in last while the window was open, said in it until the next goes. */
        val lastAdded: Added? = null,
        /** Whether something is on its way into the pantry. */
        val adding: Boolean = false,
        /** The row whose change, or whose taking out, is on its way. */
        val changing: String? = null,
        /** What could not be done, and why. */
        val failed: Pair<Failure, Throwable>? = null,
        /** The changes of the pantries that wait to be sent, in the order they were made. */
        val waiting: List<Waiting> = emptyList(),
        /** The fresh row whose window of freezing is open. */
        val freezing: PantryRow? = null,
        /** How many packages it goes into the freezer in, as typed in its window: until something is, as the plans' portion makes it. */
        val freezePortions: String = "1",
        /** Whether a number of packages was typed in the window: the plans' portion then changes it no more. */
        val freezeTyped: Boolean = false,
        /** The size the profile's plans would take the row out of the freezer in, once the server has said it. */
        val freezePortion: PantryPortion? = null,
        /** Why the row of the open window could not be put into the freezer. */
        val freezeFailure: Throwable? = null,
        /** The fresh row whose amount the window of putting in shows, found again in its search. */
        val changingInWindow: String? = null,
        /** The row past its day whose "Nadal dobre" window is open, until it is saved or put away. */
        val keeping: PantryRow? = null,
        /** The day typed in that window, where one is: none keeps the row until its day or amount changes. */
        val keepDay: LocalDate? = null,
        /** The "Nadal dobre" on its way. */
        val keepSending: Boolean = false,
        /** Why the last "Nadal dobre" was refused, shown in its window. */
        val keepFailure: Throwable? = null,
        /** The window that clears the pantry, while it is open. */
        val clearing: Clearing? = null,
    ) {
        val busy: Boolean get() = adding || changing != null

        /** A change of the profile's pantry waits to be sent: a clearing sent before it would leave it to come back after. */
        val pantryWaits: Boolean get() = waiting.any { profileOf(it.change) == profileId }

        /** The rows shown: as read, with the changes of the profile's pantry that wait to be sent over them. */
        val shownRows: List<PantryRow> get() = rows.withWaiting(profileId, waiting.map(Waiting::change))

        /** The rows with a change that waits to be sent: something put in, under its key, or a row changed. */
        val waitingRows: Set<String> get() = waiting.mapNotNullTo(mutableSetOf()) { waiting ->
            when (val change = waiting.change) {
                is QueuedChange.PantryAdded -> change.key.takeIf { change.profileId == profileId }
                is QueuedChange.PantryChanged -> change.id.takeIf { change.profileId == profileId }
                is QueuedChange.PantryFrozen -> change.id.takeIf { change.profileId == profileId }
                else -> null
            }
        }

        /** What is put in and waits to be sent, by its key: the change in the queue that takes it out again. */
        val waitingAdditions: Map<String, Long> get() =
            waiting.mapNotNull { waiting -> (waiting.change as? QueuedChange.PantryAdded)?.let { it.key to waiting.id } }.toMap()

        /**
         * The rows under their categories, each category where its first row comes, as the web's page groups them, and
         * by name in each, a food's packages in the freezer right after its fresh row, the one going off first first.
         */
        val groups: List<Pair<String, List<PantryRow>>> get() {
            val byName = Collator.getInstance()
            return shownRows.groupBy { it.category }.toList().map { (category, rows) ->
                category to rows.sortedWith(
                    compareBy<PantryRow, String>(byName) { it.name }.thenBy { it.frozen }.thenBy(nullsLast()) { it.bestBefore },
                )
            }
        }

        /** The number each package in the freezer is told by, where its food has more than one: in the order they stand. */
        val packageNumbers: Map<String, Int> get() = groups.flatMap { (_, rows) ->
            rows.filter { it.frozen }.groupBy { it.ingredientId }.values.filter { it.size > 1 }
                .flatMap { packages -> packages.mapIndexed { index, row -> row.id to index + 1 } }
        }.toMap()

        /**
         * The ingredients found, as many as the web's list offers. One the pantry holds fresh says so, and is that row's to
         * change the amount of ([heldFresh]), unless it goes into the freezer, as a package of its own.
         */
        val offered: List<StockableIngredient> get() = form.found.take(OFFERED)

        /** The fresh row of an ingredient found, where the form does not put it into the freezer: one fresh row a food. */
        fun heldFresh(ingredientId: String): PantryRow? =
            if (form.frozen) null else shownRows.firstOrNull { it.ingredientId == ingredientId && !it.frozen }

        /** The row whose amount the window shows, while the pantry has it. */
        val inWindow: PantryRow? get() = changingInWindow?.let { id -> shownRows.firstOrNull { it.id == id } }

        /** Whether what the form holds can be put in: into the freezer, in packages of at least one of its unit each. */
        val canAdd: Boolean get() = form.picked != null && form.amount != null && form.parts != null && profileId != null && !busy

        /** How many packages the row of the open window goes into, where the number typed is one the freezer takes. */
        val freezeCount: Int? get() = portionCount(freezePortions)

        /** What each package of the row of the open window holds; null where a part would hold less than one of its unit. */
        val freezeParts: List<Double>? get() {
            val row = freezing ?: return null
            return portionsOf(row.quantity, freezeCount ?: return null)
        }

        /**
         * The plans' portion to say in the window: where it splits the row (a row no bigger than it goes in whole as it
         * is), or where it is in another unit than the row's, which it cannot be held against.
         */
        val freezeHint: Int? get() {
            val row = freezing ?: return null
            val said = freezePortion ?: return null
            val portion = said.portion ?: return null
            return portion.takeIf { said.unit != row.unit || row.quantity > it }
        }
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var reading: Job? = null
    private var searching: Job? = null

    private val again = ReadingAnew()

    /** What was put in and taken out again while it waited: it leaves the queue unsent. */
    private val withdrawn = mutableSetOf<Long>()

    init {
        // The window Android ended the app with comes back as it was left, for the profile it was open for.
        savedStateHandle.get<String>(KEPT_ADD)
            ?.let { runCatching { KeptAddForm.json.decodeFromString<KeptAddForm>(it) }.getOrNull() }
            ?.let { kept ->
                _state.update { it.copy(profileId = kept.profileId ?: it.profileId, addWindow = true, form = kept.toForm()) }
                if (kept.picked == null && kept.search.isNotBlank()) search(kept.search)
            }
        // What the window holds is kept as it changes, for when Android ends the app in the background.
        viewModelScope.launch {
            _state.map { state -> if (state.addWindow) KeptAddForm.of(state.profileId, state.form) else null }.distinctUntilChanged().collect { kept ->
                savedStateHandle[KEPT_ADD] = kept?.let { KeptAddForm.json.encodeToString(it) }
            }
        }
        loadProfiles()
        followWaiting()
    }

    /**
     * Follows the changes of the pantries that wait to be sent. Once one is sent, the server has
     * answered: the screen is no longer offline, and the pantry is read again as the server has it.
     */
    private fun followWaiting() {
        viewModelScope.launch {
            queue.waiting.map { waiting -> waiting.filter { profileOf(it.change) != null } }
                .distinctUntilChanged()
                .collect { waiting ->
                    val sent = _state.value.waiting.any { before -> waiting.none { it.id == before.id } && before.id !in withdrawn }
                    withdrawn.retainAll { id -> waiting.any { it.id == id } }
                    _state.update { it.copy(waiting = waiting, offline = it.offline && !sent) }
                    if (sent) read(showLoading = false)
                }
        }
    }

    fun loadProfiles() {
        viewModelScope.launch {
            _state.update { it.copy(loadingProfiles = true, profilesError = null) }
            attempt { users.profiles() }
                .onSuccess { found ->
                    _state.update { it.copy(loadingProfiles = false, profiles = found, profileId = it.profileId?.takeIf { id -> found.any { p -> p.id == id } } ?: found.firstOrNull()?.id) }
                    read()
                }
                .onFailure { e -> _state.update { it.copy(loadingProfiles = false, profilesError = e, pulled = false) } }
        }
    }

    /**
     * Reads the profiles again, what is shown staying until the answer is there: one may have been made, changed or deleted
     * elsewhere. The one shown stays while the account has it; where it has not, the first is shown.
     */
    private fun readProfilesAnew() {
        again.begun()
        viewModelScope.launch {
            val found = attempt { users.profiles() }.getOrNull() ?: _state.value.profiles
            _state.update { it.copy(profiles = found) }
            if (found.none { it.id == _state.value.profileId }) show(found.firstOrNull()?.id)
        }
    }

    /**
     * Reads the pantry and the profiles again when the screen is shown again, keeping what is shown until
     * the answers are there; on coming back to the front only as often as [ReadingAnew] lets it.
     */
    fun shownAgain(cameToTheFront: Boolean) {
        if (again.due(cameToTheFront)) readAnew()
    }

    /** Reads the pantry and the profiles again at once, the screen pulled down. */
    fun pull() {
        if (_state.value.pulled) return
        _state.update { it.copy(pulled = true) }
        readAnew()
    }

    private fun readAnew() {
        val current = _state.value
        when {
            current.profilesError != null -> loadProfiles()
            current.loadingProfiles || current.loading || current.busy -> _state.update { it.copy(pulled = false) }
            else -> {
                readProfilesAnew()
                if (current.profileId != null) read(showLoading = false)
            }
        }
    }

    fun retry() = read()

    fun pickProfile(profileId: String) {
        if (_state.value.profileId == profileId || _state.value.busy) return
        show(profileId)
    }

    /** Shows the pantry of [profileId], null for none. */
    private fun show(profileId: String?) {
        _state.update { it.copy(profileId = profileId, rows = emptyList(), failed = null) }
        read()
    }

    /** Looks for what is typed in the catalogue once two letters are typed and typing pauses, as the profile's pickers do. */
    fun search(text: String) {
        _state.update { it.copy(form = it.form.lookingFor(text)) }
        searching?.cancel()
        if (text.trim().length < ProfilesViewModel.SEARCH_FROM) return
        searching = viewModelScope.launch {
            delay(ProfilesViewModel.SEARCH_DELAY_MS)
            val found = attempt { pantry.ingredients(text.trim()) }
            _state.update { state ->
                if (state.form.search != text) state
                else state.copy(form = state.form.copy(found = found.getOrDefault(emptyList()), searched = found.isSuccess, searchFailed = found.exceptionOrNull()))
            }
        }
    }

    /** Takes [ingredient] for the form, in the unit it is put in at first; the search is emptied. */
    fun pick(ingredient: StockableIngredient) {
        searching?.cancel()
        _state.update { it.copy(form = it.form.lookingFor("").copy(picked = ingredient, unit = ingredient.unit)) }
    }

    /** Lets another ingredient be looked for in the place of the one picked. */
    fun unpick() = _state.update { it.copy(form = it.form.copy(picked = null)) }

    /** Takes what is typed as the amount where it is a number not under nothing, or nothing yet. */
    fun typeQuantity(text: String) {
        if (text.isBlank() || amountOf(text) != null) _state.update { it.copy(form = it.form.copy(quantity = text)) }
    }

    fun chooseUnit(unit: String) = _state.update { it.copy(form = it.form.copy(unit = unit)) }

    fun chooseBestBefore(day: LocalDate?) = _state.update { it.copy(form = it.form.copy(bestBefore = day)) }

    /**
     * Into the freezer or not: what goes in is dated as the freezer keeps it from [today], unless a day is chosen
     * already; the day the box wrote goes with the box while nobody changed it.
     */
    fun freezeIt(on: Boolean, today: LocalDate) = _state.update { state ->
        val form = state.form
        state.copy(
            form = when {
                on && form.bestBefore == null -> frozenUntil(today).let { form.copy(frozen = true, bestBefore = it, boxDay = it) }
                on -> form.copy(frozen = true)
                form.boxDay != null && form.bestBefore == form.boxDay -> form.copy(frozen = false, bestBefore = null, boxDay = null)
                else -> form.copy(frozen = false, boxDay = null)
            },
        )
    }

    /** Takes what is typed as the number of portions where it is digits alone, or nothing yet. */
    fun typePortions(text: String) {
        if (text.all(Char::isDigit) && text.length <= 2) _state.update { it.copy(form = it.form.copy(portions = text)) }
    }

    /** Opens the window things are put in with, the form as it was left and nothing said yet. */
    fun openAdd() = _state.update { it.copy(addWindow = true, lastAdded = null, failed = it.failed?.takeUnless { (what, _) -> what == Failure.ADD }) }

    /** Closes the window: what it said of the last thing put in, or why that did not go in, goes with it. */
    fun closeAdd() = _state.update {
        it.copy(addWindow = false, lastAdded = null, changingInWindow = null, failed = it.failed?.takeUnless { (what, _) -> what == Failure.ADD })
    }

    /**
     * Shows in the window the amount and day of a fresh row its search found again: changed there, as under the row.
     * Something put in that waits to be sent is changed once the server has it.
     */
    fun changeInWindow(row: PantryRow) {
        if (row.id in _state.value.waitingAdditions) return
        _state.update { it.copy(changingInWindow = row.id, form = it.form.lookingFor("")) }
    }

    /** Back to the window's search, from the row it showed. */
    fun backToSearch() = _state.update { it.copy(changingInWindow = null) }

    /** Puts what the form holds into the pantry, and empties the form; a refusal leaves it as it is, to be put right. */
    fun add() {
        val current = _state.value
        if (!current.canAdd) return
        val profileId = current.profileId ?: return
        val form = current.form
        val ingredient = form.picked ?: return
        val amount = form.amount ?: return
        val portions = form.portionCount ?: return
        val added = Added(ingredient.name, amount, if (form.unit == "piece") ingredient.pieceName else form.unit, form.frozen, portions)
        _state.update { it.copy(adding = true, failed = null, lastAdded = null) }
        viewModelScope.launch {
            attempt { pantry.add(profileId, ingredient, amount, form.unit, form.bestBefore, form.frozen, portions) }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(adding = false, rows = it.rows.withRow(submitted.answer), form = AddForm(), lastAdded = added)
                            // Kept to be sent: shown among the rows as one of the changes waiting.
                            is Submitted.Kept -> it.copy(adding = false, form = AddForm(), lastAdded = added, offline = it.offline || submitted.offline)
                        }
                    }
                    if (submitted is Submitted.Sent) read(showLoading = false)
                }
                .onFailure { e ->
                    _state.update { it.copy(adding = false, failed = Failure.ADD to e) }
                    read(showLoading = false)
                }
        }
    }

    /** Opens the "Nadal dobre" window of [row], fresh stock past its day. */
    fun openKeep(row: PantryRow) = _state.update { it.copy(keeping = row, keepDay = null, keepFailure = null, keepSending = false) }

    /** The day typed in the "Nadal dobre" window; null for none. */
    fun chooseKeepDay(day: LocalDate?) = _state.update { it.copy(keepDay = day, keepFailure = null) }

    /** The "Nadal dobre" window put away. */
    fun closeKeep() = _state.update { it.copy(keeping = null, keepFailure = null, keepSending = false) }

    /**
     * Says the row of the window is still good, until the day typed or, without one, until its day or amount changes. Once
     * the window is put away, the window of another row stays as it is, and the rows of another profile too; a failure is
     * then said over the rows.
     */
    fun keep() {
        val current = _state.value
        val row = current.keeping ?: return
        if (current.keepSending) return
        _state.update { it.copy(keepSending = true, keepFailure = null, failed = null) }
        viewModelScope.launch {
            attempt { pantry.keep(row.id, current.keepDay) }
                .onSuccess { kept ->
                    _state.update {
                        val shown = if (it.profileId == current.profileId) it.copy(rows = it.rows.withRow(kept)) else it
                        if (it.keeping?.id == row.id) shown.copy(keeping = null, keepSending = false) else shown
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.keeping?.id == row.id) it.copy(keepSending = false, keepFailure = e) else it.copy(failed = Failure.KEEP to e)
                    }
                }
        }
    }

    /**
     * Sends what [change] says of [row]; the row is shown as the API then keeps it. Something put in
     * that waits to be sent is not changed until it is.
     */
    fun change(row: PantryRow, change: PantryChange) {
        val profileId = _state.value.profileId ?: return
        if (change.isEmpty || _state.value.busy || row.id in _state.value.waitingAdditions) return
        _state.update { it.copy(changing = row.id, failed = null) }
        viewModelScope.launch {
            attempt { pantry.change(profileId, row.id, change) }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(changing = null, rows = it.rows.withRow(submitted.answer))
                            // Kept to be sent: shown over the row as one of the changes waiting.
                            is Submitted.Kept -> it.copy(changing = null, offline = it.offline || submitted.offline)
                        }
                    }
                    if (submitted is Submitted.Sent) read(showLoading = false)
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = null, failed = Failure.CHANGE to e) }
                    read(showLoading = false)
                }
        }
    }

    /** A removal as it was made: of [row], from the pantry of [profileId], whichever profile is chosen when it is sent. */
    data class Removal(val profileId: String, val row: PantryRow)

    /** A row is cheap to put in again: it goes at once, and is taken out once the moments to take it back are over. */
    private val later = LaterRemoval<Removal>(viewModelScope, idOf = { it.row.id }) { removal ->
        // Once nothing else is being changed, and done before the next: a removal is never dropped for another change.
        _state.first { !it.busy }
        removeNow(removal)
        _state.first { !it.busy }
        // Out of sight until the pantry no longer shows it, from the server or from the changes waiting, or until a
        // failure shows it again.
        withTimeoutOrNull(GONE_WITHIN_MILLIS) { _state.first { s -> s.failed != null || s.shownRows.none { it.id == removal.row.id } } }
    }

    /** The row removed a moment ago, which can still be taken back. */
    val removedLater: StateFlow<Removal?> = later.waiting

    /** The rows out of sight: removed a moment ago, or sent and not answered yet. */
    val hidden: StateFlow<Set<Any>> = later.hidden

    /**
     * Takes [row] out; with [after], as the screen asks, it is first held that long to be taken back
     * ([keepRemoved]). The screen passes the moments; nothing else waits. Something put in that waits
     * to be sent leaves the queue at once: held, it could be sent meanwhile, and come back.
     */
    fun remove(row: PantryRow, after: Long = 0) {
        val removal = Removal(_state.value.profileId ?: return, row)
        if (row.id in _state.value.waitingAdditions) later.removeAtOnce(removal) else later.remove(removal, after)
    }

    /** Why a change was not made is put away. */
    fun failureSeen() = _state.update { it.copy(failed = null) }

    /** Takes the removal back: the row stays, and nothing is sent. */
    fun keepRemoved() = later.undo()

    /**
     * Opens the window that clears the pantry, the freezer's box unticked. A removal still waiting goes first: the window
     * counts the pantry without it, and clears nothing it would have taken.
     */
    fun openClear() {
        later.sendNow()
        _state.update { it.copy(clearing = Clearing()) }
    }

    /** Ticks or unticks the box that clears the freezer's packages too. */
    fun clearFreezerToo(on: Boolean) = _state.update { it.copy(clearing = it.clearing?.copy(frozen = on, failure = null)) }

    /** Closes the window that clears the pantry, unless its clearing is on its way. */
    fun closeClear() = _state.update { if (it.clearing?.sending == true) it else it.copy(clearing = null) }

    /**
     * Clears the pantry of what is fresh, and of the freezer's packages where the window's box is ticked: once nothing of
     * the pantry is being changed or waits to be sent. It cannot be taken back. The window closes once the pantry has it,
     * and the pantry is read again; a refusal is said in the window.
     */
    fun clear() {
        val current = _state.value
        val clearing = current.clearing ?: return
        val profileId = current.profileId ?: return
        if (clearing.sending || current.busy || current.pantryWaits || hidden.value.isNotEmpty()) return
        _state.update { it.copy(clearing = clearing.copy(sending = true, failure = null)) }
        viewModelScope.launch {
            attempt { pantry.clear(profileId, clearing.frozen) }
                .onSuccess {
                    _state.update { it.copy(clearing = null) }
                    read(showLoading = false)
                }
                .onFailure { e -> _state.update { it.copy(clearing = it.clearing?.copy(sending = false, failure = e)) } }
        }
    }

    override fun onCleared() {
        // A removal still waiting is not taken back by leaving the screen: it is sent from the application's scope.
        val removal = later.take() ?: return
        application.launch(Dispatchers.Main.immediate) { runCatching { pantry.remove(removal.profileId, removal.row.id) } }
    }

    /**
     * Takes the row of [removal] out of the pantry; the pantry is read again either way, as a row taken out
     * elsewhere is gone too. Something put in that waits to be sent is taken out of the queue instead, unless
     * it was sent meanwhile: then the pantry is read again, with it in.
     */
    private fun removeNow(removal: Removal) {
        val (profileId, row) = removal
        if (_state.value.busy) return
        _state.update { it.copy(changing = row.id, failed = null) }
        val waiting = _state.value.waitingAdditions[row.id]
        if (waiting != null) {
            withdrawn += waiting
            viewModelScope.launch {
                val taken = queue.withdraw(waiting)
                _state.update { it.copy(changing = null) }
                if (!taken) {
                    withdrawn -= waiting
                    read(showLoading = false)
                }
            }
            return
        }
        viewModelScope.launch {
            attempt { pantry.remove(profileId, row.id) }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(changing = null, rows = it.rows.filterNot { kept -> kept.id == row.id })
                            // Kept to be sent: left out of the rows as one of the changes waiting.
                            is Submitted.Kept -> it.copy(changing = null, offline = it.offline || submitted.offline)
                        }
                    }
                    if (submitted is Submitted.Sent) read(showLoading = false)
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = null, failed = Failure.REMOVE to e) }
                    read(showLoading = false)
                }
        }
    }

    /**
     * Opens the window that puts the fresh [row] into the freezer, whole to begin with, and asks the size the profile's
     * plans would take it out in: once that comes, and nothing was typed yet, the window starts at the fewest packages
     * none bigger than it. Without an answer the window goes on without it. Something put in that waits to be sent is
     * not frozen until it is.
     */
    fun openFreeze(row: PantryRow) {
        val current = _state.value
        if (row.frozen || row.thawed || current.busy || row.id in current.waitingAdditions) return
        _state.update { it.copy(freezing = row, freezePortions = "1", freezeTyped = false, freezePortion = null, freezeFailure = null) }
        viewModelScope.launch {
            attempt { pantry.portion(row.id) }.onSuccess { said ->
                _state.update { state ->
                    if (state.freezing?.id != row.id) return@update state
                    val count = portionsUpTo(row.quantity, said.portion?.takeIf { said.unit == row.unit }?.toDouble())
                    state.copy(freezePortion = said, freezePortions = if (state.freezeTyped) state.freezePortions else count.toString())
                }
            }
        }
    }

    /** Takes what is typed in the window as its number of portions where it is digits alone, or nothing yet. */
    fun typeFreezePortions(text: String) {
        if (text.all(Char::isDigit) && text.length <= 2) _state.update { it.copy(freezePortions = text, freezeTyped = true) }
    }

    /** Closes the window of freezing; a freezing on its way goes on. */
    fun closeFreeze() = _state.update { it.copy(freezing = null, freezeFailure = null) }

    /**
     * Puts the row of the open window into the freezer on [today], in the portions typed there: the pantry is shown as the
     * API answers it, the row gone and its packages in the freezer. A failure is said in the window while it is open.
     */
    fun freeze(today: LocalDate) {
        val current = _state.value
        val row = current.freezing ?: return
        val profileId = current.profileId ?: return
        val portions = current.freezeCount ?: return
        if (current.freezeParts == null || current.busy) return
        _state.update { it.copy(changing = row.id, freezeFailure = null, failed = null) }
        viewModelScope.launch {
            attempt { pantry.freeze(profileId, row.id, portions, today) }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(changing = null, freezing = null, rows = submitted.answer)
                            // Kept to be sent: shown frozen as one of the changes waiting.
                            is Submitted.Kept -> it.copy(changing = null, freezing = null, offline = it.offline || submitted.offline)
                        }
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.freezing?.id == row.id) it.copy(changing = null, freezeFailure = e)
                        else it.copy(changing = null, failed = Failure.FREEZE to e)
                    }
                    read(showLoading = false)
                }
        }
    }

    /**
     * Reads the profile's pantry. Where [showLoading] is false, what is shown stays until the answer is
     * there, and stays where none comes.
     */
    private fun read(showLoading: Boolean = true) {
        val profileId = _state.value.profileId ?: return _state.update { it.copy(pulled = false) }
        again.begun()
        reading?.cancel()
        reading = viewModelScope.launch {
            if (showLoading) _state.update { it.copy(loading = true, error = null) }
            val before = _state.value.rows
            attempt { pantry.rows(profileId) }
                .onSuccess { rows ->
                    // A row changed while this was read was answered after it: what is shown is newer.
                    _state.update { if (showLoading || it.rows === before) it.copy(loading = false, rows = rows, error = null, pulled = false, readAt = System.currentTimeMillis(), offline = false) else it.copy(loading = false, pulled = false) }
                }
                .onFailure { e ->
                    _state.update { if (showLoading || it.rows.isEmpty()) it.copy(loading = false, rows = emptyList(), error = e, pulled = false) else it.copy(loading = false, pulled = false, offline = e is IOException) }
                }
        }
    }

    /** These rows with [row] in the place of the one of its id, or after them where there is none. */
    private fun List<PantryRow>.withRow(row: PantryRow): List<PantryRow> =
        if (any { it.id == row.id }) map { if (it.id == row.id) row else it } else this + row

    companion object {
        /** How many of the ingredients found are offered, as many as the web's list offers. */
        const val OFFERED = 8

        /** An amount typed, with a decimal comma as well as a point; null for none, or for one under nothing. */
        fun amountOf(typed: String): Double? = typed.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

        /**
         * What a row's fields change of it: its amount where the number typed is not the one shown, so that
         * an amount left as shown does not write the rounded number over the exact one; its day where it is
         * another. Null where the field holds no amount, or nothing changes.
         */
        fun changeOf(row: PantryRow, typed: String, day: LocalDate?): PantryChange? {
            val amount = amountOf(typed) ?: return null
            val newDay = day != row.bestBefore
            return PantryChange(quantity = amount.takeIf { it != row.shown }, newDay = newDay, bestBefore = day.takeIf { newDay }).takeUnless { it.isEmpty }
        }
    }
}

/** The profile whose pantry a change is of; null for a change of anything else. */
private fun profileOf(change: QueuedChange): String? = when (change) {
    is QueuedChange.PantryAdded -> change.profileId
    is QueuedChange.PantryChanged -> change.profileId
    is QueuedChange.PantryRemoved -> change.profileId
    is QueuedChange.PantryFrozen -> change.profileId
    else -> null
}

/**
 * The rows of [profileId]'s pantry with its changes that wait to be sent over them, in the order they
 * were made: something put in after the rows, under its key; a row changed as the change says; a row
 * taken out left out.
 */
internal fun List<PantryRow>.withWaiting(profileId: String?, waiting: List<QueuedChange>): List<PantryRow> =
    waiting.filter { profileOf(it) == profileId }.fold(this) { rows, change ->
        when (change) {
            is QueuedChange.PantryAdded -> rows + PantryRow(
                id = change.key,
                ingredientId = change.ingredientId,
                name = change.name,
                category = change.category,
                shown = change.quantity,
                shownUnit = change.unit,
                bestBefore = change.bestBefore?.let(LocalDate::parse),
                frozen = change.frozen,
            )
            is QueuedChange.PantryChanged -> rows.map { row ->
                if (row.id != change.id) row
                else row.copy(
                    shown = change.quantity ?: row.shown,
                    // What a new amount weighs is the server's to say once the change reaches it.
                    shownGrams = if (change.quantity == null) row.shownGrams else null,
                    bestBefore = if (change.newDay) change.bestBefore?.let(LocalDate::parse) else row.bestBefore,
                )
            }
            is QueuedChange.PantryRemoved -> rows.filterNot { it.id == change.id }
            is QueuedChange.PantryFrozen -> rows.map { row ->
                if (row.id != change.id) row else row.copy(frozen = true, bestBefore = LocalDate.parse(change.bestBefore))
            }
            else -> rows
        }
    }

/** Where the screen's saved state keeps the window things are put in with. */
private const val KEPT_ADD = "keptAdd"

/**
 * What the window things are put in with keeps of itself for when Android ends the app in the background: the profile
 * it is open for, and what was typed and picked in it.
 */
@Serializable
internal data class KeptAddForm(
    val profileId: String? = null,
    val search: String = "",
    val picked: StockableIngredient? = null,
    val quantity: String = "",
    val unit: String = "g",
    val bestBefore: String? = null,
    val frozen: Boolean = false,
    val boxDay: String? = null,
    val portions: String = "1",
) {
    fun toForm() = PantryViewModel.AddForm(
        search = search,
        picked = picked,
        quantity = quantity,
        unit = unit,
        bestBefore = bestBefore?.let(LocalDate::parse),
        frozen = frozen,
        boxDay = boxDay?.let(LocalDate::parse),
        portions = portions,
    )

    companion object {
        fun of(profileId: String?, form: PantryViewModel.AddForm) = KeptAddForm(
            profileId = profileId,
            search = form.search,
            picked = form.picked,
            quantity = form.quantity,
            unit = form.unit,
            bestBefore = form.bestBefore?.toString(),
            frozen = form.frozen,
            boxDay = form.boxDay?.toString(),
            portions = form.portions,
        )

        val json = Json { ignoreUnknownKeys = true }
    }
}
