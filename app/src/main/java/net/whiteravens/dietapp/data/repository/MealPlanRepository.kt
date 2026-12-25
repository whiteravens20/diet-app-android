// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.whiteravens.dietapp.data.local.CacheDao
import net.whiteravens.dietapp.data.local.CachedMealPlan
import net.whiteravens.dietapp.data.local.CachedPlanList
import net.whiteravens.dietapp.data.local.PlansAtHand
import net.whiteravens.dietapp.data.local.readOrDrop
import net.whiteravens.dietapp.data.remote.AddCustomMealRequest
import net.whiteravens.dietapp.data.remote.AiSuggestIngredientRequest
import net.whiteravens.dietapp.data.remote.AiSwapOfferRequest
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.ApplyFavoriteSetRequest
import net.whiteravens.dietapp.data.remote.ApplyMealSwapRequest
import net.whiteravens.dietapp.data.remote.DayOverrideDto
import net.whiteravens.dietapp.data.remote.DietApiService
import net.whiteravens.dietapp.data.remote.EvenWeekRequestDto
import net.whiteravens.dietapp.data.remote.GeneratePlanRequest
import net.whiteravens.dietapp.data.remote.HoldPortionRequest
import net.whiteravens.dietapp.data.remote.LockedSlotDto
import net.whiteravens.dietapp.data.remote.MealPlanDto
import net.whiteravens.dietapp.data.remote.MealPlanPageDto
import net.whiteravens.dietapp.data.remote.ModelApiService
import net.whiteravens.dietapp.data.remote.PutLeftoverRequest
import net.whiteravens.dietapp.data.remote.RebalanceRequest
import net.whiteravens.dietapp.data.remote.RebalanceResultDto
import net.whiteravens.dietapp.data.remote.RegenerateRequest
import net.whiteravens.dietapp.data.remote.RelaxationNeededDto
import net.whiteravens.dietapp.data.remote.RestoreScaleDto
import net.whiteravens.dietapp.data.remote.SetMealEatenRequest
import net.whiteravens.dietapp.data.remote.SetCookApartRequest
import net.whiteravens.dietapp.data.remote.SetSharedMealRequest
import net.whiteravens.dietapp.data.remote.SwapIngredientRequest
import net.whiteravens.dietapp.data.remote.SwapOfferRequest
import net.whiteravens.dietapp.data.remote.TakeDayVariationRequest
import net.whiteravens.dietapp.data.remote.EnteredNutritionDto
import net.whiteravens.dietapp.data.remote.RetargetRequestDto
import net.whiteravens.dietapp.data.remote.TakeMealCountRequest
import net.whiteravens.dietapp.data.remote.ThawAnswerRequestDto
import net.whiteravens.dietapp.data.remote.ThawTakenDto
import net.whiteravens.dietapp.data.remote.UndoChangeRequest
import net.whiteravens.dietapp.data.remote.UndoSwapRequest
import net.whiteravens.dietapp.data.remote.WeighRequest
import net.whiteravens.dietapp.data.remote.apiCall
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.CustomMeal
import net.whiteravens.dietapp.domain.DayAsk
import net.whiteravens.dietapp.domain.DaySettings
import net.whiteravens.dietapp.domain.DaySettingsPreview
import net.whiteravens.dietapp.domain.DayWay
import net.whiteravens.dietapp.domain.DayWays
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.LeftoverOffer
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.MealPlanPage
import net.whiteravens.dietapp.domain.OverviewDay
import net.whiteravens.dietapp.domain.PlanAsk
import net.whiteravens.dietapp.domain.PlanCalendarDay
import net.whiteravens.dietapp.domain.PlanOverview
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.RelaxationNeeded
import net.whiteravens.dietapp.domain.RelaxedMeal
import net.whiteravens.dietapp.domain.Reroll
import net.whiteravens.dietapp.domain.RerollCouldGo
import net.whiteravens.dietapp.domain.RerollKept
import net.whiteravens.dietapp.domain.RerollPreview
import net.whiteravens.dietapp.domain.Share
import net.whiteravens.dietapp.domain.Substitution
import net.whiteravens.dietapp.domain.SubstitutionPreview
import net.whiteravens.dietapp.domain.SuggestedSubstitute
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.domain.SwapOffer
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.domain.UseUpFound
import net.whiteravens.dietapp.domain.UseUpSwap
import net.whiteravens.dietapp.domain.UseUpTake
import net.whiteravens.dietapp.domain.WayMeal
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.whiteravens.dietapp.data.remote.CustomMealOfDto
import net.whiteravens.dietapp.data.remote.DiaryAmountRequest
import net.whiteravens.dietapp.data.remote.KeepFrozenRequest
import net.whiteravens.dietapp.data.remote.KeepLeftRequest
import net.whiteravens.dietapp.di.WorkDispatcher
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.data.remote.KeepDayRequest
import net.whiteravens.dietapp.domain.DayEventUndo
import net.whiteravens.dietapp.domain.DayHistory
import net.whiteravens.dietapp.domain.ScaleChange
import net.whiteravens.dietapp.notify.DiaryReminderShade

