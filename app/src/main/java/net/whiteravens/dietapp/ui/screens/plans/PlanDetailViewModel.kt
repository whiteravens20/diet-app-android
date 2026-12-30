// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.config.appLanguage
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.FavoriteRepository
import net.whiteravens.dietapp.data.repository.MealPlanRepository
import net.whiteravens.dietapp.data.repository.PantryRepository
import net.whiteravens.dietapp.data.repository.ProfileRepository
import net.whiteravens.dietapp.data.repository.ServerRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.data.sync.Waiting
import net.whiteravens.dietapp.domain.AiModes
import net.whiteravens.dietapp.domain.ChangeUndo
import net.whiteravens.dietapp.domain.CustomMeal
import net.whiteravens.dietapp.domain.EatenOf
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.LeftoverOffer
import net.whiteravens.dietapp.domain.OpenPack
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.MealPlace
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.PlanWeek
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.domain.inGiveWayOrder
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.PlanEffects
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.RelaxationNeeded
import net.whiteravens.dietapp.domain.Reroll
import net.whiteravens.dietapp.domain.SharedMeal
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.domain.SwapOffer
import net.whiteravens.dietapp.domain.UseUpFound
import net.whiteravens.dietapp.domain.UseUpSwap
import net.whiteravens.dietapp.ui.common.PantryQuestion
import net.whiteravens.dietapp.ui.common.PantryQuestions
import net.whiteravens.dietapp.ui.common.PantryWindow
import net.whiteravens.dietapp.ui.common.ReadingAnew
import net.whiteravens.dietapp.ui.common.attempt
import net.whiteravens.dietapp.ui.navigation.PlanDetailRoute
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import net.whiteravens.dietapp.data.repository.DiaryRepository
import net.whiteravens.dietapp.data.repository.RecipeRepository
import net.whiteravens.dietapp.domain.FrozenRest
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.ui.screens.diary.EntryField
import net.whiteravens.dietapp.ui.screens.diary.EntryForm
import net.whiteravens.dietapp.ui.screens.diary.EntryKind
import net.whiteravens.dietapp.ui.screens.diary.EntryWindow
import net.whiteravens.dietapp.ui.screens.diary.EntryWindowState
import net.whiteravens.dietapp.ui.screens.diary.KeptEntryForm

/**
 * One plan: cache-first load, day selection, and a meal swapped the way the web application
 * swaps one: a recipe is offered (any of the plan's diet, a favourite picked by hand, one with the
 * profile's favourite ingredients, or a model's pick), another can be asked for, and nothing is
 * written until the offer is taken. A meal is marked eaten or not, a meal of one's own added to a
 * day and a meal taken off its day, without a network as well, where the change waits to be sent;
 * a change that balanced the day again says how, with the way back and the rest of the week to
 * balance as well. The plan, a part of it or a day is made again; a refusal for something
 * the user can allow offers to allow it. Swaps that would use up the packs the plan opens are looked
 * for, and one is taken as any swap is. A favourite set of the profile is put on days of the plan.
 * The plan can be deleted.
 */
