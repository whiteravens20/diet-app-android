// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.DiaryRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.data.sync.Waiting
import net.whiteravens.dietapp.di.ApplicationScope
import net.whiteravens.dietapp.domain.DIARY_DAYS_BACK
import net.whiteravens.dietapp.domain.DaySetting
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.DiaryEntry
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.EatenOf
import net.whiteravens.dietapp.domain.FIRST_DIARY_DAY
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.GramsCome
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.LAST_DIARY_DAY
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.MOST_DIARY_ENTRIES
import net.whiteravens.dietapp.domain.Product
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.mealAt
import net.whiteravens.dietapp.ui.common.GONE_WITHIN_MILLIS
import net.whiteravens.dietapp.ui.common.LaterRemoval
import net.whiteravens.dietapp.ui.common.PantryQuestion
import net.whiteravens.dietapp.ui.common.PantryQuestions
import net.whiteravens.dietapp.ui.common.PantryWindow
import net.whiteravens.dietapp.ui.common.ReadingAnew
import net.whiteravens.dietapp.ui.common.asScreenState
import net.whiteravens.dietapp.ui.common.attempt
import net.whiteravens.dietapp.ui.navigation.DiaryRoute
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import net.whiteravens.dietapp.domain.PlanEffects

/**
 * The diary, as the web's page keeps it: what a profile ate on a day, the meals its plan marks as
 * eaten and the entries written for the day, against the day's target. A day of today or of the year
 * before it takes entries. An entry is written, changed and taken out, and a meal of the plan marked
 * eaten, without a network as well, where the change waits to be sent, shown over what was read; what
 * was read last of a day is there without a network. Copying a day and resizing the plan's meals ask
 * the server. A meal marked eaten says how its day was balanced, with the way back.
 */