/**
 * Offline-first meal-plan access (docs/sync-strategy.md). Reads serve the Room
 * cache immediately, and what was read of it once from memory ([PlansAtHand]);
 * [refreshPlan] re-fetches and re-mirrors. Writes (generate,
 * swap) are backend operations — the response is mirrored into the cache so the
 * next offline read sees it. The raw response JSON is what gets cached, so the
 * cache never diverges from the wire contract. A meal marked eaten or not, a meal
 * of one's own added and a meal taken off its day go through the queue of changes,
 * and wait there for a network where there is none.
 */
@Singleton
class MealPlanRepository @Inject constructor(
    private val api: DietApiService,
    private val model: ModelApiService,
    private val cache: CacheDao,
    private val json: Json,
    private val queue: ChangeQueue,
    /** Where a whole plan is written for the phone, read back and mapped: off the caller's thread. */
    @WorkDispatcher private val work: CoroutineDispatcher,
    private val shade: DiaryReminderShade,
    private val atHand: PlansAtHand,
) {
    private val readying = Mutex()

    /** The first page of a profile's plans as it was last fetched, or null before the first [plans]. */
    suspend fun cachedPlans(profileId: String): MealPlanPage? =
        cache.planList(profileId)?.let { row ->
            withContext(work) {
                readOrDrop({ json.decodeFromString<MealPlanPageDto>(row.json).toDomain(syncedAt = row.syncedAt) }) {
                    cache.deletePlanList(profileId)
                }
            }
        }

    /** The plan [id] as the phone last had it from the server, with nothing to wait for where it is at hand; null before it was ever fetched. */
    suspend fun cachedPlan(id: String): MealPlan? = atHand[id] ?: cache.mealPlan(id)?.let { row -> read(row) }?.let(atHand::orNewer)

    private suspend fun read(row: CachedMealPlan): MealPlan? = withContext(work) {
        readOrDrop({ json.decodeFromString<MealPlanDto>(row.json).toDomain(syncedAt = row.syncedAt) }) {
            cache.deleteMealPlan(row.id)
        }
    }

    /**
     * Has the plan [id] at hand before a screen asks for it: from the copy on the phone, or from the API where the phone has
     * none, or has one named in the language the application spoke before. One plan at a time, as nobody waits for it yet.
     * Throws where the API does not answer; a copy the phone has stays at hand.
     */
    suspend fun makeReady(id: String) {
        readying.withLock {
            val copy = cachedPlan(id)
            if (copy == null || atHand.inAnotherLanguage(copy)) refreshPlan(id)
        }
    }

    /**
     * Fetch one plan from the API and mirror it. A plan the API says is not there is gone, or is not
     * the account's: the copies of it and of its shopping lists go. A change of the plan answered while this was on its
     * way, or an answer asked for after this one, is the newer of the two, and is what stays. It is kept as of when it was
     * asked for: an application that speaks another language since has it named in the one before. Throws when offline.
     */
    suspend fun refreshPlan(id: String): MealPlan {
        val had = atHand[id]
        val asked = System.currentTimeMillis()
        val plan = try {
            apiCall(json) { api.mealPlan(id) }
        } catch (e: ApiException) {
            if (e.code == PLAN_NOT_FOUND) {
                cache.shoppingListsForPlan(id).forEach { cache.deleteShoppingList(it.id) }
                forget(id)
            }
            throw e
        }
        return atHand[id]?.takeIf { it !== had && (it.revision > plan.revision || (it.syncedAt ?: 0L) > asked) } ?: keep(plan, asked)
    }

    /**
     * A page of a profile's plans from the API; the first page is kept for offline use. A profile the
     * API says is not there takes the copy of its list with it. Throws when offline.
     */
    suspend fun plans(profileId: String, page: Int = 1): MealPlanPage {
        val answer = try {
            apiCall(json) { api.mealPlans(profileId, page, PAGE_SIZE) }
        } catch (e: ApiException) {
            if (e.code == PROFILE_NOT_FOUND) cache.deletePlanList(profileId)
            throw e
        }
        if (page == 1) {
            cache.upsertPlanList(CachedPlanList(profileId, json.encodeToString(answer), System.currentTimeMillis()))
        }
        return answer.toDomain()
    }

    /** What the profile's plan of the moment comes to; null for a profile with no plan. */
    suspend fun overview(profileId: String): PlanOverview? = apiCall(json) { api.planOverview(profileId) }.overview?.let {
        PlanOverview(
            planId = it.plan.id,
            startDate = it.plan.startDate,
            durationDays = it.plan.durationDays,
            dietType = it.plan.dietType,
            status = it.plan.status,
            energy = it.energy.planned,
            energyTarget = it.energy.target,
            macros = it.macros.planned.toDomain(),
            macrosTarget = it.macros.target.toDomain(),
            countedCarbs = it.macros.countedCarbs,
            macroKinds = it.macros.kinds?.toDomain(),
            eaten = Share(it.eaten.meals, it.eaten.of),
            onDiet = Share(it.onDiet.meals, it.onDiet.of),
            favourites = Share(it.favourites.meals, it.favourites.of),
            ingredientReuse = it.ingredientReuse,
            shoppingLists = it.shopping.lists,
            shoppingEntries = it.shopping.entries,
            shoppingTicked = it.shopping.ticked,
            days = it.days.map { day -> OverviewDay(day.date, day.calories, day.target, day.skipped) },
        )
    }

    /** The days a profile's plans hold from [from] to [to]: what a calendar of them shows. */
    suspend fun calendar(profileId: String, from: LocalDate, to: LocalDate): List<PlanCalendarDay> =
        apiCall(json) { api.planCalendar(profileId, from.toString(), to.toString()) }.days.map {
            PlanCalendarDay(
                date = LocalDate.parse(it.date),
                planId = it.planId,
                plans = it.plans,
                calories = it.calories,
                target = it.target,
                offTarget = it.offTarget,
                mealsEaten = it.eaten.meals,
                meals = it.eaten.of,
                skipped = it.skipped,
            )
        }

    /**
     * Makes a plan as [ask] asks for it (the engine fills it on the server). A plan that cannot be
     * filled inside its limits is refused with `PLAN_NEEDS_RELAXATION`: [relaxationNeeded] reads it.
     */
    suspend fun generate(ask: PlanAsk): MealPlan {
        val plan = apiCall(json) {
            api.generatePlan(
                GeneratePlanRequest(
                    profileId = ask.profileId,
                    startDate = ask.startDate.toString(),
                    durationDays = ask.durationDays,
                    dietType = ask.dietType,
                    mealCount = ask.mealCount,
                    calorieTargetOverride = ask.calorieTarget,
                    mealPrepFriendly = ask.mealPrepFriendly,
                    respectExclusions = ask.respectExclusions,
                    respectFavorites = ask.respectFavorites,
                    respectInventory = ask.respectInventory,
                    lessWaste = ask.lessWaste,
                    noWaste = ask.noWaste,
                    meatlessBreakfasts = ask.meatlessBreakfasts,
                    sweetBreakfasts = ask.sweetBreakfasts,
                    maxRepeatsPerRecipe = ask.maxRepeatsPerRecipe,
                    allowRelaxations = ask.allowRelaxations.takeIf { it.isNotEmpty() },
                    // A joint plan is made without settings of its days: each person changes their own after.
                    dayOverrides = ask.days.map { it.toDto() }.takeIf { it.isNotEmpty() && ask.withProfileId == null },
                    withProfileId = ask.withProfileId,
                    cookApart = ask.cookApart,
                ),
            )
        }
        return keep(plan)
    }

    /** What stands in the way of a plan, read from a refusal with `PLAN_NEEDS_RELAXATION`; null for any other. */
    fun relaxationNeeded(error: Throwable): RelaxationNeeded? {
        if (error !is ApiException || error.code != "PLAN_NEEDS_RELAXATION") return null
        val details = error.details ?: return null
        val read = try {
            json.decodeFromJsonElement(RelaxationNeededDto.serializer(), details)
        } catch (e: SerializationException) {
            return null
        } catch (e: IllegalArgumentException) {
            return null
        }
        return RelaxationNeeded(read.needs, read.meals.map { RelaxedMeal(LocalDate.parse(it.date), it.slot, it.gaveWay) })
    }

    private fun DayAsk.toDto() = DayOverrideDto(
        date = date.toString(),
        mealCount = mealCount,
        skip = skip.takeIf { it },
        calorieTarget = calorieTarget,
        dayType = dayType,
        cookTimeBudgetMinutes = cookTimeMinutes,
        useUpBy = useUpBy.takeIf { it },
        lockedSlots = locks.map { (meal, recipe) -> LockedSlotDto(meal, recipe) }.takeIf { it.isNotEmpty() },
    )

    /**
     * A recipe for the meal as [ask] asks for one, other than those offered for it already ([seen]),
     * those the pantry covers first where [respectInventory]. Nothing is written.
     */
    suspend fun offerSwap(
        planId: String,
        mealId: String,
        ask: SwapAsk,
        seen: List<String> = emptyList(),
        respectInventory: Boolean = true,
    ): SwapOffer {
        if (ask.strategy == AI_STRATEGY) {
            val preview = apiCall(json) {
                model.aiOfferSwap(
                    AiSwapOfferRequest(planId = planId, plannedMealId = mealId, respectInventory = respectInventory, skip = seen, forAll = ask.forAll),
                )
            }
            return preview.toDomain(planId, mealId, ask, seen + preview.recipe.id)
        }
        val preview = apiCall(json) {
            api.offerSwap(
                SwapOfferRequest(
                    planId = planId,
                    plannedMealId = mealId,
                    strategy = ask.strategy,
                    favoriteRecipeId = ask.favoriteRecipeId,
                    respectInventory = respectInventory,
                    allowOffDiet = ask.allowOffDiet,
                    skip = seen,
                    forAll = ask.forAll,
                ),
            )
        }
        return preview.toDomain(planId, mealId, ask, seen + preview.recipe.id)
    }

    /**
     * Takes [offer]: the meal gets its recipe, and the plan, balanced around it, is kept for offline
     * use. A plan changed since the offer is refused with `PLAN_CHANGED`.
     */
    suspend fun takeSwap(offer: SwapOffer, together: Boolean = false): Rebalanced = kept(
        apiCall(json) {
            api.swapMeal(
                ApplyMealSwapRequest(
                    planId = offer.planId,
                    plannedMealId = offer.mealId,
                    recipeId = offer.recipeId,
                    revision = offer.revision,
                    // What a model picked is held to what the engine's own pick is.
                    strategy = if (offer.ask.strategy == AI_STRATEGY) RANDOM_STRATEGY else offer.ask.strategy,
                    allowOffDiet = offer.ask.allowOffDiet,
                    together = together,
                    pick = offer.pick,
                    forAll = offer.ask.forAll,
                ),
            )
        },
    )

    /** Takes back the last swap of a plan, dish and portions, on the plan as that swap left it at [revision]; the plan is kept for offline use. */
    suspend fun undoSwap(planId: String, revision: Int): Rebalanced = kept(
        apiCall(json) { api.undoSwap(UndoSwapRequest(planId, revision)) },
    )

    /** Whether another plan of the profile holds any of the days from [from] to [to]. */
    suspend fun holdsDays(profileId: String, from: String, to: String): Boolean =
        apiCall(json) { api.mealPlans(profileId, page = 1, pageSize = 1, from = from, to = to) }.total > 0

    /**
     * Makes a plan, a part of it or one of its days again, as [reroll] asks; the plan is kept for
     * offline use. Refused with `PLAN_NEEDS_RELAXATION` where a limit stands in the way,
     * `LOCKED_RECIPE_INELIGIBLE` where a lock may no longer hold, and `NOTHING_TO_REGENERATE` where
     * every day asked for has passed.
     */
    suspend fun reroll(planId: String, reroll: Reroll): MealPlan {
        val body = reroll.toRequest()
        val plan = apiCall(json) {
            if (reroll.dayId != null) api.regenerateDay(planId, reroll.dayId, body) else api.regeneratePlan(planId, body)
        }
        return keep(plan)
    }

    /** What [reroll] would do to the plan as it stands, as the API reads it. Nothing is drawn or written. */
    suspend fun previewReroll(planId: String, reroll: Reroll): RerollPreview {
        val body = reroll.toRequest()
        val answer = apiCall(json) {
            if (reroll.dayId != null) api.previewRegenerateDay(planId, reroll.dayId, body) else api.previewRegeneratePlan(planId, body)
        }
        return RerollPreview(
            days = answer.days,
            replaced = answer.replaced,
            kept = answer.kept.let { RerollKept(it.outside, it.past, it.skipped, it.eaten, it.custom, it.locked, it.leftover) },
            couldGo = answer.couldGo.let { RerollCouldGo(it.past, it.eaten, it.custom) },
            fromToday = answer.fromToday,
            cooking = answer.cooking?.toDomain(),
        )
    }

    /** Other ways to fill a day of a plan, put in order by a model where [weigh]. Nothing is written. */
    suspend fun dayWays(planId: String, dayId: String, weigh: Boolean = false): DayWays {
        val answer = apiCall(json) { model.dayVariations(planId, dayId, WeighRequest(weigh)) }
        return DayWays(
            calorieTarget = answer.calorieTarget,
            now = answer.current.dayNutrition.toDomain(),
            nowWasted = answer.current.packs.wasted,
            ways = answer.variations.map { way ->
                DayWay(
                    meals = way.meals.map { WayMeal(it.mealType, it.title, it.nutrition.calories, it.stays) },
                    nutrition = way.dayNutrition.toDomain(),
                    wasted = way.packs.wasted,
                    reason = way.reason,
                    offer = way.offer,
                    countedCarbs = way.countedCarbs,
                )
            },
            weighed = answer.aiMeta != null && answer.aiMeta.fallbackReason == null,
            fallbackReason = answer.aiMeta?.fallbackReason,
            diary = answer.diary?.toDomain(),
            cooking = answer.cooking?.toDomain(),
        )
    }

    /** Takes one of the ways a day was offered; the plan is kept for offline use. A plan changed since the offer is refused with `PLAN_CHANGED`. */
    suspend fun takeDayWay(planId: String, dayId: String, offer: String, together: Boolean = false): MealPlan {
        val plan = apiCall(json) { api.takeDayVariation(planId, dayId, TakeDayVariationRequest(offer, together)) }
        return keep(plan)
    }

    /**
     * Puts the recipes of the favourite set [setId] on the days [dates] (yyyy-MM-dd) of a plan, each in
     * the place of the day's meal of its kind, the rest of the day as it was; the plan is kept for
     * offline use. Refused with `MEAL_EATEN` where a meal it would take the place of was eaten, and
     * with `FAVORITE_SET_NOT_ELIGIBLE` or `FAVORITE_SET_ALLERGEN_CONFLICT` where the profile now rules
     * out one of its recipes.
     */
    suspend fun applySet(setId: String, planId: String, dates: List<String>, together: Boolean = false): MealPlan {
        val plan = apiCall(json) { api.applyFavoriteSet(setId, ApplyFavoriteSetRequest(planId, dates, together)) }
        return keep(plan)
    }

    /** Swaps that would use up what the plan opens, put in order by a model where [weigh]. Nothing is written. */
    suspend fun useUp(planId: String, weigh: Boolean = false): UseUpFound {
        val answer = apiCall(json) { model.useUp(planId, WeighRequest(weigh)) }
        return UseUpFound(
            revision = answer.revision,
            swaps = answer.suggestions.map { suggestion ->
                UseUpSwap(
                    mealId = suggestion.plannedMealId,
                    date = suggestion.date,
                    slot = suggestion.mealType,
                    fromTitle = suggestion.from.title,
                    toId = suggestion.to.id,
                    toTitle = suggestion.to.title,
                    takes = suggestion.takes.map { UseUpTake(it.name, it.unit, it.amount, it.left, it.packs) },
                    before = suggestion.before.toDomain(),
                    after = suggestion.after.toDomain(),
                    cooking = suggestion.cooking?.toDomain(),
                    reason = suggestion.reason,
                    pick = suggestion.pick,
                )
            },
            weighed = answer.aiMeta != null && answer.aiMeta.fallbackReason == null,
            fallbackReason = answer.aiMeta?.fallbackReason,
        )
    }

    /** Takes a swap that uses up what the plan opens, as any swap is taken, on the plan as it was when it was found. */
    suspend fun takeUseUp(planId: String, revision: Int, swap: UseUpSwap): Rebalanced = kept(
        apiCall(json) {
            api.swapMeal(
                ApplyMealSwapRequest(
                    planId = planId,
                    plannedMealId = swap.mealId,
                    recipeId = swap.toId,
                    revision = revision,
                    strategy = RANDOM_STRATEGY,
                    // A dish cooked for two meals changes on both, as any swap offered with no word against it.
                    together = true,
                    pick = swap.pick,
                ),
            )
        },
    )

    /**
     * Marks a meal eaten or not; its day is balanced again around it. Without a network, or behind
     * changes waiting, the mark is kept to be sent in its turn.
     */
    suspend fun setEaten(planId: String, mealId: String, eaten: Boolean, also: QueuedChange.OtherMeal? = null): Submitted<Rebalanced> {
        val queued = QueuedChange.Eaten(planId, mealId, eaten, also)
        return queue.submit(queued) { send(queued) }
    }

    /**
     * Sends a meal's eaten mark, for both people where it carries the other's meal; the plan as the server then has it is
     * kept and given back. A meal eaten writes its day: the phone's reminder to write that day down goes.
     */
    suspend fun send(change: QueuedChange.Eaten): Rebalanced =
        kept(apiCall(json) { api.setMealEaten(change.planId, change.mealId, SetMealEatenRequest(change.eaten, forAll = change.also != null)) })
            .also { answer ->
                if (!change.eaten) return@also
                val day = answer.plan.days.firstOrNull { day -> day.meals.any { it.id == change.mealId } } ?: return@also
                shade.takeDown(answer.plan.profileId, LocalDate.parse(day.date))
            }

    /**
     * Adds a meal of the user's own to the day of [date] (yyyy-MM-dd); the day is balanced around it.
     * Without a network, or behind changes waiting, it is kept to be sent in its turn, with a key that
     * has the server add it once however often it is sent.
     */
    suspend fun addCustomMeal(planId: String, date: String, meal: CustomMeal, replaces: String? = null): Submitted<Rebalanced> {
        val queued = QueuedChange.OwnMealAdded(
            planId = planId,
            date = date,
            name = meal.name.trim(),
            slot = meal.slot,
            calories = meal.calories,
            protein = meal.protein,
            fat = meal.fat,
            carbs = meal.carbs,
            servings = meal.servings,
            replaces = replaces,
            key = UUID.randomUUID().toString(),
        )
        return queue.submit(queued) { send(queued) }
    }

    /**
     * Adds to the day of [date] (yyyy-MM-dd), at [slot], a meal of one's own [of] a recipe, an ingredient or a product,
     * whose name and figures the server works out as it does an entry of the diary's; the day is balanced around it.
     * It needs the network, as looking for what it is of does; the plan as the server then has it is kept and given back.
     */
    suspend fun addMealOf(planId: String, date: String, slot: String, of: NewDiaryEntry, replaces: String? = null): Rebalanced = kept(
        apiCall(json) {
            api.addCustomMeal(
                planId,
                date,
                UUID.randomUUID().toString(),
                AddCustomMealRequest(mealType = slot, replaces = replaces, of = of.toOf()),
            )
        },
    )

    /** Sends a meal of one's own; the plan as the server then has it is kept and given back. */
    suspend fun send(change: QueuedChange.OwnMealAdded): Rebalanced = kept(
        apiCall(json) {
            api.addCustomMeal(
                change.planId,
                change.date,
                change.key,
                AddCustomMealRequest(
                    name = change.name,
                    mealType = change.slot,
                    nutrition = EnteredNutritionDto(change.calories, change.protein, change.fat, change.carbs),
                    servings = change.servings,
                    replaces = change.replaces,
                ),
            )
        },
    )

    /**
     * Takes a meal off its day, whichever it is; the day is balanced again without it. Without a
     * network, or behind changes waiting, it is kept to be sent in its turn.
     */
    suspend fun removeMeal(planId: String, mealId: String, also: QueuedChange.OtherMeal? = null): Submitted<Rebalanced> {
        val queued = QueuedChange.MealRemoved(planId, mealId, also)
        return queue.submit(queued) { send(queued) }
    }

    /** Sends a meal's taking off its day, off both days where it carries the other's meal; the plan as the server then has it is kept and given back. */
    suspend fun send(change: QueuedChange.MealRemoved): Rebalanced =
        kept(apiCall(json) { api.removeMeal(change.planId, change.mealId, forAll = true.takeIf { change.also != null }) })

    /** Where what is left of a meal can go, and the meals of the next day it may replace. It needs the network. */
    suspend fun leftoverOffer(planId: String, mealId: String, fromPot: Boolean = false): LeftoverOffer =
        apiCall(json) { api.leftoverOffer(planId, mealId, fromPot = true.takeIf { fromPot }) }.toDomain()

    /**
     * Puts what is left of a meal, the part [left] of its portion, in the place of the meal of the next day
     * at [slot]; [theirLeft] where the other person's leftover goes too. It needs the network; the plan as
     * the server then has it is kept and given back.
     */
    suspend fun putLeftover(
        planId: String,
        mealId: String,
        slot: String,
        left: Double,
        theirLeft: Double? = null,
        fromPot: Boolean = false,
    ): Rebalanced =
        kept(
            apiCall(json) {
                api.putLeftover(
                    planId,
                    mealId,
                    PutLeftoverRequest(
                        mealType = slot,
                        left = left,
                        forAll = true.takeIf { theirLeft != null },
                        theirLeft = theirLeft,
                        fromPot = true.takeIf { fromPot },
                    ),
                )
            },
        )

    /** Undoes a leftover not eaten, [forAll] the other person's made with it as well. It needs the network. */
    suspend fun undoLeftover(planId: String, mealId: String, forAll: Boolean = false): Rebalanced =
        kept(apiCall(json) { api.undoLeftover(planId, mealId, forAll = true.takeIf { forAll }) })

    /**
     * Says how the dishes both people of the joint plan [planId] eat are cooked, [apart] or in one pot: from today, the
     * meals neither ate, and the plan's own setting; with [date], that day alone. It needs the network.
     */
    suspend fun setCookApart(planId: String, apart: Boolean, date: String? = null): MealPlan {
        val plan = apiCall(json) { api.setCookApart(planId, SetCookApartRequest(apart, date)) }
        return keep(plan)
    }

    /**
     * Says how a shared meal is cooked, in both plans: each portion [apart], or in one pot. It needs
     * the network; the plan as the server then has it is kept and given back.
     */
    suspend fun setApart(planId: String, sharedMealId: String, apart: Boolean): MealPlan {
        val plan = apiCall(json) { api.setSharedMeal(planId, sharedMealId, SetSharedMealRequest(apart)) }
        return keep(plan)
    }

    /**
     * Spreads what the days from [from] (yyyy-MM-dd; today where it is left out) are off their targets
     * by over the remaining days of the plan, each inside its own window; the meals of a day before
     * today stay as they are.
     */
    suspend fun rebalanceRest(planId: String, from: String? = null): Rebalanced =
        kept(apiCall(json) { api.rebalancePlan(planId, RebalanceRequest(scope = "plan", date = from)) })

    /**
     * Gives the meals from recipes not eaten yet of the day of [date] (yyyy-MM-dd) other portions, so
     * that the day comes as close to its target as it can, what the diary holds for it counted as eaten.
     */
    suspend fun resizeDay(planId: String, date: String): Rebalanced =
        kept(apiCall(json) { api.rebalancePlan(planId, RebalanceRequest(scope = "day", date = date)) })

    /** What changing the settings of a day of a plan to [settings] would do. Nothing is written. */
    suspend fun previewDaySettings(planId: String, dayId: String, settings: DaySettings): DaySettingsPreview =
        apiCall(json) { api.previewDaySettings(planId, dayId, settings.toDto()) }.toDomain()

    /**
     * Changes the settings of a day, on the plan at the preview's [revision]; the plan is kept for
     * offline use. A plan changed since is refused with `PLAN_CHANGED`, a day before today with
     * `DAY_IN_THE_PAST`, and a day that cannot be filled inside the plan's limits with
     * `PLAN_NEEDS_RELAXATION`, which [allowRelaxations] answers. With [spreadShort], what the day falls short of goes to
     * the next days of the plan.
     */
    suspend fun applyDaySettings(
        planId: String,
        dayId: String,
        settings: DaySettings,
        revision: Int,
        allowRelaxations: List<String>? = null,
        together: Boolean = false,
        evenWeek: Boolean = false,
        spreadShort: Boolean = false,
    ): MealPlan {
        val plan = apiCall(json) { api.applyDaySettings(planId, dayId, settings.toDto(revision, allowRelaxations, together, evenWeek, spreadShort)) }
        return keep(plan)
    }

    /**
     * Evens out the week of a plan that [date] is in, on the plan at [revision]: its days from today on get
     * the targets that bring its average back to the plan's target. The plan is kept for offline use; a
     * plan changed since is refused with `PLAN_CHANGED`.
     */
    suspend fun evenWeek(planId: String, date: String, revision: Int): MealPlan {
        val plan = apiCall(json) { api.evenWeek(planId, EvenWeekRequestDto(date, revision)) }
        return keep(plan)
    }

    /**
     * Takes the profile's target into the running plan [planId] from today, on the plan at [revision]:
     * the plan as it then is, kept for offline use. A plan changed since is refused with `PLAN_CHANGED`.
     */
    suspend fun retarget(planId: String, revision: Int): MealPlan {
        val plan = apiCall(json) { api.retarget(planId, RetargetRequestDto(revision)) }
        return keep(plan)
    }

    /**
     * Takes the profile's number of meals a day into the running plan [planId] from today, on the plan at [revision]: the
     * dishes stay, the times of day it moves are added or taken away. The plan as it then is, kept for offline use; a
     * plan changed since is refused with `PLAN_CHANGED`.
     */
    suspend fun takeMealCount(planId: String, revision: Int): MealPlan {
        val plan = apiCall(json) { api.takeMealCount(planId, TakeMealCountRequest(revision)) }
        return keep(plan)
    }

    /**
     * "Dodaj do spiżarni" of the rest [planId] freezes of [ingredientId] on [date]: what the plan leaves of it goes into
     * the profile's pantry as frozen, once; asked again, the plan comes back as it is.
     */
    suspend fun keepFrozen(planId: String, ingredientId: String, date: String): MealPlan {
        val plan = apiCall(json) { api.keepFrozen(planId, KeepFrozenRequest(ingredientId, date)) }
        return keep(plan)
    }

    /**
     * What [date] of the profile [profileId] takes out of the freezer, answered: the packages [taken] taken out ("Wyjęte",
     * "Wybierz paczki"), each with its food, or nothing where it is null ("Nic nie wyjmuję"). It needs the network.
     */
    suspend fun answerThaw(profileId: String, date: String, taken: List<Pair<ThawFood, ThawParcel>>?) {
        val body = if (taken == null) {
            ThawAnswerRequestDto("none", date)
        } else {
            ThawAnswerRequestDto(
                "taken",
                date,
                taken.map { (food, one) -> ThawTakenDto(food.planId, food.ingredientId, one.parcel, one.profileId, one.amount) },
            )
        }
        apiCall(json) { api.answerThaw(profileId, body) }
    }

    /** "Cofnij": the answer of [date] taken back, before the day. It needs the network. */
    suspend fun undoThaw(profileId: String, date: String) {
        apiCall(json) { api.undoThaw(profileId, date) }
    }

    /** "Dodaj do spiżarni" of what the pack of [ingredientId] opened on [date] leaves: into the pantry as fresh food, once. */
    suspend fun keepLeft(planId: String, ingredientId: String, date: String): MealPlan {
        val plan = apiCall(json) { api.keepLeft(planId, KeepLeftRequest(ingredientId, date)) }
        return keep(plan)
    }

    /** A day of a plan and its changes ("Historia dnia"). It needs the network. */
    suspend fun dayHistory(planId: String, dayId: String): DayHistory =
        apiCall(json) { api.dayHistory(planId, dayId) }.toDomain()

    /** "Zostaw porcje jak są": every portion of the day a sizing could move is held, from the plan at [revision]. It needs the network. */
    suspend fun keepDay(planId: String, dayId: String, revision: Int): DayHistory =
        apiCall(json) { api.keepDay(planId, dayId, KeepDayRequest(revision)) }.toDomain()

    /**
     * "Zablokuj porcję" ([held]) or "Odblokuj porcję" of a meal: a held portion no sizing of its day moves; taking the
     * hold off sizes the day again. It needs the network; the plan is kept for offline use.
     */
    suspend fun holdPortion(planId: String, mealId: String, held: Boolean): Rebalanced =
        kept(apiCall(json) { api.holdPortion(planId, mealId, HoldPortionRequest(held)) })

    /** "Odblokuj porcje dnia": every hold of the day comes off, and the day is sized again. It needs the network. */
    suspend fun releaseDay(planId: String, dayId: String): Rebalanced =
        kept(apiCall(json) { api.releaseDay(planId, dayId) })

    /**
     * "Cofnij zmianę": the change of [eventId] taken back whole, the day as it was before it, while its days stand as it
     * left them; refused with `CHANGE_NOT_UNDOABLE` otherwise. It needs the network; the plan is kept for offline use.
     */
    suspend fun undoChange(planId: String, dayId: String, eventId: String): Rebalanced =
        kept(apiCall(json) { api.undoChange(planId, dayId, UndoChangeRequest(eventId)) })

    /** Puts back the portions a day's history offers to take its last change back with ([DayEventUndo.restore]). */
    suspend fun restorePortions(planId: String, restore: List<ScaleChange>): Rebalanced = kept(
        apiCall(json) {
            api.rebalancePlan(planId, RebalanceRequest(scope = "day", restore = restore.map { RestoreScaleDto(it.mealId, it.before) }))
        },
    )

    /** Puts the meals [rebalance] scaled back as they were. */
    suspend fun undo(planId: String, rebalance: Rebalance): Rebalanced = kept(
        apiCall(json) {
            api.rebalancePlan(planId, RebalanceRequest(scope = "day", restore = rebalance.changes.map { RestoreScaleDto(it.mealId, it.before) }))
        },
    )

    /** Deletes a plan; the copies on the phone of it, of its shopping lists and of its profile's list go with it. */
    suspend fun delete(plan: MealPlan) {
        apiCall(json) { api.deletePlan(plan.id) }
        cache.shoppingListsForPlan(plan.id).forEach { cache.deleteShoppingList(it.id) }
        forget(plan.id)
        cache.deletePlanList(plan.profileId)
    }

    /** The plan [id] is gone: so is what the phone has of it. */
    private suspend fun forget(id: String) {
        cache.deleteMealPlan(id)
        atHand.forget(id)
    }

    /** The ingredients the catalogue's own rules name in the place of those of a meal, by the ingredient they would replace. */
    suspend fun substitutes(planId: String, mealId: String): Map<String, IngredientChoice> =
        apiCall(json) { api.substitutes(planId, mealId) }.associate { it.fromIngredientId to IngredientChoice(it.to.id, it.to.name, it.to.category) }

    /** What [substitution] would do to its meal. Nothing is written. */
    suspend fun previewSubstitution(substitution: Substitution): SubstitutionPreview =
        apiCall(json) { api.previewSubstitution(substitution.toRequest()) }.toDomain()

    /**
     * Makes [substitution]: the meal gets a recipe of its own with the substitute in it, and the plan,
     * balanced around it, is kept for offline use. Where a model was asked to reword the text and the
     * engine's plain replacement stands instead, the answer says why.
     */
    suspend fun substitute(substitution: Substitution): Rebalanced {
        val result = apiCall(json) { model.substitute(substitution.toRequest()) }
        val plan = keep(result.plan)
        return withContext(work) {
            Rebalanced(
                plan,
                result.rebalance?.toDomain(),
                result.aiMeta?.fallbackReason,
                worded = result.aiMeta != null && result.aiMeta.fallbackReason == null,
                effects = result.effects?.toDomain(),
                undo = result.undo?.toDomain(),
            )
        }
    }

    /** An ingredient a model picked for the line of [fromIngredientId], with the note of its pick, or why the engine picked. */
    suspend fun suggestSubstitute(planId: String, mealId: String, fromIngredientId: String): SuggestedSubstitute {
        val answer = apiCall(json) { model.suggestSubstitute(AiSuggestIngredientRequest(planId, mealId, fromIngredientId)) }
        return SuggestedSubstitute(
            ingredient = IngredientChoice(answer.toIngredient.id, answer.toIngredient.name, answer.toIngredient.category),
            pick = answer.pick,
            reason = answer.aiMeta.reason.takeIf { answer.pick != null },
            fallbackReason = answer.aiMeta.fallbackReason,
        )
    }

    private fun Substitution.toRequest() = SwapIngredientRequest(
        planId = planId,
        plannedMealId = mealId,
        fromIngredientId = fromIngredientId,
        toIngredientId = toIngredientId,
        rewriteWithAi = rewriteWithAi,
        acceptChange = acceptChange,
        together = together,
        pick = pick,
    )

    /** A plan as a change left it, kept for offline use, with what the change rebalanced and did to the lists and the freezer. */
    private suspend fun kept(result: RebalanceResultDto): Rebalanced {
        val plan = keep(result.plan)
        return withContext(work) {
            Rebalanced(
                plan,
                result.rebalance?.toDomain(),
                fallbackReason = null,
                effects = result.effects?.toDomain(),
                undo = result.undo?.toDomain(),
            )
        }
    }

    /**
     * Keeps [plan] for offline use, and at hand, as it was [at], and gives it back as the app shows it, with what the change
     * it answers did to the lists and the freezer and its undo; what is kept says nothing of a change.
     */
    private suspend fun keep(plan: MealPlanDto, at: Long = System.currentTimeMillis()): MealPlan {
        val (written, shown) = withContext(work) { json.encodeToString(plan.copy(effects = null, undo = null)) to plan.toDomain() }
        cache.upsertMealPlan(CachedMealPlan(id = plan.id, profileId = plan.profileId, json = written, syncedAt = at))
        atHand.take(shown.copy(syncedAt = at, effects = null, undo = null))
        return shown
    }

    private companion object {
        /** The API's own page, as many plans as the web application lists at a time. */
        const val PAGE_SIZE = 20

        /** A model asked which of the recipes the engine puts first to take. */
        const val AI_STRATEGY = "ai"

        /** Any recipe of the plan's diet that fits the meal. */
        const val RANDOM_STRATEGY = "random"

        /** The plan asked for is not there, or is not the account's. */
        const val PLAN_NOT_FOUND = "PLAN_NOT_FOUND"

        /** The profile asked for is not there, or is not the account's. */
        const val PROFILE_NOT_FOUND = "PROFILE_NOT_FOUND"
    }
}

/** The request a re-roll, and what it would do, are asked with. */
private fun Reroll.toRequest() = RegenerateRequest(
    from = from,
    to = to,
    includePast = includePast,
    replaceEaten = replaceEaten,
    replaceCustom = replaceCustom,
    dropIneligibleLocks = dropIneligibleLocks,
    allowRelaxations = allowRelaxations,
    together = together,
    lessWaste = lessWaste,
    noWaste = noWaste,
    forAll = forAll,
)

/** What a meal of one's own is of, as the API takes it: what an entry of the diary would be of. */
private fun NewDiaryEntry.toOf(): CustomMealOfDto = when (this) {
    is NewDiaryEntry.OfRecipe -> CustomMealOfDto("recipe", recipeId = recipeId, servings = servings)
    is NewDiaryEntry.OfIngredient -> CustomMealOfDto("ingredient", ingredientId = ingredientId, amount = DiaryAmountRequest(quantity, unit))
    is NewDiaryEntry.OfProduct -> CustomMealOfDto("product", productId = productId, quantity = quantity)
    is NewDiaryEntry.OwnMeal -> error("A meal typed by its figures is added as one of one's own, not of something")
}