@HiltViewModel
class PlanDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val plans: MealPlanRepository,
    private val favorites: FavoriteRepository,
    private val users: UserRepository,
    private val server: ServerRepository,
    private val queue: ChangeQueue,
    private val profiles: ProfileRepository,
    private val diary: DiaryRepository,
    private val recipes: RecipeRepository,
    private val pantry: PantryRepository,
) : ViewModel() {

    // The route's arguments, read by their names: `toRoute` needs Android's own classes, which the
    // tests on the JVM do not have.
    private val planId: String = checkNotNull(savedStateHandle.get<String>(PlanDetailRoute::planId.name))

    /** The day the plan opens at, where the route names one (yyyy-MM-dd): the calendar's day that was chosen. */
    private val openAt: String? = savedStateHandle.get<String>(PlanDetailRoute::day.name)

    /** The meal the plan was opened for, from the diary: its window opens at once, and closing it goes back. */
    val askedMeal: String? = savedStateHandle.get<String>(PlanDetailRoute::meal.name)

    /** A re-roll refused for something the user can allow: a lock that may no longer hold to drop ([DROP_LOCKS]), or days that have passed to make again too ([INCLUDE_PAST]). */
    data class Refused(val reroll: Reroll, val allow: String)

    /** A re-roll that could only be made outside the plan's limits: what stands in the way, what was let give way, and what was asked. */
    data class InTheWay(val needed: RelaxationNeeded, val allowed: List<String>, val reroll: Reroll)

    /**
     * The window that puts a favourite set on days of the plan: the profile's sets, null while they
     * are read, or why they could not be; and what came of putting one.
     */
    data class SetWindow(val sets: List<FavoriteSet>? = null, val readError: Throwable? = null, val applying: Boolean = false, val error: Throwable? = null)

    /**
     * What came of the last meal of one's own sent from its window: [added], so that the window is
     * done; or the fields the API [refused], by their paths, or why it could not be added otherwise.
     */
    data class CustomMealSent(val added: Boolean = false, val refused: Map<String, FieldRefusal> = emptyMap(), val error: Throwable? = null)

    /**
     * The window that carries what is left of [meal] of [date] to the next day: where it can go once the
     * API said ([offer]), why it could not say, and the leftover on its way. [fromPot]: what the meal's pot
     * cooked already will have left beside its portion goes, and the meal stays as it is.
     */
    data class LeftoverWindow(
        val meal: Meal,
        val date: String,
        val offer: LeftoverOffer? = null,
        val error: Throwable? = null,
        val sending: Boolean = false,
        val fromPot: Boolean = false,
    ) {
        /** Whether the window is the one of [meal], of its own portion or [fromPot]: another may be open by the time an answer comes. */
        fun isOf(meal: Meal, fromPot: Boolean): Boolean = this.meal.id == meal.id && this.fromPot == fromPot
    }

    /** Where the last leftover went: the day and time of day, and whether to the next plan. */
    data class LeftoverWent(val date: String, val slot: String, val otherPlan: Boolean)

    /**
     * A change answered with the plan as it left it: what it was, as the day's history names it ([cause], the card's
     * title), the day it was of where it was of one, and of days made again the meals that got their recipe again for
     * want of another ([same]).
     */
    data class Changed(val cause: String, val date: String? = null, val same: List<MealPlace> = emptyList())

    /**
     * A swap that can be taken back: the meal it was of, and the revision it left the plan at; and the
     * recipe a substitution made where no model worded its text, whose words can be corrected.
     */
    data class LastSwap(val mealId: String, val revision: Int, val reword: String? = null)

    data class UiState(
        val loading: Boolean = true,
        val plan: MealPlan? = null,
        val selectedDay: Int = 0,
        val offline: Boolean = false,
        /** A read asked for by pulling the screen down is under way. */
        val pulled: Boolean = false,
        /** When the plan shown was read: from the server, or into the copy shown before its answer. */
        val readAt: Long? = null,
        /** The meal an offer is being asked for, while it is asked. */
        val offering: String? = null,
        /** A recipe offered in the place of a meal, until it is taken or put away. */
        val offer: SwapOffer? = null,
        val taking: Boolean = false,
        /** Offers put first what the pantry covers. */
        val swapWithPantry: Boolean = true,
        /** The recipes the profile marked and did not mark to avoid: the favourites a meal can be swapped to. */
        val liked: List<MarkedRecipe> = emptyList(),
        /** Why the favourites could not be read, where none were before. */
        val likedFailed: Throwable? = null,
        /** Whether the account has a model to ask; null until that is known. */
        val aiOn: Boolean? = null,
        /** The name of the plan's profile, of a joint plan: what its portion of a pot is called beside the other's; null until known. */
        val profileName: String? = null,
        /** An eaten mark, a meal of one's own, a rebalance or the plan's deletion is on its way. */
        val changing: Boolean = false,
        /** What the last change rebalanced, until it is put away. */
        val rebalance: Rebalance? = null,
        /** What the last change did to the shopping lists and the freezer, until it is put away. */
        val effects: PlanEffects? = null,
        /** The last change, where it answered with the plan as it left it, until it is put away. */
        val changed: Changed? = null,
        /** The swap the last change was, which can be taken back: said until it is put away, even where no portion moved. */
        val lastSwap: LastSwap? = null,
        /** The last change, where its answer offers to take it back whole ("Cofnij zmianę"), until the card is put away. */
        val changeUndo: ChangeUndo? = null,
        /** The recipe a substitution made whose words are being corrected in their window. */
        val rewording: String? = null,
        /** What a press to resize a day left of its gap where it moved nothing, and of which day: what it says instead of nothing. */
        val resizeLeft: Pair<String, Double>? = null,
        /** Why the engine stood in for a model in the last change, until it is put away. */
        val notice: String? = null,
        /** The plan is gone: the screen is done. */
        val deleted: Boolean = false,
        val refused: Refused? = null,
        val inTheWay: InTheWay? = null,
        /** Swaps found that would use up what the plan opens, with the revision of the plan they were found for. */
        val useUpFound: UseUpFound? = null,
        val findingUseUp: Boolean = false,
        /** The window that puts a favourite set on days of the plan, while it is open. */
        val setWindow: SetWindow? = null,
        /** What came of a meal of one's own sent from its window, until the window is put away. */
        val customMeal: CustomMealSent? = null,
        /** The window that carries what is left of a meal to the next day, while it is open. */
        val leftoverWindow: LeftoverWindow? = null,
        /** The leftover whose undo is asked in its window, while it is open. */
        val undoingLeftover: Meal? = null,
        /** Where the last leftover went, until it is put away. */
        val leftoverWent: LeftoverWent? = null,
        /** The changes of the plan that wait to be sent, in the order they were made. */
        val waiting: List<Waiting> = emptyList(),
        val error: Throwable? = null,
    ) {
        /** The swaps found that would use up what the plan opens, while the plan is the one they were found for. */
        val useUp: UseUpFound? get() = useUpFound?.takeIf { it.revision == plan?.revision }

        /** The plan shown: as read, with its changes that wait to be sent over it. */
        val shown: MealPlan? get() = plan?.withWaiting(waiting.map(Waiting::change))

        /** The meals with a change that waits to be sent: an eaten mark, or a meal of one's own added, under its key. */
        val waitingMeals: Set<String> get() = waiting.flatMapTo(mutableSetOf()) { waiting ->
            when (val change = waiting.change) {
                // A mark for both waits on the other person's meal as well.
                is QueuedChange.Eaten -> listOfNotNull(change.mealId, change.also?.mealId)
                is QueuedChange.OwnMealAdded -> listOf(change.key)
                else -> emptyList()
            }
        }

        /** The meals of one's own that wait to be added, by their keys: the change in the queue that takes each back. */
        val waitingAdditions: Map<String, Long> get() =
            waiting.mapNotNull { waiting -> (waiting.change as? QueuedChange.OwnMealAdded)?.let { it.key to waiting.id } }.toMap()
    }

    // The changes waiting are over the plan from its first moment, as the queue last told them.
    private val _state = MutableStateFlow(UiState(waiting = ofThePlan(queue.waitingAtHand)))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _mealWindow = MutableStateFlow(EntryWindowState())

    /** The window that adds a meal of one's own, while it is open: what it is of, as the diary's window picks it. */
    val mealWindowState: StateFlow<EntryWindowState> = _mealWindow.asStateFlow()

    /** What looks for, picks and reads a code in that window, as in the diary's. */
    val mealWindow = EntryWindow(
        viewModelScope,
        diary,
        recipes,
        server.rules,
        read = { _mealWindow.value },
        write = { change -> _mealWindow.update(change) },
        open = ::openMealWindow,
        // It is sent with the day and the place its window holds: `addMealOf`.
        add = {},
        close = ::closeMealWindow,
    )

    private val again = ReadingAnew()

    /** The read of the plan under way, which one asked for later ends: the older answer is not what is shown last. */
    private var reading: Job? = null

    /** The recipe asked for in the place of a meal, on its way. */
    private var asking: Job? = null

    /**
     * Counts the windows of a meal of one's own put away: what came of a meal is said in the window it was written in,
     * and closes no other.
     */
    private var mealWindows = 0

    /** The meals of one's own taken back while they waited: they leave the queue unsent. */
    private val withdrawn = mutableSetOf<Long>()

    /** The refused changes of the plan already read again for. */
    private val heard = mutableSetOf<Long>()

    init {
        // The window of a meal of one's own that Android ended the app with comes back as it was left.
        savedStateHandle.get<String>(KEPT_MEAL_WINDOW)
            ?.let { runCatching { KeptEntryForm.json.decodeFromString<KeptEntryForm>(it) }.getOrNull() }
            ?.let(mealWindow::restore)
        viewModelScope.launch {
            _mealWindow.map { it.form?.let(KeptEntryForm::of) }.distinctUntilChanged().collect { form ->
                savedStateHandle[KEPT_MEAL_WINDOW] = form?.let { KeptEntryForm.json.encodeToString(it) }
            }
        }
        load()
        followAiMode()
        followWaiting()
        followRefused()
    }

    /**
     * Reads the plan again when the screen is shown again, from a change made elsewhere; on coming back
     * to the front only as often as [ReadingAnew] lets it.
     */
    fun shownAgain(cameToTheFront: Boolean) {
        if (!_state.value.loading && again.due(cameToTheFront)) readAnew()
    }

    /** Reads the plan again at once, the screen pulled down. */
    fun pull() {
        if (_state.value.loading || _state.value.pulled) return
        _state.update { it.copy(pulled = true) }
        readAnew()
    }

    /**
     * Reads the plan again, keeping what is shown until the answer is there. A change made on this
     * screen while it was read was answered after it, so its plan is the newer one and stays.
     */
    private fun readAnew() {
        again.begun()
        val before = _state.value.plan
        reading?.cancel()
        reading = viewModelScope.launch {
            attempt { plans.refreshPlan(planId) }
                .onSuccess { fresh ->
                    _state.update {
                        if (it.plan !== before) return@update it.copy(pulled = false)
                        it.copy(plan = fresh, selectedDay = it.selectedDay.coerceIn(0, (fresh.days.size - 1).coerceAtLeast(0)), offline = false, pulled = false, readAt = System.currentTimeMillis())
                    }
                    if (likedIn != appLanguage()) readSwapChoices(fresh.profileId)
                    if (fresh.joint != null) readProfileName(fresh.profileId)
                }
                .onFailure { e ->
                    _state.update {
                        if (e.isPlanGone()) it.copy(plan = null, error = e, offline = false, pulled = false)
                        else it.copy(offline = it.offline || (e is IOException && it.plan != null), pulled = false)
                    }
                }
        }
    }

    /**
     * Follows the plan's changes that wait to be sent. Once one is sent, the server has answered: the
     * screen is no longer offline, and the plan is read again as the server answered it.
     */
    private fun followWaiting() {
        viewModelScope.launch {
            queue.waiting.map(::ofThePlan)
                .distinctUntilChanged()
                .collect { waiting ->
                    val sent = _state.value.waiting.any { before -> waiting.none { it.id == before.id } && before.id !in withdrawn }
                    withdrawn.retainAll { id -> waiting.any { it.id == id } }
                    _state.update { it.copy(waiting = waiting, offline = it.offline && !sent) }
                    if (sent) readSent()
                }
        }
    }

    private fun ofThePlan(waiting: List<Waiting>): List<Waiting> = waiting.filter { planId in plansOf(it.change) }

    /**
     * A change of the plan the queue sent and the server refused as not found (a meal, a day, the plan): the plan is
     * read again, whose own answer says whether it is gone, as a plan removed on another device is.
     */
    private fun followRefused() {
        viewModelScope.launch {
            queue.refused
                .map { refused -> refused.filter { one -> one.code in NOT_FOUND && one.change?.let { planId in plansOf(it) } == true }.map { it.id }.toSet() }
                .distinctUntilChanged()
                .collect { ids ->
                    if (!heard.containsAll(ids)) {
                        heard += ids
                        reload()
                    }
                }
        }
    }

    /** The plan as the copy kept of it now holds it: as the server answered the changes sent. */
    private fun readSent() {
        viewModelScope.launch {
            val kept = attempt { plans.cachedPlan(planId) }.getOrNull() ?: return@launch
            _state.update { it.copy(plan = kept) }
        }
    }

    /** AI turned on or off in the account's settings shows here as soon as it is. */
    private fun followAiMode() {
        viewModelScope.launch { users.aiModeChanges.collect { mode -> _state.update { it.copy(aiOn = mode != AiModes.NONE) } } }
    }

    /**
     * The plan as the phone has it, and then as the server does. One at hand is there at once, so that the screen has it whole
     * as it sets off; the copy of one takes a while to read. A change of it answered before the server's plan is the newer.
     */
    fun load() {
        again.begun()
        reading?.cancel()
        reading = viewModelScope.launch {
            // The queue says what waits to be sent when it changes, and not again for a screen begun anew: that stays.
            _state.update { UiState(loading = true, aiOn = it.aiOn, waiting = it.waiting) }
            val cached = plans.cachedPlan(planId)
            if (cached != null) _state.update { it.copy(loading = false, plan = cached, selectedDay = dayOf(cached), readAt = cached.syncedAt) }
            attempt { plans.refreshPlan(planId) }
                .onSuccess { fresh ->
                    _state.update {
                        val plan = if (it.plan === cached) fresh else it.plan
                        it.copy(loading = false, plan = plan, selectedDay = if (cached == null) dayOf(fresh) else it.selectedDay, readAt = System.currentTimeMillis())
                    }
                    readSwapChoices(fresh.profileId)
                    if (fresh.joint != null) readProfileName(fresh.profileId)
                }
                .onFailure { e ->
                    // A plan the API says is not there was deleted elsewhere: its copy is gone too, and so is the screen's.
                    val gone = e.isPlanGone()
                    _state.update {
                        it.copy(
                            loading = false,
                            plan = it.plan.takeUnless { gone },
                            offline = e is IOException && it.plan != null,
                            error = e.takeIf { _ -> it.plan == null || gone },
                        )
                    }
                }
        }
    }

    /**
     * The day a plan opens at: the one it was opened at (a day of the calendar, of the diary, of a list), else today
     * where the plan holds it, as the web opens it, else its first.
     */
    private fun dayOf(plan: MealPlan): Int {
        val at = openAt ?: LocalDate.now().toString()
        return plan.days.indexOfFirst { it.date == at }.coerceAtLeast(0)
    }

    fun selectDay(index: Int) {
        _state.update { it.copy(selectedDay = index, resizeLeft = null) }
    }

    /** The language the favourites a meal can be swapped to are named in; null until they are read. */
    private var likedIn: String? = null

    /**
     * The favourites a meal can be swapped to, and whether a model can be asked: what fails to come
     * leaves the picker as it is, saying why where it has none to show, and the model's ask off, until
     * the plan is read again.
     */
    private fun readSwapChoices(profileId: String) {
        viewModelScope.launch {
            val language = appLanguage()
            val marked = attempt { favorites.marked(profileId) }
            val liked = marked.getOrNull()?.filter { it.sentiment != "avoid" }
            if (liked != null) likedIn = language
            val aiOn = attempt { users.me() }.getOrNull()?.let { it.aiMode != AiModes.NONE }
            _state.update { it.copy(liked = liked ?: it.liked, likedFailed = marked.exceptionOrNull().takeIf { likedIn == null }, aiOn = aiOn) }
        }
    }

    /** Reads the favourites again, asked where they could not be read. */
    fun readFavorites() {
        _state.value.plan?.let { readSwapChoices(it.profileId) }
    }

    /**
     * The name of the plan's profile, for the portions of a pot and the meals only this person eats; what fails to come
     * leaves the portion named as the user's, and such a meal unmarked.
     */
    private fun readProfileName(profileId: String) {
        if (_state.value.profileName != null) return
        viewModelScope.launch {
            val name = attempt { profiles.profile(profileId) }.getOrNull()?.figures?.name
            _state.update { it.copy(profileName = name) }
        }
    }

    /** Asks for a recipe to put in the place of [mealId], as [how] says: of a meal both people share, a dish for both. */
    fun offerSwap(mealId: String, how: SwapAsk = SwapAsk("random")) = ask(mealId, how.copy(forAll = shared(mealId) != null), seen = emptyList())

    /** Asks the offer on screen again, of a shared meal: for both people, or for this plan alone. */
    fun offerFor(forAll: Boolean) {
        val offer = _state.value.offer ?: return
        ask(offer.mealId, offer.ask.copy(forAll = forAll), seen = emptyList())
    }

    /** Another recipe for the meal of the offer on screen, than those offered for it so far. */
    fun anotherOffer() {
        val offer = _state.value.offer ?: return
        ask(offer.mealId, offer.ask, offer.seen)
    }

    fun setSwapWithPantry(on: Boolean) {
        _state.update { it.copy(swapWithPantry = on) }
    }


    /** Puts the offer away: another recipe asked for from it is not waited for, and does not bring it back. */
    fun dismissOffer() {
        asking?.cancel()
        _state.update { it.copy(offer = null, offering = null) }
    }

    /** Takes the recipe on offer, on this meal alone or with the others of its cooking. */
    fun takeOffer(together: Boolean = false) {
        val offer = _state.value.offer ?: return
        if (_state.value.taking) return
        viewModelScope.launch {
            _state.update { it.copy(taking = true, error = null) }
            attempt { plans.takeSwap(offer, together) }
                .onSuccess { taken ->
                    _state.update {
                        it.copy(
                            plan = taken.plan,
                            offer = null,
                            taking = false,
                            rebalance = taken.rebalance.shown(), changed = null, effects = taken.effects,
                            lastSwap = LastSwap(offer.mealId, taken.plan.revision), changeUndo = taken.undo,
                        )
                    }
                }
                .onFailure { e ->
                    // The offer was for the plan as it was: it does not outlive a refusal.
                    _state.update { it.copy(offer = null, taking = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /**
     * Marks a meal eaten or not; a meal of one's own that waits to be added is marked once the server has it. Once the
     * server has the mark, on a day no list covers, what was eaten may come off the pantry, or what was taken go back:
     * never by itself. Eaten by both, both portions, as the server works them out together; a mark is taken back for
     * one person at a time.
     */
    fun setEaten(mealId: String, eaten: Boolean, forAll: Boolean = false) {
        if (mealId in _state.value.waitingAdditions) return
        val also = shared(mealId)?.takeIf { forAll }?.let { QueuedChange.OtherMeal(it.with.planId, it.with.mealId) }
        val meal = EatenOf.Meal(planId, mealId)
        queued(sent = {
            when {
                eaten && also != null -> pantryQuestions.askBoth(meal)
                else -> pantryQuestions.ask(meal, if (eaten) PantryQuestion.TAKE else PantryQuestion.GIVE_BACK)
            }
        }) { plans.setEaten(planId, mealId, eaten, also) }
    }

    /** What eating a meal does to the pantry, asked once the server has its mark (`EatenPantryDialog`). */
    private val pantryQuestions = PantryQuestions(viewModelScope, pantry)
    val pantryWindow: StateFlow<PantryWindow?> = pantryQuestions.window

    /** The window's press: what was eaten taken off the pantry, or what was taken given back. */
    fun confirmPantry() = pantryQuestions.confirm()

    /** The window put away: the pantry stays as it is. */
    fun closePantry() = pantryQuestions.close()

    /**
     * Says how the dishes both people of a joint plan eat are cooked, [apart] or in one pot, in both plans: from today,
     * the meals neither ate, and the plan's own setting; with [date], that day alone. It needs the network.
     */
    fun setCookApart(apart: Boolean, date: String? = null) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.setCookApart(planId, apart, date) }
                .onSuccess { plan -> _state.update { it.copy(plan = plan, changing = false) } }
                .onFailure { e -> _state.update { it.copy(changing = false, error = e) } }
        }
    }

    /** Says how a shared meal is cooked, in both plans: each portion apart, or in one pot. It needs the network. */
    fun setApart(sharedMealId: String, apart: Boolean) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.setApart(planId, sharedMealId, apart) }
                .onSuccess { plan -> _state.update { it.copy(plan = plan, changing = false) } }
                .onFailure { e -> _state.update { it.copy(changing = false, error = e) } }
        }
    }

    /**
     * "Dodaj do spiżarni" of [rest]: what the plan leaves of it goes into the profile's pantry as frozen, once. A rest
     * the plan no longer freezes, or eats whole, says so and the plan is read again.
     */
    fun keepFrozen(rest: FrozenRest) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.keepFrozen(planId, rest.ingredientId, rest.date) }
                .onSuccess { plan -> _state.update { it.copy(plan = plan, changing = false) } }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || (e is ApiException && e.code == "FROZEN_REST_GONE")) reload()
                }
        }
    }

    /**
     * What [date] takes out of the freezer, answered: [taken] the packages taken out ("Wyjęte", "Wybierz paczki"), or null
     * for "Nic nie wyjmuję"; the plan is read again, which says it, and so is the pantry where it changed.
     */
    fun answerThaw(date: String, taken: List<Pair<ThawFood, ThawParcel>>?) {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.answerThaw(plan.profileId, date, taken) }
                .onSuccess {
                    _state.update { it.copy(changing = false) }
                    reload()
                }
                .onFailure { e -> _state.update { it.copy(changing = false, error = e) } }
        }
    }

    /** "Cofnij" of what [date] took out of the freezer, before the day; the plan is read again. */
    fun undoThaw(date: String) {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.undoThaw(plan.profileId, date) }
                .onSuccess {
                    _state.update { it.copy(changing = false) }
                    reload()
                }
                .onFailure { e -> _state.update { it.copy(changing = false, error = e) } }
        }
    }

    /**
     * "Dodaj do spiżarni" of what one food's [packs] leave: each pack not given yet goes into the profile's pantry as
     * fresh food, one after another, once. A pack the plan no longer leaves anything of says so and the plan is read
     * again.
     */
    fun keepLeft(packs: List<OpenPack>) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            var result: Result<MealPlan>? = null
            for (pack in packs.filter { !it.inPantry }) {
                result = attempt { plans.keepLeft(planId, pack.ingredientId, pack.date) }
                if (result.isFailure) break
            }
            val done = result ?: return@launch _state.update { it.copy(changing = false) }
            done
                .onSuccess { plan -> _state.update { it.copy(plan = plan, changing = false) } }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || (e is ApiException && e.code == "PACK_LEFT_GONE")) reload()
                }
        }
    }

    /**
     * Opens the window that carries what is left of [meal] of [date] to the next day, or, [fromPot], what its
     * pot cooked already will have left, and asks the API where it can go. It needs the network.
     */
    fun openLeftover(meal: Meal, date: String, fromPot: Boolean = false) {
        _state.update { it.copy(leftoverWindow = LeftoverWindow(meal, date, fromPot = fromPot), leftoverWent = null) }
        viewModelScope.launch {
            attempt { plans.leftoverOffer(planId, meal.id, fromPot) }
                .onSuccess { offer -> _state.update { s -> if (s.leftoverWindow?.isOf(meal, fromPot) == true) s.copy(leftoverWindow = s.leftoverWindow.copy(offer = offer)) else s } }
                .onFailure { e -> _state.update { s -> if (s.leftoverWindow?.isOf(meal, fromPot) == true) s.copy(leftoverWindow = s.leftoverWindow.copy(error = e)) else s } }
        }
    }

    /** The leftover's window put away. */
    fun leftoverClosed() {
        _state.update { it.copy(leftoverWindow = null) }
    }

    /**
     * Sends the leftover as its window says it: the part [left] of the portion to the meal of the next day
     * at [slot], [theirLeft] of the other person's where it goes too. The plan comes back on that day,
     * where it is of this plan.
     */
    fun putLeftover(slot: String, left: Double, theirLeft: Double? = null) {
        val window = _state.value.leftoverWindow ?: return
        val offer = window.offer ?: return
        if (window.sending) return
        viewModelScope.launch {
            _state.update { it.copy(leftoverWindow = window.copy(sending = true, error = null)) }
            attempt { plans.putLeftover(planId, window.meal.id, slot, left, theirLeft, fromPot = window.fromPot) }
                .onSuccess { changed ->
                    val here = offer.planId == planId
                    _state.update { s ->
                        s.copy(
                            plan = changed.plan,
                            // The window of another meal opened meanwhile stays open.
                            leftoverWindow = s.leftoverWindow?.takeUnless { it.isOf(window.meal, window.fromPot) },
                            rebalance = null, changed = null, effects = null,
                            lastSwap = null, changeUndo = null,
                            leftoverWent = LeftoverWent(offer.date, slot, otherPlan = !here),
                            selectedDay = changed.plan.days.indexOfFirst { it.date == offer.date }.takeIf { here && it >= 0 } ?: s.selectedDay,
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { s ->
                        // Said in its window, and on the page once that is put away.
                        if (s.leftoverWindow?.isOf(window.meal, window.fromPot) == true) s.copy(leftoverWindow = s.leftoverWindow.copy(sending = false, error = e))
                        else s.copy(error = e)
                    }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** What was said of where the last leftover went, put away. */
    fun leftoverWentSeen() {
        _state.update { it.copy(leftoverWent = null) }
    }

    /** Asks whether to undo the leftover [meal], or puts that question away with null. */
    fun askUndoLeftover(meal: Meal?) {
        _state.update { it.copy(undoingLeftover = meal) }
    }

    /** Undoes the leftover asked of, [forAll] the other person's made with it as well. It needs the network. */
    fun undoLeftover(forAll: Boolean) {
        val meal = _state.value.undoingLeftover ?: return
        _state.update { it.copy(undoingLeftover = null) }
        change(said = false) { plans.undoLeftover(planId, meal.id, forAll) }
    }

    /** What [mealId] shares with the other plan of a joint plan, as the plan on screen has it; null for a meal of this plan alone. */
    private fun shared(mealId: String): SharedMeal? =
        _state.value.shown?.days?.firstNotNullOfOrNull { day -> day.meals.firstOrNull { it.id == mealId } }?.shared

    /**
     * Adds [meal] of the user's own to the day of [date] (yyyy-MM-dd), beside its meals or in the
     * place of the meal [replaces]; what came of it is [UiState.customMeal], for its window.
     */
    fun addCustomMeal(date: String, meal: CustomMeal, replaces: String? = null) {
        if (_state.value.changing) return
        val asked = mealWindows
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null, customMeal = CustomMealSent()) }
            attempt { plans.addCustomMeal(planId, date, meal, replaces) }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(
                                plan = submitted.answer.plan,
                                changing = false,
                                rebalance = submitted.answer.rebalance.shown(), changed = null, effects = submitted.answer.effects,
                                lastSwap = null, changeUndo = submitted.answer.undo,
                                customMeal = it.added(asked),
                            )
                            // Kept to be sent: shown on its day as one of the changes waiting, and the window is done.
                            is Submitted.Kept -> it.copy(changing = false, customMeal = it.added(asked), offline = it.offline || submitted.offline)
                        }
                    }
                }
                .onFailure { e ->
                    // The window says why, by its fields where the API named them; once it is put away, the page does.
                    val refused = (e as? ApiException)?.fieldRefusals.orEmpty()
                    _state.update {
                        if (asked != mealWindows) it.copy(changing = false, error = e)
                        else it.copy(changing = false, customMeal = CustomMealSent(refused = refused, error = e.takeIf { refused.isEmpty() }))
                    }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** What the window of a meal of one's own is told once the meal [asked] for from it is added: that window is done. */
    private fun UiState.added(asked: Int): CustomMealSent? = if (asked == mealWindows) CustomMealSent(added = true) else customMeal

    /** The window of a meal of one's own put away, or done: what came of the meal goes with it. */
    fun customMealClosed() {
        mealWindows += 1
        _state.update { it.copy(customMeal = null) }
        closeMealWindow()
    }

    /** Opens the window of a meal of one's own at its figures typed by hand, as it always opened. */
    fun openMealWindow() {
        mealWindow.stop()
        // Its time of day is the window's own field: the form's is not read.
        _mealWindow.value = EntryWindowState(form = EntryForm(kind = EntryKind.MEAL, slot = "lunch"))
    }

    /** Puts that window's search and what it picked away. */
    fun closeMealWindow() {
        mealWindow.stop()
        _mealWindow.value = EntryWindowState()
    }

    /**
     * Adds to the day of [date], at [slot], a meal of one's own of what the window picked ([of]), beside the day's meals
     * or in the place of [replaces]. A refusal is said by the window's fields where the API named one, as the diary's
     * window says it; the window stays to be put right.
     */
    fun addMealOf(date: String, slot: String, of: NewDiaryEntry, replaces: String? = null) {
        if (_state.value.changing || _mealWindow.value.sending) return
        val asked = mealWindows
        _mealWindow.update { it.copy(sending = true, showProblems = true, refused = emptyMap(), windowError = null) }
        _state.update { it.copy(changing = true, error = null, customMeal = CustomMealSent()) }
        viewModelScope.launch {
            attempt { plans.addMealOf(planId, date, slot, of, replaces) }
                .onSuccess { answer ->
                    if (asked == mealWindows) _mealWindow.update { it.copy(sending = false) }
                    _state.update {
                        it.copy(
                            plan = answer.plan,
                            changing = false,
                            rebalance = answer.rebalance.shown(), changed = null, effects = answer.effects,
                            lastSwap = null, changeUndo = answer.undo,
                            customMeal = it.added(asked),
                        )
                    }
                }
                .onFailure { e ->
                    // The API names what it refused under what the meal is of: `of.servings`, `of.amount.quantity`.
                    val fields = EntryField.entries.map { it.path }
                    val refused = (e as? ApiException)?.fieldRefusals.orEmpty()
                        .mapKeys { (path, _) -> path.removePrefix("of.") }
                        .filterKeys { it in fields }
                    if (asked == mealWindows) {
                        _mealWindow.update { it.copy(sending = false, refused = refused, windowError = e.takeIf { refused.isEmpty() }) }
                        _state.update { it.copy(changing = false, customMeal = null) }
                    } else {
                        // Its window was put away: the page says it.
                        _state.update { it.copy(changing = false, error = e) }
                    }
                    if (e.isPlanChanged()) reload()
                }
        }
    }

    /**
     * Takes a meal off its day. One of one's own that waits to be added is taken out of the queue
     * instead, unless it was sent meanwhile: then the plan is read again as the server answered it.
     */
    fun removeMeal(mealId: String, forAll: Boolean = false) {
        val waiting = _state.value.waitingAdditions[mealId]
        val also = shared(mealId)?.takeIf { forAll && !it.with.eaten }?.let { QueuedChange.OtherMeal(it.with.planId, it.with.mealId) }
        if (waiting == null) return queued { plans.removeMeal(planId, mealId, also) }
        withdrawn += waiting
        viewModelScope.launch {
            if (!queue.withdraw(waiting)) {
                withdrawn -= waiting
                readSent()
            }
        }
    }

    /** Puts the meals the last change scaled back as they were. */
    fun undoRebalance() {
        val rebalance = _state.value.rebalance ?: return
        change(said = false) { plans.undo(planId, rebalance) }
    }

    /** Takes the last swap back, dish and portions, on the plan as it left it. */
    fun undoSwap() {
        val swap = _state.value.lastSwap ?: return
        change(said = false) { plans.undoSwap(planId, swap.revision) }
    }

    /** "Cofnij zmianę": the last change taken back whole, its day as it was before it. */
    fun undoChange() {
        val undo = _state.value.changeUndo ?: return
        change(said = false) { plans.undoChange(planId, undo.dayId, undo.eventId) }
    }

    /** "Zablokuj porcję" ([held]) or "Odblokuj porcję" of [mealId]: taking the hold off sizes its day, which the card says. */
    fun holdPortion(mealId: String, held: Boolean) = change { plans.holdPortion(planId, mealId, held) }

    /** Resizes the meals of the day of [date] not eaten yet, the diary counted as eaten; a press that moves nothing says so. */
    fun resizeDay(date: String) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null, resizeLeft = null) }
            attempt { plans.resizeDay(planId, date) }
                .onSuccess { resized ->
                    _state.update {
                        it.copy(
                            plan = resized.plan,
                            changing = false,
                            rebalance = resized.rebalance.shown(), changed = null, effects = resized.effects,
                            lastSwap = null, changeUndo = resized.undo,
                            resizeLeft = resized.rebalance?.takeIf { rebalance -> rebalance.changes.isEmpty() }?.let { rebalance -> date to rebalance.unabsorbedKcal },
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /**
     * Spreads what the days from [from] (today where it is left out) are off their targets by over
     * the remaining days of the plan; a press that moves nothing says so, on the day it was made on.
     */
    fun spread(from: String? = null, on: String? = null) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null, resizeLeft = null) }
            attempt { plans.rebalanceRest(planId, from) }
                .onSuccess { spread ->
                    _state.update {
                        it.copy(
                            plan = spread.plan,
                            changing = false,
                            rebalance = spread.rebalance.shown(), changed = null, effects = spread.effects,
                            lastSwap = null, changeUndo = spread.undo,
                            resizeLeft = spread.rebalance?.takeIf { rebalance -> rebalance.changes.isEmpty() && on != null }?.let { rebalance -> on!! to rebalance.unabsorbedKcal },
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** Evens out [week] of the plan: its days from today on get the targets that bring its average back to the plan's target. */
    fun evenWeek(week: PlanWeek) {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.evenWeek(planId, week.from, plan.revision) }
                .onSuccess { evened -> changedTo(evened, Changed("week-evened")) }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** Takes the profile's target into the plan from today, the same dishes in other portions. */
    fun retarget() {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.retarget(planId, plan.revision) }
                .onSuccess { taken -> changedTo(taken, Changed("retarget")) }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** Takes the profile's number of meals a day into the plan from today ("Uzupełnij lub odejmij"), the dishes staying. */
    fun takeMealCount() {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.takeMealCount(planId, plan.revision) }
                .onSuccess { taken -> changedTo(taken, Changed("meal-count")) }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** The plan changed from the history of one of its days: the card goes, and the plan is the server's again. */
    fun changedElsewhere() {
        _state.update { it.copy(rebalance = null, changed = null, effects = null, lastSwap = null, changeUndo = null, notice = null) }
        reload()
    }

    fun dismissRebalance() {
        _state.update { it.copy(rebalance = null, changed = null, effects = null, lastSwap = null, changeUndo = null, notice = null) }
    }

    /** Opens the window the words of [recipeId], a recipe a substitution made, are corrected in. */
    fun reword(recipeId: String) =
        _state.update { it.copy(rewording = recipeId, rebalance = null, changed = null, effects = null, lastSwap = null, changeUndo = null, notice = null) }

    fun stopRewording() = _state.update { it.copy(rewording = null) }

    /** The words were written: the plan, which holds the recipe, is read again. */
    fun reworded() {
        stopRewording()
        reload()
    }

    /** An ingredient substituted in [mealId] in its window: the plan it left, what it rebalanced, and why a model did not reword the text where it was asked to. */
    fun substituted(result: Rebalanced, mealId: String) {
        _state.update {
            it.copy(
                plan = result.plan,
                rebalance = result.rebalance.shown(), changed = null, effects = result.effects, changeUndo = result.undo,
                lastSwap = LastSwap(
                    mealId,
                    result.plan.revision,
                    reword = result.plan.days.flatMap { day -> day.meals }.firstOrNull { meal -> meal.id == mealId }
                        ?.recipeId?.takeUnless { result.worded },
                ),
                notice = result.fallbackReason,
            )
        }
    }

    /** Looks for swaps that would use up what the plan opens, put in order by a model where [weigh] and the account has one. */
    fun findUseUp(weigh: Boolean = false) {
        val current = _state.value
        if (current.findingUseUp || current.changing) return
        viewModelScope.launch {
            _state.update { it.copy(findingUseUp = true, error = null) }
            attempt { plans.useUp(planId, weigh = weigh && current.aiOn == true) }
                .onSuccess { found -> _state.update { it.copy(findingUseUp = false, useUpFound = found) } }
                .onFailure { e -> _state.update { it.copy(findingUseUp = false, error = e) } }
        }
    }

    /** Takes a swap that uses up what the plan opens: the swaps found were for the plan as it was, and go with it. */
    fun takeUseUp(swap: UseUpSwap) {
        val found = _state.value.useUp ?: return
        _state.update { it.copy(useUpFound = null) }
        change(swapped = swap.mealId) { plans.takeUseUp(planId, found.revision, swap) }
    }

    /** Opens the window that puts a favourite set on days of the plan, and reads the profile's sets for it. */
    fun openSetWindow() {
        val plan = _state.value.plan ?: return
        _state.update { it.copy(setWindow = SetWindow()) }
        viewModelScope.launch {
            attempt { favorites.sets(plan.profileId) }
                .onSuccess { sets -> _state.update { it.copy(setWindow = it.setWindow?.copy(sets = sets)) } }
                .onFailure { e -> _state.update { it.copy(setWindow = it.setWindow?.copy(sets = emptyList(), readError = e)) } }
        }
    }

    /** Closes the window of the sets, unless one is being put on the plan. */
    fun closeSetWindow() {
        _state.update { if (it.setWindow?.applying == true) it else it.copy(setWindow = null) }
    }

    /** Puts the set [setId] on the days [dates] (yyyy-MM-dd) of the plan, and on the other meals of each cooking where [together]: the plan it leaves is shown, and the window closes. */
    fun applySet(setId: String, dates: List<String>, together: Boolean = false) {
        val window = _state.value.setWindow ?: return
        if (window.applying || _state.value.changing) return
        _state.update { it.copy(setWindow = window.copy(applying = true, error = null)) }
        viewModelScope.launch {
            attempt { plans.applySet(setId, planId, dates, together) }
                .onSuccess { plan ->
                    _state.update { it.copy(setWindow = null) }
                    changedTo(plan, Changed("favorite-set", date = dates.minOrNull()))
                }
                .onFailure { e ->
                    _state.update { it.copy(setWindow = it.setWindow?.copy(applying = false, error = e)) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** A day of [date] filled another way, taken in its window, or set otherwise in its settings: [cause] says which. */
    fun dayTaken(plan: MealPlan, cause: String, date: String) {
        changedTo(plan, Changed(cause, date = date))
    }

    /**
     * A change answered with the plan as it left it, [changed]: the plan shown, and a card where the change made a list
     * stop matching it, moved what the freezer gives, of days made again gave a meal its recipe again, or can be taken
     * back whole.
     */
    private fun changedTo(plan: MealPlan, changed: Changed) {
        val effects = plan.effects?.takeIf { it.told }
        _state.update {
            it.copy(
                plan = plan,
                changing = false,
                rebalance = null,
                lastSwap = null,
                changeUndo = plan.undo,
                notice = null,
                effects = effects,
                changed = changed.takeIf { effects != null || changed.same.isNotEmpty() || plan.undo != null },
            )
        }
    }

    /** The plan read anew: another request may have changed it first. */
    fun readAgain() = reload()

    /** Makes the plan, a part of it or a day again, as the window asked. */
    fun reroll(asked: Reroll) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null, refused = null, inTheWay = null) }
            attempt { plans.reroll(planId, asked) }
                .onSuccess { plan ->
                    val day = plan.days.firstOrNull { it.id == asked.dayId }?.date
                    changedTo(plan, Changed("reroll", date = day, same = sameAgainOf(plan, day, asked)))
                }
                .onFailure { e ->
                    val allow = when ((e as? ApiException)?.code) {
                        "LOCKED_RECIPE_INELIGIBLE" -> DROP_LOCKS.takeUnless { asked.dropIneligibleLocks }
                        "NOTHING_TO_REGENERATE" -> INCLUDE_PAST.takeUnless { asked.includePast }
                        else -> null
                    }
                    val needed = plans.relaxationNeeded(e)
                    _state.update {
                        it.copy(
                            changing = false,
                            refused = allow?.let { what -> Refused(asked, what) },
                            // Where the window left them out, the limits the plan may already let give way.
                            inTheWay = needed?.let { n -> InTheWay(n, asked.allowRelaxations ?: it.plan?.mayGiveWay.orEmpty(), asked) },
                            error = e.takeIf { needed == null },
                        )
                    }
                }
        }
    }

    /** Why a change was not made is put away, with the way it could be asked for again. */
    fun failureSeen() {
        _state.update { it.copy(error = null, refused = null) }
    }

    /** Asks for the refused re-roll again, with what it was refused for allowed. */
    fun allowRefused() {
        val refused = _state.value.refused ?: return
        reroll(if (refused.allow == INCLUDE_PAST) refused.reroll.copy(includePast = true) else refused.reroll.copy(dropIneligibleLocks = true))
    }

    /** Asks for the same re-roll again, letting the limits that stood in the way give way too, in the order they do. */
    fun letGiveWay() {
        val inTheWay = _state.value.inTheWay ?: return
        reroll(inTheWay.reroll.copy(allowRelaxations = inGiveWayOrder(server.rules.value?.relaxations.orEmpty(), inTheWay.allowed + inTheWay.needed.needs)))
    }

    fun dismissInTheWay() {
        _state.update { it.copy(inTheWay = null) }
    }

    fun delete() {
        val plan = _state.value.plan ?: return
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { plans.delete(plan) }
                .onSuccess { _state.update { it.copy(changing = false, deleted = true) } }
                .onFailure { e -> _state.update { it.copy(changing = false, error = e) } }
        }
    }

    /**
     * A change of the plan, one at a time: the plan it leaves is shown, and what it rebalanced is
     * said where [said]; [swapped] is the meal of a swap, which can be taken back. The way back says
     * nothing of itself.
     */
    private fun change(said: Boolean = true, swapped: String? = null, block: suspend () -> Rebalanced) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { block() }
                .onSuccess { changed ->
                    _state.update {
                        it.copy(
                            plan = changed.plan,
                            changing = false,
                            rebalance = if (said) changed.rebalance.shown() else null,
                            changed = null, effects = changed.effects.takeIf { said },
                            lastSwap = swapped?.let { meal -> LastSwap(meal, changed.plan.revision) },
                            changeUndo = changed.undo.takeIf { said },
                        )
                    }
                }
                .onFailure { e ->
                    // A way back that failed is not offered again: the change it named may be past taking back.
                    _state.update { it.copy(changing = false, error = e, lastSwap = null, changeUndo = null) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /**
     * A change of the plan that waits for a network where there is none, one at a time: the plan it
     * leaves is shown with how its day was balanced, or, kept to be sent, the change is shown over the
     * plan as one of the changes waiting.
     */
    private fun queued(sent: () -> Unit = {}, block: suspend () -> Submitted<Rebalanced>) {
        if (_state.value.changing) return
        viewModelScope.launch {
            _state.update { it.copy(changing = true, error = null) }
            attempt { block() }
                .onSuccess { submitted ->
                    _state.update {
                        when (submitted) {
                            is Submitted.Sent -> it.copy(
                                plan = submitted.answer.plan,
                                changing = false,
                                rebalance = submitted.answer.rebalance.shown(),
                                changed = null,
                                effects = submitted.answer.effects,
                                lastSwap = null,
                                changeUndo = submitted.answer.undo,
                            )
                            is Submitted.Kept -> it.copy(changing = false, offline = it.offline || submitted.offline)
                        }
                    }
                    if (submitted is Submitted.Sent) sent()
                }
                .onFailure { e ->
                    _state.update { it.copy(changing = false, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** A rebalance is said where it scaled a meal. */
    private fun Rebalance?.shown(): Rebalance? = this?.takeIf { it.changes.isNotEmpty() }

    private fun ask(mealId: String, how: SwapAsk, seen: List<String>) {
        if (_state.value.offering != null) return
        asking = viewModelScope.launch {
            _state.update { it.copy(offering = mealId, error = null) }
            attempt { plans.offerSwap(planId, mealId, how, seen, _state.value.swapWithPantry) }
                .onSuccess { offer -> _state.update { it.copy(offering = null, offer = offer) } }
                .onFailure { e ->
                    _state.update { it.copy(offering = null, offer = null, error = e) }
                    if (e.isPlanChanged() || e.isNotFound()) reload()
                }
        }
    }

    /** Another request changed the plan first: the plan on screen is the server's again. */
    private fun reload() {
        viewModelScope.launch {
            attempt { plans.refreshPlan(planId) }
                .onSuccess { fresh -> _state.update { it.copy(plan = fresh) } }
                .onFailure { e -> if (e.isPlanGone()) _state.update { it.copy(plan = null, error = e) } }
        }
    }

    private fun Throwable.isPlanChanged() = this is ApiException && code == "PLAN_CHANGED"

    private fun Throwable.isPlanGone() = this is ApiException && code == "PLAN_NOT_FOUND"

    /** Refused because what it names is not there: the plan, or one of its days or meals, removed elsewhere. */
    private fun Throwable.isNotFound() = this is ApiException && code in NOT_FOUND

    companion object {
        /** The refusals of a change of a plan that say what it names is not there. */
        private val NOT_FOUND = setOf("PLAN_NOT_FOUND", "DAY_NOT_FOUND", "MEAL_NOT_FOUND")

        /** What a re-roll refused for a lock that may no longer hold is asked again with. */
        const val DROP_LOCKS = "dropIneligibleLocks"

        /** What a re-roll refused because every day asked for has passed is asked again with. */
        const val INCLUDE_PAST = "includePast"
    }
}

/** The plans a change is of: its own, and the other person's of a change made for both; none for a change of anything else. */
private fun plansOf(change: QueuedChange): List<String> = when (change) {
    is QueuedChange.Eaten -> listOfNotNull(change.planId, change.also?.planId)
    is QueuedChange.OwnMealAdded -> listOf(change.planId)
    is QueuedChange.MealRemoved -> listOfNotNull(change.planId, change.also?.planId)
    else -> emptyList()
}

/** A meal as an eaten mark leaves it: marked, and, of a mark for both, with the other person's portion marked too. */
private fun Meal.markedBy(change: QueuedChange.Eaten): Meal {
    val both = setOfNotNull(change.mealId, change.also?.mealId)
    if (id !in both) return this
    val other = shared?.takeIf { change.also != null && it.with.mealId in both }
    return copy(eaten = change.eaten, shared = other?.copy(with = other.with.copy(eaten = change.eaten)) ?: shared)
}

/**
 * The plan with its changes that wait to be sent over what was read, in the order they were made: a
 * meal marked eaten or not, a meal of one's own on its day, under its key, beside the meals of its
 * time of day or in the place of the one it replaces, and a meal taken off its day left out; a change
 * made for both people of a joint plan shows in either plan. The day's sums are the server's, once it
 * has the changes.
 */
internal fun MealPlan.withWaiting(waiting: List<QueuedChange>): MealPlan = waiting.filter { id in plansOf(it) }.fold(this) { plan, change ->
    when (change) {
        is QueuedChange.Eaten -> plan.mapDays { meals -> meals.map { it.markedBy(change) } }
        is QueuedChange.OwnMealAdded -> plan.copy(
            days = plan.days.map { day -> if (day.date != change.date) day else day.copy(meals = day.meals.withOwn(change.ownMeal(), change.replaces)) },
        )
        is QueuedChange.MealRemoved -> plan.mapDays { meals -> meals.filterNot { it.id == change.mealId || it.id == change.also?.mealId } }
        else -> plan
    }
}

private fun MealPlan.mapDays(meals: (List<Meal>) -> List<Meal>): MealPlan = copy(days = days.map { day -> day.copy(meals = meals(day.meals)) })

/** The meals of a day with [own] in the place of [replaces], or after the last of its time of day or before it. */
private fun List<Meal>.withOwn(own: Meal, replaces: String?): List<Meal> {
    if (replaces != null && any { it.id == replaces }) return map { if (it.id == replaces) own else it }
    val at = indexOfLast { MEAL_TYPES.indexOf(it.slot) <= MEAL_TYPES.indexOf(own.slot) } + 1
    return take(at) + own + drop(at)
}

/** The meal of one's own as its day shows it until the server has it: what its servings hold, nothing scaled. */
private fun QueuedChange.OwnMealAdded.ownMeal() = Meal(
    id = key,
    slot = slot,
    name = name,
    recipeId = null,
    servings = servings,
    eaten = false,
    offDiet = false,
    nutrition = Nutrition(calories * servings, (protein ?: 0.0) * servings, (fat ?: 0.0) * servings, (carbs ?: 0.0) * servings),
    lines = emptyList(),
    allergens = emptyList(),
    conflicts = emptyList(),
    disliked = emptyList(),
    custom = true,
    quantityScale = 1.0,
    cookAhead = null,
    byModel = null,
    outsideLimits = emptyList(),
    onlyRecipe = false,
    estimated = protein == null || fat == null || carbs == null,
)

/** Where the screen's saved state keeps the window of a meal of one's own, what it is of. */
private const val KEPT_MEAL_WINDOW = "keptMealWindow"

/**
 * The meals of the days [asked] made again that got the recipe they held, for want of another: of the day [day] where
 * one day was, of the days from `from` to `to` where those were; none where the whole plan was made again.
 */
internal fun sameAgainOf(plan: MealPlan, day: String?, asked: Reroll): List<MealPlace> =
    plan.days
        .filter { d ->
            when {
                day != null -> d.date == day
                asked.from == null && asked.to == null -> false
                else -> (asked.from == null || d.date >= asked.from) && (asked.to == null || d.date <= asked.to)
            }
        }
        .flatMap { d -> d.meals.filter { it.sameAgain }.map { MealPlace(d.date, it.slot) } }