@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val diary: DiaryRepository,
    private val users: UserRepository,
    private val plans: MealPlanRepository,
    private val recipes: RecipeRepository,
    private val queue: ChangeQueue,
    private val server: ServerRepository,
    @ApplicationScope private val application: CoroutineScope,
    private val pantry: PantryRepository,
) : ViewModel() {

    /** What could not be done. */
    enum class Failure { ADD, CHANGE, REMOVE, EATEN, REBALANCE, COPY }

    /** What became of a copy of a day: how many entries came, from which day. */
    data class Copied(val from: LocalDate, val count: Int)

    data class UiState(
        val loadingProfiles: Boolean = true,
        val profiles: List<Profile> = emptyList(),
        val profilesError: Throwable? = null,
        /** The profile whose diary is shown. */
        val profileId: String? = null,
        /**
         * Grams that stand of the profile shown whose protein the weight now takes past the bounds a profile may set; null
         * where they keep within them, where it keeps none, and before it is known.
         */
        val gramsOutside: GramsCome? = null,
        val date: LocalDate = LocalDate.now(),
        val loading: Boolean = false,
        /** The day as it was read, or as it was kept; null before that, or where neither can be had. */
        val day: DiaryDay? = null,
        val error: Throwable? = null,
        /** A read asked for by pulling the screen down is under way. */
        val pulled: Boolean = false,
        /** When the day shown was read, in the phone's milliseconds; null where it is not known. */
        val readAt: Long? = null,
        /** Reading it anew failed for want of a network: what is shown is as it was at [readAt]. */
        val offline: Boolean = false,
        /** The changes of diaries and of plans' meals that wait to be sent, in the order they were made. */
        val waiting: List<Waiting> = emptyList(),
        /** The window that adds an entry, while it is open. */
        val form: EntryForm? = null,
        /** The camera is open over that window, to read a barcode. */
        val scanning: Boolean = false,
        /** The window that changes an entry, while it is open. */
        val edit: EntryEdit? = null,
        /** What the open window holds is said to be wrong, once it was sent. */
        val showProblems: Boolean = false,
        /** What is in the open window is on its way. */
        val sending: Boolean = false,
        /** The fields the API refused of what the open window sent, by their paths. */
        val refused: Map<String, FieldRefusal> = emptyMap(),
        /** Why the API refused what the open window sent, other than by its fields. */
        val windowError: Throwable? = null,
        /** A change of the day that asks the server is on its way, or an entry being taken out. */
        val changing: Boolean = false,
        /** "Ustawienia dnia" of the day shown is open. */
        val settingOpen: Boolean = false,
        /** The day's setting is on its way. */
        val settingSaving: Boolean = false,
        /** Why the day's setting was not kept; null while nothing failed. */
        val settingError: Throwable? = null,
        /** What could not be done, and why. */
        val failed: Pair<Failure, Throwable>? = null,
        /** What the last change rebalanced, and of which plan, until it is put away. */
        val rebalance: Rebalance? = null,
        val rebalancedPlan: String? = null,
        /** The day it rebalanced, as it stands now. */
        val rebalancedDay: PlanDay? = null,
        /** What the last change did to the shopping lists and the freezer, until it is put away. */
        val effects: PlanEffects? = null,
        /** What a press to resize the day left of its gap where it moved nothing: what it says instead of nothing. */
        val resizeLeft: Double? = null,
        /** The day to copy from. */
        val copyFrom: LocalDate = date.minusDays(1).coerceAtLeast(FIRST_DIARY_DAY),
        val copying: Boolean = false,
        /** What the last copy into this day came to, while the page stays on it. */
        val copied: Copied? = null,
        /** The window that copies another day into this one is open: it closes once the copy is made. */
        val copyOpen: Boolean = false,
        /** How many times the water of the day shown changed on the server from here: the weeks in sum are read again with each. */
        val waterChanges: Int = 0,
    ) {
        /** The day shown, and whose it is: what a change came to is said there, and not over a day gone to meanwhile. */
        val place: Pair<String?, LocalDate> get() = profileId to date

        /** The window that adds an entry, as its dialogs and [EntryWindow] read it. */
        val window: EntryWindowState get() = EntryWindowState(form, scanning, sending, showProblems, refused, windowError)

        /** This state with the window that adds an entry as [window] says. */
        fun withWindow(window: EntryWindowState) = copy(
            form = window.form,
            scanning = window.scanning,
            sending = window.sending,
            showProblems = window.showProblems,
            refused = window.refused,
            windowError = window.windowError,
        )

        val today: LocalDate get() = LocalDate.now()

        /** The day is still to come: nothing can have been eaten on it. */
        val ahead: Boolean get() = date > today

        /** The day is more than a year back: it takes no new entry. */
        val tooOld: Boolean get() = date < today.minusDays(DIARY_DAYS_BACK)

        private val changes: List<QueuedChange> get() = waiting.map(Waiting::change)

        /** The entries shown: as read, with those that wait to be sent over them. */
        val entries: List<DiaryEntry> get() = profileId?.let { day?.entries.orEmpty().entriesWithWaiting(it, date.toString(), changes) }.orEmpty()

        /** The meals of the plan shown: as read, with those that wait to be sent over them. */
        val planMeals: List<DiaryPlanMeal> get() = day?.plan?.let { plan -> plan.meals.mealsWithWaiting(plan.id, date.toString(), changes) }.orEmpty()

        /** The meals the day has, those of its plan and those something was written for, in the order they are eaten. */
        val slots: List<String> get() = MEAL_TYPES.filter { slot ->
            planMeals.any { it.slot == slot } || entries.any { it.slot == slot } || day?.otherPlans.orEmpty().any { it.meal.slot == slot } ||
                // A day the profile's target rules shows the profile's meals even with nothing in them.
                day?.meals.orEmpty().any { it.mealType == slot }
        }

        /** The day holds the most entries it may. */
        val full: Boolean get() = entries.size >= MOST_DIARY_ENTRIES

        /** Whether the day takes a new entry. */
        val canAdd: Boolean get() = !ahead && !tooOld && !full

        /** The entries with a change that waits to be sent: one written, under its key, or one changed. */
        val waitingEntries: Set<String> get() = waiting.mapNotNullTo(mutableSetOf()) { waiting ->
            when (val change = waiting.change) {
                is QueuedChange.DiaryAdded -> change.key
                is QueuedChange.DiaryChanged -> change.id
                else -> null
            }
        }

        /** What is written and waits to be sent, by its key: the change in the queue that takes it back. */
        val waitingAdditions: Map<String, Long> get() = waiting.mapNotNull { waiting -> (waiting.change as? QueuedChange.DiaryAdded)?.let { it.key to waiting.id } }.toMap()

        /** The plan's meals with a change that waits to be sent: an eaten mark, or a meal of one's own, under its key. */
        val waitingMeals: Set<String> get() = waiting.mapNotNullTo(mutableSetOf()) { waiting ->
            when (val change = waiting.change) {
                is QueuedChange.Eaten -> change.mealId
                is QueuedChange.OwnMealAdded -> change.key
                else -> null
            }
        }

        /** The plan's meals of one's own that wait to be added: they are marked eaten once the server has them. */
        val waitingOwnMeals: Set<String> get() = waiting.mapNotNullTo(mutableSetOf()) { (it.change as? QueuedChange.OwnMealAdded)?.key }

        /** How many changes that wait to be sent the day's sum, the server's, leaves out. */
        val leftOut: Int get() = profileId?.let { waitingOverDay(it, date.toString(), day?.entries.orEmpty(), day?.plan?.id, day?.plan?.meals.orEmpty(), changes) } ?: 0
    }

    private val _state = MutableStateFlow(
        UiState(
            date = savedStateHandle.get<String>(DiaryRoute::date.name).toDiaryDay() ?: LocalDate.now(),
            profileId = savedStateHandle.get<String>(DiaryRoute::profileId.name),
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** What the instance allows: a day of the diary takes a setting of its own only where it names the week. */
    val rules: StateFlow<InstanceRules?> = server.rules.asScreenState(viewModelScope)

    private var reading: Job? = null

    /** Opens "Ustawienia dnia" of the day shown. */
    fun openSetting() = _state.update { it.copy(settingOpen = true, settingError = null) }

    /** Closes "Ustawienia dnia", nothing changed. */
    fun closeSetting() = _state.update { it.copy(settingOpen = false, settingError = null) }

    /**
     * Gives the day shown a kind or a calorie target of its own ([setting]), or with null the kind of its weekday in the
     * profile's week again: the day as it then stands is shown, and the window closes.
     */
    fun saveSetting(setting: DaySetting?) {
        val asked = _state.value
        val profileId = asked.profileId ?: return
        _state.update { it.copy(settingSaving = true, settingError = null) }
        viewModelScope.launch {
            runCatching { diary.setDay(profileId, asked.date, setting) }
                .onSuccess { day ->
                    _state.update {
                        val same = it.profileId == profileId && it.date == asked.date
                        it.copy(
                            settingSaving = false,
                            settingOpen = false,
                            day = if (same) day else it.day,
                            readAt = if (same) System.currentTimeMillis() else it.readAt,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(settingSaving = false, settingError = e) } }
        }
    }

    /** The window that adds an entry: what looks for, picks and reads a code in it, on this screen's state. */
    val window = EntryWindow(
        viewModelScope,
        diary,
        recipes,
        server.rules,
        read = { _state.value.window },
        write = { change -> _state.update { it.withWindow(change(it.window)) } },
        open = ::openWindowNow,
        add = ::addEntry,
        close = ::closeWindow,
        offeredFor = { _state.value.profileId },
    )

    init {
        // What was eaten before is offered once the instance is known: a window opened as the app starts comes before it.
        viewModelScope.launch {
            server.rules.first { it != null }
            val open = _state.value.form
            if (open != null && open.untouched && open.offered == null && !_state.value.offline) window.offer()
        }
    }

    private val again = ReadingAnew()

    /** What was written and taken back while it waited: it leaves the queue unsent. */
    private val withdrawn = mutableSetOf<Long>()

    /**
     * Counts the windows of an entry, opened and put away: an answer to what one asked closes no other, and says nothing
     * in it.
     */
    private var windows = 0

    init {
        // A window Android ended the app with comes back as it was left; the one asked for by the way here opens once.
        val kept = savedStateHandle.get<String>(KEPT_WINDOW)?.let { runCatching { KeptEntryForm.json.decodeFromString<KeptEntryForm>(it) }.getOrNull() }
        if (kept != null) {
            window.restore(kept)
        } else if (savedStateHandle.get<Boolean>(DiaryRoute::adding.name) == true) {
            savedStateHandle[DiaryRoute::adding.name] = false
            openWindow(mealAt(LocalTime.now()))
            if (savedStateHandle.get<Boolean>(DiaryRoute::scanning.name) == true) {
                savedStateHandle[DiaryRoute::scanning.name] = false
                window.openScanner()
            }
        }
        // What the window holds is kept as it changes, for when Android ends the app in the background.
        viewModelScope.launch {
            _state.map { it.form?.let(KeptEntryForm::of) }.distinctUntilChanged().collect { form ->
                savedStateHandle[KEPT_WINDOW] = form?.let { KeptEntryForm.json.encodeToString(it) }
            }
        }
        loadProfiles()
        followWaiting()
    }

    /**
     * Follows the changes that wait to be sent. Once one is sent, the server has answered: the screen
     * is no longer offline, and the day is read again as the server has it.
     */
    private fun followWaiting() {
        viewModelScope.launch {
            queue.waiting.map { waiting -> waiting.filter { it.change.isOfADiary() } }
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
            attempt { users.profilesOrKept() }
                .onSuccess { found ->
                    _state.update { state ->
                        state.copy(
                            loadingProfiles = false,
                            profiles = found,
                            profileId = state.profileId?.takeIf { id -> found.any { it.id == id } } ?: found.firstOrNull()?.id,
                        )
                    }
                    read()
                    readGrams()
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
            if (found.none { it.id == _state.value.profileId }) show(found.firstOrNull()?.id) else readGrams()
        }
    }

    /** Reads the day and the profiles again when the screen is shown again; on coming back to the front only as often as [ReadingAnew] lets it. */
    fun shownAgain(cameToTheFront: Boolean) {
        if (again.due(cameToTheFront)) readAnew()
    }

    /** Reads the day and the profiles again at once, the screen pulled down. */
    fun pull() {
        if (_state.value.pulled) return
        _state.update { it.copy(pulled = true) }
        readAnew()
    }

    private fun readAnew() {
        val current = _state.value
        when {
            current.profilesError != null -> loadProfiles()
            current.loadingProfiles || current.loading -> _state.update { it.copy(pulled = false) }
            else -> {
                readProfilesAnew()
                if (current.profileId != null) read(showLoading = false)
            }
        }
    }

    fun retry() = read()

    /**
     * Reads the day: what was kept of it is shown first, where it was kept. Where [showLoading] is
     * false, what is shown stays until the answer is there, and stays where none comes. Without a
     * network what is shown stays too, and says so.
     */
    private fun read(showLoading: Boolean = true) {
        val profileId = _state.value.profileId ?: return _state.update { it.copy(pulled = false) }
        val date = _state.value.date
        again.begun()
        reading?.cancel()
        reading = viewModelScope.launch {
            if (showLoading) {
                _state.update { it.copy(loading = true, error = null) }
                val kept = attempt { diary.keptDay(profileId, date) }.getOrNull()
                _state.update { it.copy(loading = kept == null, day = kept, readAt = kept?.syncedAt) }
            }
            attempt { diary.day(profileId, date) }
                .onSuccess { day -> _state.update { it.copy(loading = false, day = day, error = null, pulled = false, offline = false, readAt = System.currentTimeMillis()) } }
                .onFailure { e ->
                    _state.update {
                        when {
                            // The window opened on what cannot be looked for without a network, and nothing was done in it: it opens on what can.
                            e is IOException -> it.copy(
                                loading = false,
                                pulled = false,
                                offline = true,
                                form = it.form?.takeIf { form -> form.untouched }?.copy(kind = EntryKind.MEAL) ?: it.form,
                            )
                            showLoading || it.day == null -> it.copy(loading = false, pulled = false, day = null, error = e)
                            else -> it.copy(loading = false, pulled = false)
                        }
                    }
                }
        }
    }

    fun pickProfile(profileId: String) {
        if (_state.value.profileId != profileId) show(profileId)
    }

    /** Shows the diary of [profileId], null for none; what was said of the one before goes. */
    private fun show(profileId: String?) {
        _state.update { it.left().copy(profileId = profileId, day = null, gramsOutside = null) }
        // Kept as the route's: the screen comes back on it, and so does a window open on it, after Android ends the app.
        savedStateHandle[DiaryRoute::profileId.name] = profileId
        read()
        readGrams()
    }

    /**
     * Reads, for a profile that keeps grams that stand, whether the weight now takes their protein past the bounds a
     * profile may set: the diary says so over the day, as the dashboard does. Nothing is said where it cannot be read.
     */
    private fun readGrams() {
        val current = _state.value
        val profile = current.profiles.firstOrNull { it.id == current.profileId }
        if (profile == null || !profile.gramsStand) return _state.update { it.copy(gramsOutside = null) }
        viewModelScope.launch {
            attempt { users.calorieTarget(profile.id) }.onSuccess { target ->
                _state.update { if (it.profileId == profile.id) it.copy(gramsOutside = target.grams?.takeIf { grams -> grams.proteinOutside != null }) else it }
            }
        }
    }

    /** Goes to [date], one a request may name; what was said of the day before goes. */
    fun pickDay(date: LocalDate) {
        if (_state.value.date == date || date < FIRST_DIARY_DAY || date > LAST_DIARY_DAY) return
        _state.update { it.left().copy(date = date, day = null, copyFrom = date.minusDays(1).coerceAtLeast(FIRST_DIARY_DAY), copied = null, copyOpen = false) }
        savedStateHandle[DiaryRoute::date.name] = date.toString()
        read()
    }

    private fun UiState.left() = copy(failed = null, rebalance = null, rebalancedPlan = null, effects = null, resizeLeft = null, copied = null)

    /** The day's water changed on the server: the weeks in sum count it. */
    fun waterChanged() = _state.update { it.copy(waterChanges = it.waterChanges + 1) }

    // ── The window that adds an entry ───────────────────────────────────────

    /** This state once what the window [asked] sent is written: that window goes, and one opened since stays as it is. */
    private fun UiState.written(asked: Int) =
        if (asked == windows) copy(sending = false, form = null, edit = null, showProblems = false) else copy(sending = false)

    /** Opens the window that adds an entry, at the meal [slot]; without a network on what can be written without one. */
    fun openWindow(slot: String) {
        window.stop()
        windows += 1
        _state.update {
            it.copy(
                form = EntryForm(slot = slot, kind = if (it.offline) EntryKind.MEAL else EntryKind.RECIPE),
                showProblems = false,
                refused = emptyMap(),
                windowError = null,
            )
        }
        // What was eaten often at the meal and lately, offered while nothing is chosen; nothing without a network.
        if (!_state.value.offline) window.offer()
    }

    /** Opens the window at the meal the phone's clock says, or at the first the day has where it is another day. */
    fun openWindowNow() {
        val current = _state.value
        openWindow(if (current.date == current.today) mealAt(LocalTime.now()) else current.slots.firstOrNull() ?: MEAL_TYPES.first())
    }

    /** The window [openWindowNow] opens, with the camera over it, on a product: the diary's own way to scan one. */
    fun scanNow() {
        openWindowNow()
        window.openScanner()
    }

    /** Puts the open window away: what was typed in it goes with it, and so does an answer on its way to it. */
    fun closeWindow() {
        window.stop()
        windows += 1
        _state.update { it.copy(form = null, edit = null, scanning = false, showProblems = false, refused = emptyMap(), windowError = null) }
    }

    /** Writes what the window holds for the day: the window goes, and a refusal leaves it as it is, to be put right. */
    fun addEntry() {
        val current = _state.value
        val form = current.form ?: return
        val profileId = current.profileId ?: return
        if (current.sending) return
        val entry = form.entry() ?: return _state.update { it.copy(showProblems = true) }
        val asked = windows
        _state.update { it.copy(sending = true, showProblems = true, refused = emptyMap(), windowError = null, failed = null, copied = null, resizeLeft = null) }
        viewModelScope.launch {
            attempt { diary.add(profileId, current.date, entry) }
                .onSuccess { submitted ->
                    // Kept to be sent: shown among the entries as one of the changes waiting.
                    _state.update { it.written(asked).copy(offline = it.offline || (submitted as? Submitted.Kept)?.offline == true) }
                    if (submitted is Submitted.Sent) {
                        planChanged(submitted.answer.planChange, current.place)
                        // On a day no list covers, what an ingredient or a recipe written was may come off the pantry: never by itself.
                        val written = submitted.answer.entry
                        if (written.kind == "ingredient" || written.kind == "recipe") {
                            pantryQuestions.ask(EatenOf.Entry(written.id), PantryQuestion.TAKE)
                        }
                    }
                }
                .onFailure { e -> windowRefused(e, asked, Failure.ADD) }
        }
    }

    /**
     * The window [asked] says why: by its fields where the API named them, a change of an entry naming the
     * amount by the word alone, and in words of its own where it named none the window has. Once it is put away, the
     * page says what could not be done ([what]).
     */
    private fun windowRefused(e: Throwable, asked: Int, what: Failure) {
        if (asked != windows) return _state.update { it.copy(sending = false, failed = what to e) }
        val fields = EntryField.entries.map { it.path }
        val refused = (e as? ApiException)?.fieldRefusals.orEmpty()
            .mapKeys { (path, _) -> if (path == "quantity") EntryField.QUANTITY.path else path }
            .filterKeys { it in fields }
        _state.update { it.copy(sending = false, refused = refused, windowError = e.takeIf { refused.isEmpty() }) }
    }

    // ── The window that changes an entry ────────────────────────────────────

    /** Opens the window that changes [entry]; one that waits to be written is changed once the server has it. */
    fun openEdit(entry: DiaryEntry) {
        if (entry.id in _state.value.waitingAdditions) return
        windows += 1
        _state.update { it.copy(edit = EntryEdit(entry), showProblems = false, refused = emptyMap(), windowError = null) }
    }

    fun typeEdit(change: (EntryEdit) -> EntryEdit) = _state.update { state ->
        state.copy(edit = state.edit?.let(change), windowError = null, refused = emptyMap())
    }

    /** Changes the entry as the window says: the window goes, and a refusal leaves it as it is, to be put right. */
    fun saveEdit() {
        val current = _state.value
        val edit = current.edit ?: return
        val profileId = current.profileId ?: return
        if (current.sending) return
        if (edit.problems().isNotEmpty()) return _state.update { it.copy(showProblems = true) }
        if (!edit.changed) return closeWindow()
        val asked = windows
        _state.update { it.copy(sending = true, showProblems = true, refused = emptyMap(), windowError = null, failed = null, copied = null, resizeLeft = null) }
        viewModelScope.launch {
            attempt { diary.change(profileId, edit.entry.id, edit.newSlot, edit.newServings, edit.newQuantity, edit.newName, edit.newNutrition) }
                .onSuccess { submitted ->
                    _state.update { it.written(asked).copy(offline = it.offline || (submitted as? Submitted.Kept)?.offline == true) }
                    if (submitted is Submitted.Sent) planChanged(submitted.answer.planChange, current.place)
                }
                .onFailure { e -> windowRefused(e, asked, Failure.CHANGE) }
        }
    }

    /** Reads the product of the entry being changed, to correct it: a version of the reader's own there already is offered instead. */
    fun lookUpForCorrection() {
        val code = _state.value.edit?.entry?.productCode ?: return
        val asked = windows
        _state.update { it.copy(edit = it.edit?.copy(looking = true), windowError = null) }
        viewModelScope.launch {
            val read = attempt { diary.product(code) }
            // The entry it was looked up for is put away: another being changed holds another product.
            if (asked != windows) return@launch
            read
                .onSuccess { found -> _state.update { it.copy(edit = it.edit?.copy(looking = false, found = found)) } }
                .onFailure { failure -> _state.update { it.copy(edit = it.edit?.copy(looking = false), windowError = failure) } }
        }
    }

    /** The correction written for the entry being changed was given up: the window goes back to the entry. */
    fun stopCorrecting() = _state.update { it.copy(edit = it.edit?.copy(found = null)) }

    /** The entry being changed goes on to [product], a product of the reader's own: its figures are that label's. */
    fun moveEditToOwn(product: Product) {
        val current = _state.value
        val edit = current.edit ?: return
        if (current.sending) return
        val asked = windows
        _state.update { it.copy(sending = true, windowError = null, failed = null, copied = null, resizeLeft = null) }
        viewModelScope.launch {
            attempt { diary.toOwnProduct(edit.entry.id, product.id, edit.newSlot, edit.newQuantity) }
                .onSuccess { written ->
                    _state.update { it.written(asked) }
                    planChanged(written.planChange, current.place)
                }
                .onFailure { failure ->
                    if (asked == windows) _state.update { it.copy(edit = it.edit?.copy(found = null)) }
                    windowRefused(failure, asked, Failure.CHANGE)
                }
        }
    }

    // ── What is done on the day itself ──────────────────────────────────────

    /** A removal as it was made: of [entry], from the diary of [profileId], whichever profile is chosen when it is sent. */
    data class Removal(val profileId: String, val entry: DiaryEntry)

    /** An entry is cheap to write again: it goes at once, and is taken out once the moments to take it back are over. */
    private val later = LaterRemoval<Removal>(viewModelScope, idOf = { it.entry.id }) { removal ->
        // Once nothing else is being changed, and done before the next: a removal is never dropped for another change.
        _state.first { !it.changing }
        removeNow(removal)
        _state.first { !it.changing }
        // Out of sight until the day no longer shows it, from the server or from the changes waiting, or until a failure
        // shows it again.
        withTimeoutOrNull(GONE_WITHIN_MILLIS) { _state.first { s -> s.failed != null || s.entries.none { it.id == removal.entry.id } } }
    }

    /** The entry removed a moment ago, which can still be taken back. */
    val removedLater: StateFlow<Removal?> = later.waiting

    /** The entries out of sight: removed a moment ago, or sent and not answered yet. */
    val hidden: StateFlow<Set<Any>> = later.hidden

    /**
     * Takes [entry] out; with [after], as the screen asks, it is first held that long to be taken back
     * ([keepRemoved]). The screen passes the moments; nothing else waits. One that waits to be written
     * leaves the queue at once: held, it could be sent meanwhile, and come back.
     */
    fun remove(entry: DiaryEntry, after: Long = 0) {
        val removal = Removal(_state.value.profileId ?: return, entry)
        when {
            entry.id in _state.value.waitingAdditions -> later.removeAtOnce(removal)
            // What an entry took off the pantry is offered back before it goes: never by itself.
            entry.takenFromPantry -> pantryQuestions.ask(EatenOf.Entry(entry.id), PantryQuestion.REMOVE) { later.remove(removal, after) }
            else -> later.remove(removal, after)
        }
    }

    /** What eating does to the pantry, asked once the server has the entry or the mark (`EatenPantryDialog`); the day read again once it moved. */
    private val pantryQuestions = PantryQuestions(viewModelScope, pantry, changed = { read(showLoading = false) })
    val pantryWindow: StateFlow<PantryWindow?> = pantryQuestions.window

    /** The window's press: what was eaten taken off the pantry, or what was taken given back (and then the entry removed). */
    fun confirmPantry() = pantryQuestions.confirm()

    /** "Usuń bez oddawania": the entry goes, what it took stays off the pantry. */
    fun removeWithoutGivingBack() = pantryQuestions.removeOnly()

    /** The window put away: the pantry stays as it is, and an entry asked about stays. */
    fun closePantry() = pantryQuestions.close()

    /** Why a change was not made is put away. */
    fun failureSeen() = _state.update { it.copy(failed = null) }

    /** Takes the removal back: the entry stays, and nothing is sent. */
    fun keepRemoved() = later.undo()

    override fun onCleared() {
        // A removal still waiting is not taken back by leaving the screen: it is sent from the application's scope.
        val removal = later.take() ?: return
        application.launch(Dispatchers.Main.immediate) { runCatching { diary.remove(removal.profileId, removal.entry.id) } }
    }

    /**
     * Takes the entry of [removal] out of the diary. One that waits to be written is taken out of the queue
     * instead, unless it was sent meanwhile: then the day is read again, with it there.
     */
    private fun removeNow(removal: Removal) {
        val (profileId, entry) = removal
        val current = _state.value
        if (current.changing) return
        _state.update { it.copy(changing = true, failed = null, copied = null, resizeLeft = null) }
        val waiting = current.waitingAdditions[entry.id]
        if (waiting != null) {
            withdrawn += waiting
            viewModelScope.launch {
                val taken = queue.withdraw(waiting)
                _state.update { it.copy(changing = false) }
                if (!taken) {
                    withdrawn -= waiting
                    read(showLoading = false)
                }
            }
            return
        }
        viewModelScope.launch {
            attempt { diary.remove(profileId, entry.id) }
                .onSuccess { submitted ->
                    _state.update {
                        it.copy(
                            changing = false,
                            offline = it.offline || (submitted as? Submitted.Kept)?.offline == true,
                            // Gone from the day as soon as the server has it, before the day is read again.
                            day = if (submitted is Submitted.Sent) it.day?.let { day -> day.copy(entries = day.entries.filterNot { e -> e.id == entry.id }) } else it.day,
                        )
                    }
                    if (submitted is Submitted.Sent) read(showLoading = false)
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, failed = Failure.REMOVE to e) }
                    read(showLoading = false)
                }
        }
    }

    /** Marks a meal of the plan eaten or not, where the day has come; what the server sized with it, if anything, is said once it has it. */
    fun setEaten(meal: DiaryPlanMeal) {
        val current = _state.value
        val planId = current.day?.plan?.id ?: return
        if (current.changing || current.ahead || meal.id in current.waitingOwnMeals) return
        _state.update { it.copy(changing = true, failed = null, copied = null, resizeLeft = null, rebalance = null, rebalancedPlan = null, effects = null) }
        viewModelScope.launch {
            attempt { plans.setEaten(planId, meal.id, !meal.eaten) }
                .onSuccess { submitted ->
                    when (submitted) {
                        is Submitted.Sent -> {
                            rebalanced(planId, submitted.answer, current.place)
                            // On a day no list covers, what was eaten may come off the pantry, or what was taken go back.
                            pantryQuestions.ask(
                                EatenOf.Meal(planId, meal.id),
                                if (meal.eaten) PantryQuestion.GIVE_BACK else PantryQuestion.TAKE,
                            )
                        }
                        is Submitted.Kept -> _state.update { it.copy(changing = false, offline = it.offline || submitted.offline) }
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, failed = Failure.EATEN to e) }
                    read(showLoading = false)
                }
        }
    }

    /** Gives the plan's uneaten meals other portions, so that the day comes as close to its target as it can. A press that moves nothing says so. */
    fun resize() {
        val current = _state.value
        val planId = current.day?.plan?.id ?: return
        if (current.changing) return
        ask(planId, resizing = true) { plans.resizeDay(planId, current.date.toString()) }
    }

    /** Puts the meals the last change scaled back as they were. */
    fun undoRebalance() {
        val current = _state.value
        val rebalance = current.rebalance ?: return
        val planId = current.rebalancedPlan ?: return
        if (current.changing) return
        ask(planId, said = false) { plans.undo(planId, rebalance) }
    }

    /** Spreads what the days from today are off their targets by over the remaining days of the plan. */
    fun spread() {
        val current = _state.value
        val planId = current.rebalancedPlan ?: return
        if (current.changing) return
        ask(planId) { plans.rebalanceRest(planId) }
    }

    fun dismissRebalance() = _state.update { it.copy(rebalance = null, rebalancedPlan = null, effects = null) }

    /** The plan of the day changed from its history: the card goes, and the day is read again. */
    fun changedElsewhere() {
        _state.update { it.copy(rebalance = null, rebalancedPlan = null, effects = null) }
        read(showLoading = false)
    }

    /** A change of the plan that asks the server, one at a time: the day is read again, and what it rebalanced said where [said]. */
    private fun ask(planId: String, said: Boolean = true, resizing: Boolean = false, block: suspend () -> Rebalanced) {
        val on = _state.value.place
        _state.update { it.copy(changing = true, failed = null, copied = null, resizeLeft = null, rebalance = null, rebalancedPlan = null, effects = null) }
        viewModelScope.launch {
            attempt { block() }
                .onSuccess { rebalanced(planId, it, on, said, resizing) }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, failed = Failure.REBALANCE to e) }
                    read(showLoading = false)
                }
        }
    }

    /**
     * What a change of the diary, made [on] a day of a profile, did to the day of the plan it shows: an entry of today
     * sizes it again, as a meal of one's own does there, said as a change of the plan is; the day is read again either way.
     */
    private fun planChanged(change: Rebalanced?, on: Pair<String?, LocalDate>) {
        if (change != null) rebalanced(change.plan.id, change, on) else read(showLoading = false)
    }

    /**
     * What a change of the plan made [on] a day of a profile left: said there where it scaled a meal or did something to
     * the lists or the freezer, a press to resize that moved nothing saying what is left; and not said over another day
     * gone to before the answer came.
     */
    private fun rebalanced(planId: String, answer: Rebalanced, on: Pair<String?, LocalDate>, said: Boolean = true, resizing: Boolean = false) {
        val rebalance = answer.rebalance
        val moved = rebalance?.takeIf { said && it.changes.isNotEmpty() }
        val effects = answer.effects?.takeIf { said }
        // A change that did something to the lists or the freezer and sized no meal speaks of the day it was made on.
        val effectsDay = if (effects != null) answer.plan.days.firstOrNull { day -> day.date == on.second.toString() } else null
        _state.update {
            if (it.place != on) return@update it.copy(changing = false)
            it.copy(
                changing = false,
                rebalance = moved,
                rebalancedDay = moved?.changes?.firstOrNull()?.let { change -> answer.plan.days.firstOrNull { day -> day.meals.any { it.id == change.mealId } } }
                    ?: effectsDay,
                rebalancedPlan = planId.takeIf { moved != null || effects != null },
                effects = effects,
                resizeLeft = rebalance?.takeIf { resizing && it.changes.isEmpty() }?.unabsorbedKcal,
            )
        }
        read(showLoading = false)
    }

    // ── Copying a day ───────────────────────────────────────────────────────

    fun chooseCopyFrom(day: LocalDate) = _state.update { it.copy(copyFrom = day) }

    /** Opens the window that copies another day into the one shown. */
    fun openCopy() = _state.update { it.copy(copyOpen = true, copied = null, failed = null) }

    /** Closes it, nothing copied. */
    fun closeCopy() = _state.update { it.copy(copyOpen = false) }

    /** Copies what was eaten on the chosen day into the day shown; what came here is not copied again by a second press. */
    fun copy() {
        val current = _state.value
        val profileId = current.profileId ?: return
        val from = current.copyFrom
        if (current.copying || from == current.date || (current.copied?.from == from && current.copied.count > 0)) return
        _state.update { it.copy(copying = true, failed = null, copied = null, resizeLeft = null, rebalance = null, rebalancedPlan = null, effects = null) }
        viewModelScope.launch {
            attempt { diary.copy(profileId, from, current.date) }
                .onSuccess { copied ->
                    _state.update {
                        // The day copied into is no longer the one shown: the answer is of that day.
                        if (it.place != current.place) return@update it.copy(copying = false)
                        it.copy(copying = false, copyOpen = false, day = copied.day, copied = Copied(from, copied.copied), readAt = System.currentTimeMillis(), offline = false)
                    }
                    // A copy into today sizes the plan's day again, as an entry does.
                    copied.planChange?.let { rebalanced(it.plan.id, it, current.place) }
                }
                .onFailure { e -> _state.update { it.copy(copying = false, failed = Failure.COPY to e) } }
        }
    }

    /**
     * Writes the diary of [profileId] from [from] to [to] into [uri], the place the person chose in the system's save
     * window, as [text] makes it of the span; whether it was written. Nothing goes elsewhere.
     */
    suspend fun saveFile(
        uri: android.net.Uri,
        resolver: android.content.ContentResolver,
        profileId: String,
        from: java.time.LocalDate,
        to: java.time.LocalDate,
        text: (net.whiteravens.dietapp.data.remote.DiaryExportDto) -> String,
    ): Boolean = runCatching {
        val file = diary.export(profileId, from, to)
        val bytes = text(file).toByteArray(Charsets.UTF_8)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            checkNotNull(resolver.openOutputStream(uri)) { "No stream for the file chosen" }.use { it.write(bytes) }
        }
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.isSuccess
}

/** The day [this] names, one a request may name; null for any other. */
private fun String?.toDiaryDay(): LocalDate? {
    val day = try {
        this?.let(LocalDate::parse)
    } catch (e: DateTimeParseException) {
        null
    }
    return day?.takeIf { it >= FIRST_DIARY_DAY && it <= LAST_DIARY_DAY }
}

/** Where the screen's saved state keeps the window that adds an entry. */
private const val KEPT_WINDOW = "keptWindow"
