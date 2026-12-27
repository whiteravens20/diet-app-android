// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.whiteravens.dietapp.data.local.CachedDiaryDay
import net.whiteravens.dietapp.data.local.KeptReadsDao
import net.whiteravens.dietapp.data.local.readOrDrop
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.remote.CopyDiaryDayRequest
import net.whiteravens.dietapp.data.remote.CreateDiaryEntryRequest
import net.whiteravens.dietapp.data.remote.DiaryAmountRequest
import net.whiteravens.dietapp.data.remote.DiaryDayDto
import net.whiteravens.dietapp.data.remote.DiaryExportDto
import net.whiteravens.dietapp.data.remote.DiaryDaySettingRequest
import net.whiteravens.dietapp.data.remote.DiaryEntryDto
import net.whiteravens.dietapp.data.remote.DiaryMealNutritionChangeDto
import net.whiteravens.dietapp.data.remote.DiaryMealNutritionDto
import net.whiteravens.dietapp.data.remote.DiaryRecentItemDto
import net.whiteravens.dietapp.data.remote.DietApiService
import net.whiteravens.dietapp.data.remote.IngredientDto
import net.whiteravens.dietapp.data.remote.ProductDto
import net.whiteravens.dietapp.data.remote.RebalanceResultDto
import net.whiteravens.dietapp.data.remote.UpdateDiaryEntryRequest
import net.whiteravens.dietapp.data.remote.ExpenditureDto
import net.whiteravens.dietapp.data.remote.ExpenditureRequest
import net.whiteravens.dietapp.data.remote.WeekSummaryDto
import net.whiteravens.dietapp.data.remote.apiCall
import net.whiteravens.dietapp.data.sync.ChangeQueue
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.DayMeal
import net.whiteravens.dietapp.domain.DaySetting
import net.whiteravens.dietapp.domain.DiaryAmount
import net.whiteravens.dietapp.domain.DiaryCopied
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.DiaryDayPlan
import net.whiteravens.dietapp.domain.DiaryEntry
import net.whiteravens.dietapp.domain.DiaryIngredient
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.DiaryTopping
import net.whiteravens.dietapp.domain.DiaryWritten
import net.whiteravens.dietapp.domain.EatenAlcohol
import net.whiteravens.dietapp.domain.EatenBefore
import net.whiteravens.dietapp.domain.EatenOftenAndLately
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.Expenditure
import net.whiteravens.dietapp.domain.WeekSummary
import net.whiteravens.dietapp.domain.WeekWater
import net.whiteravens.dietapp.domain.WeightTrend
import net.whiteravens.dietapp.domain.Product
import net.whiteravens.dietapp.domain.Rebalanced
import net.whiteravens.dietapp.domain.ProductSource
import java.time.Duration
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import net.whiteravens.dietapp.di.WorkDispatcher
import net.whiteravens.dietapp.notify.DiaryReminderShade

/**
 * A profile's diary: a day read, and kept on the phone for a while so that it is there without a
 * network; an entry written, changed or taken out, each through the queue of changes, where it waits
 * for a network where there is none. An entry is sent with a key that has the server write it once
 * however often it is sent. A day copied asks the server, as what it brings is the server's to say.
 */
@Singleton
class DiaryRepository @Inject constructor(
    private val api: DietApiService,
    private val kept: KeptReadsDao,
    private val json: Json,
    private val queue: ChangeQueue,
    /** Where a whole day is written for the phone, read back and mapped: off the caller's thread. */
    @WorkDispatcher private val work: CoroutineDispatcher,
    private val shade: DiaryReminderShade,
) {
    /** What [profileId]'s diary and weights say it really uses, and the correction proposed or kept. */
    suspend fun expenditure(profileId: String): Expenditure = apiCall(json) { api.expenditure(profileId) }.toDomain()

    /** Takes the correction proposed for [profileId]. */
    suspend fun acceptExpenditure(profileId: String): Expenditure =
        apiCall(json) { api.acceptExpenditure(ExpenditureRequest(profileId)) }.toDomain()

    /** Puts [profileId]'s proposal off for two weeks. */
    suspend fun putOffExpenditure(profileId: String): Expenditure =
        apiCall(json) { api.putOffExpenditure(ExpenditureRequest(profileId)) }.toDomain()

    /** Takes [profileId]'s kept correction away. */
    suspend fun dropExpenditure(profileId: String): Expenditure =
        apiCall(json) { api.dropExpenditure(ExpenditureRequest(profileId)) }.toDomain()

    /** [profileId]'s week in sum: the seven days that end with [to]. */
    suspend fun week(profileId: String, to: LocalDate): WeekSummary =
        apiCall(json) { api.weekSummary(profileId, to.toString()) }.toDomain()

    /** The diary of a profile from [from] to [to] as its two files take it: its days and everything eaten on them. */
    suspend fun export(profileId: String, from: LocalDate, to: LocalDate): DiaryExportDto =
        apiCall(json) { api.diaryExport(profileId, from.toString(), to.toString()) }

    /** The day as it was last read on this phone; null where it was not, or not for a while. */
    suspend fun keptDay(profileId: String, date: LocalDate): DiaryDay? = kept.diaryDay(profileId, date.toString())?.let { row ->
        withContext(work) {
            readOrDrop({ json.decodeFromString<DiaryDayDto>(row.json).toDomain(syncedAt = row.syncedAt) }) {
                kept.deleteDiaryDay(profileId, date.toString())
            }
        }
    }

    /**
     * The day from the API, kept on the phone. A profile the API says is not there takes what is kept
     * of its diary with it. Throws when offline.
     */
    suspend fun day(profileId: String, date: LocalDate): DiaryDay {
        val read = try {
            apiCall(json) { api.diaryDay(profileId, date.toString()) }
        } catch (e: ApiException) {
            if (e.code == PROFILE_NOT_FOUND) kept.deleteDiaryOf(profileId)
            throw e
        }
        keep(read)
        return read.toDomain()
    }

    /** The catalogue's ingredients whose name holds [search], in the app's language, as an entry takes them. */
    suspend fun ingredients(search: String): List<DiaryIngredient> = apiCall(json) { api.ingredients(search = search) }.map { it.toDiary() }

    /** The ingredient of [id], as an entry takes it: what a window kept of it is read again by. */
    suspend fun ingredient(id: String): DiaryIngredient = apiCall(json) { api.ingredients(ids = id) }.single().toDiary()

    /** The product of a barcode, in the form Open Food Facts keeps it: from the instance, which asks for what it does not hold. */
    suspend fun product(code: String): Product = apiCall(json) { api.productByCode(code) }.toDomain()

    /**
     * What the add window of the meal [slot] of [profileId]'s diary offers before anything is chosen: what was eaten often
     * there, then lately. An item this version cannot read is left out.
     */
    suspend fun eatenBefore(profileId: String, slot: String): EatenOftenAndLately =
        apiCall(json) { api.diaryRecent(profileId, slot) }.let { answer ->
            EatenOftenAndLately(answer.frequent.mapNotNull { it.toDomain() }, answer.recent.mapNotNull { it.toDomain() })
        }

    private fun DiaryRecentItemDto.toDomain(): EatenBefore? = when (kind) {
        "recipe" -> recipe?.let { r -> servings?.let { EatenBefore.OfRecipe(r.toDomain(), it, calories) } }
        "ingredient" -> ingredient?.let { i -> amount?.let { EatenBefore.OfIngredient(i.toDiary(), it.quantity, it.unit, calories) } }
        "product" -> product?.let { p -> quantity?.let { EatenBefore.OfProduct(p.toDomain(), it, calories) } }
        "meal" -> name?.let { n ->
            nutrition?.let { figures ->
                EatenBefore.OwnMeal(n, servings ?: 1.0, figures.calories, figures.protein, figures.fat, figures.carbs, calories)
            }
        }
        else -> null
    }

    /** The products the instance holds that have the words of [search] in their name or brand, and can go into a diary. */
    suspend fun products(search: String): List<Product> = apiCall(json) { api.searchProducts(search) }.items.map { it.toDomain() }

    /**
     * Writes [entry] for the day of [date] of [profileId]'s diary: the entry as the API keeps it, with what it did to
     * the plan's day, or kept to be sent in its turn. The phone's reminder to write that day down goes, sent or kept.
     */
    suspend fun add(profileId: String, date: LocalDate, entry: NewDiaryEntry): Submitted<DiaryWritten> {
        val queued = entry.toChange(profileId, date.toString())
        return queue.submit(queued) { send(queued) }.also { shade.takeDown(profileId, date) }
    }

    /** Sends an entry written; answers it as the API keeps it, with what it did to the plan's day. */
    suspend fun send(change: QueuedChange.DiaryAdded): DiaryWritten =
        apiCall(json) { api.addDiaryEntry(change.key, change.toRequest()) }.written()

    /** Changes the entry [id] of [profileId]'s diary: the entry as the API keeps it now, or kept to be sent in its turn. */
    suspend fun change(
        profileId: String,
        id: String,
        slot: String?,
        servings: Double?,
        quantity: Double?,
        name: String? = null,
        nutrition: DiaryMealNutritionChangeDto? = null,
    ): Submitted<DiaryWritten> {
        val queued = QueuedChange.DiaryChanged(profileId, id, slot, servings, quantity, name, nutrition)
        return queue.submit(queued) { send(queued) }
    }

    /** Sends an entry's change; answers it as the API keeps it now, with what it did to the plan's day. */
    suspend fun send(change: QueuedChange.DiaryChanged): DiaryWritten =
        apiCall(json) {
            api.changeDiaryEntry(
                change.id,
                UpdateDiaryEntryRequest(change.slot, change.servings, change.quantity, name = change.name, nutrition = change.nutrition),
            )
        }.written()

    /**
     * Moves the entry [id] of a product to [productId], a product of the reader's own, as when they
     * correct what the base says: its figures are that label's, for the same amount or [quantity]. It
     * needs a network, as writing that product did.
     */
    suspend fun toOwnProduct(id: String, productId: String, slot: String?, quantity: Double?): DiaryWritten =
        apiCall(json) {
            api.changeDiaryEntry(id, UpdateDiaryEntryRequest(mealType = slot, quantity = quantity, productId = productId))
        }.written()

    /** Takes the entry [id] out of [profileId]'s diary, or keeps that to be sent in its turn. */
    suspend fun remove(profileId: String, id: String): Submitted<Unit> {
        val queued = QueuedChange.DiaryRemoved(profileId, id)
        return queue.submit(queued) { send(queued) }
    }

    /** Sends an entry's taking out. */
    suspend fun send(change: QueuedChange.DiaryRemoved) = apiCall(json) { api.removeDiaryEntry(change.id) }

    /**
     * Copies what was eaten on the day [from] into the day [to] of [profileId]'s diary: its entries,
     * and the meals its plan marked as eaten. A key goes with it, so that an answer lost on the way
     * does not have it copied twice.
     */
    suspend fun copy(profileId: String, from: LocalDate, to: LocalDate): DiaryCopied {
        val answer = apiCall(json) { api.copyDiaryDay(UUID.randomUUID().toString(), CopyDiaryDayRequest(profileId, from.toString(), to.toString())) }
        keep(answer.day)
        // Entries copied write the day: the phone's reminder to write it down goes.
        if (answer.copied > 0) shade.takeDown(profileId, to)
        return DiaryCopied(answer.copied, answer.day.toDomain(), answer.planChange?.toRebalanced())
    }

    /**
     * Gives a day no plan holds a kind or a calorie target of its own ("Ustawienia dnia"), one of the two, or with
     * neither the kind of its weekday in the profile's week again: the day as it then stands, kept.
     */
    suspend fun setDay(profileId: String, date: LocalDate, setting: DaySetting?): DiaryDay {
        val day = apiCall(json) {
            if (setting == null) api.clearDiaryDay(profileId, date.toString())
            else api.setDiaryDay(DiaryDaySettingRequest(profileId, date.toString(), setting.dayType, setting.calorieTarget))
        }
        keep(day)
        return day.toDomain()
    }

    /** Keeps the day read, and forgets those read long enough ago. */
    private suspend fun keep(day: DiaryDayDto) {
        val now = System.currentTimeMillis()
        val written = withContext(work) { json.encodeToString(day) }
        kept.upsertDiaryDay(CachedDiaryDay(day.profileId, day.date, written, now))
        kept.deleteDiaryReadBefore(now - KEPT_FOR.toMillis())
    }

    private companion object {
        /** How long a day read stays on the phone. */
        val KEPT_FOR: Duration = Duration.ofDays(14)

        /** The profile asked for is not there, or is not the account's. */
        const val PROFILE_NOT_FOUND = "PROFILE_NOT_FOUND"

        /** What a piece of an ingredient is called where the catalogue says nothing of it. */
        const val PIECE = "piece"
    }

    private fun IngredientDto.toDiary() = DiaryIngredient(id, name, recipeUnits, displayUnit ?: PIECE, canonicalUnit, caloriesPer100, gramsPerPiece)
}

private fun NewDiaryEntry.toChange(profileId: String, date: String): QueuedChange.DiaryAdded {
    val key = UUID.randomUUID().toString()
    return when (this) {
        is NewDiaryEntry.OfRecipe -> QueuedChange.DiaryAdded(profileId, date, slot, name.trim(), recipeId = recipeId, servings = servings, calories = calories, key = key)
        is NewDiaryEntry.OfIngredient -> QueuedChange.DiaryAdded(profileId, date, slot, name.trim(), ingredientId = ingredientId, quantity = quantity, unit = unit, pieceName = pieceName, key = key)
        is NewDiaryEntry.OfProduct -> QueuedChange.DiaryAdded(profileId, date, slot, name.trim(), productId = productId, quantity = quantity, unit = unit, calories = calories, key = key)
        is NewDiaryEntry.OwnMeal -> QueuedChange.DiaryAdded(profileId, date, slot, name.trim(), servings = servings, calories = calories, protein = protein, fat = fat, carbs = carbs, key = key)
    }
}

private fun QueuedChange.DiaryAdded.toRequest(): CreateDiaryEntryRequest = when {
    recipeId != null -> CreateDiaryEntryRequest(profileId, date, slot, "recipe", recipeId = recipeId, servings = servings)
    ingredientId != null -> CreateDiaryEntryRequest(profileId, date, slot, "ingredient", ingredientId = ingredientId, amount = DiaryAmountRequest(checkNotNull(quantity), checkNotNull(unit)))
    productId != null -> CreateDiaryEntryRequest(profileId, date, slot, "product", productId = productId, quantity = checkNotNull(quantity))
    else -> CreateDiaryEntryRequest(profileId, date, slot, "meal", name = name, servings = servings, nutrition = DiaryMealNutritionDto(checkNotNull(calories), protein, fat, carbs))
}

private fun DiaryDayDto.toDomain(syncedAt: Long? = null) = DiaryDay(
    profileId = profileId,
    date = date,
    target = Nutrition(target.calories, target.protein, target.fat, target.carbs, target.carbsFloor),
    kinds = target.kinds?.toDomain(),
    targetFromPlan = target.from == "plan",
    plan = plan?.let { plan ->
        DiaryDayPlan(
            id = plan.id,
            skipped = plan.skipped,
            meals = plan.meals.map { meal ->
                DiaryPlanMeal(
                    meal.id,
                    meal.mealType,
                    meal.name,
                    meal.recipeId,
                    meal.eaten,
                    meal.nutrition.calories,
                    meal.fromPot,
                    meal.topping?.let { DiaryTopping(it.name, it.display.quantity, it.display.unit, it.display.grams) },
                    protein = meal.nutrition.protein,
                    dish = meal.dish,
                )
            },
            calorieDelta = plan.calorieDelta,
            offTarget = plan.offTarget,
            resizes = plan.resizes,
            dayId = plan.dayId,
        )
    },
    entries = entries.map { it.toDomain() },
    eaten = eaten.toDomain(),
    eatenCountedCarbs = eatenCountedCarbs,
    estimated = estimated,
    syncedAt = syncedAt,
    eatenLabel = eatenLabel?.toDomain(),
    eatenAlcohol = eatenAlcohol?.let { EatenAlcohol(it.grams, it.calories) },
    labelNotes = labelNotes.toNotes(),
    otherPlans = otherPlans.map { it.toDomain() },
    weekKind = weekKind,
    setting = setting?.let { DaySetting(it.dayType, it.calorieTarget) },
    meals = meals?.map { DayMeal(it.mealType, it.target) },
)

/** An entry as it was written or changed, with what it did to the day of the plan the diary shows. */
private fun DiaryEntryDto.written() = DiaryWritten(toDomain(), planChange?.toRebalanced())

/** What a change of the diary did to a plan's day, as a change of the plan says it. */
private fun RebalanceResultDto.toRebalanced() =
    Rebalanced(plan.toDomain(), rebalance?.toDomain(), fallbackReason = null, effects = effects?.toDomain(), undo = undo?.toDomain())

internal fun DiaryEntryDto.toDomain() = DiaryEntry(
    id = id,
    slot = mealType,
    kind = kind,
    name = name,
    servings = servings,
    amount = amount?.let { DiaryAmount(it.quantity, it.unit, it.shown.quantity, it.shown.unit, it.gramsPerPiece) },
    calories = nutrition.calories,
    macros = Macros(nutrition.protein, nutrition.fat, nutrition.carbs),
    estimated = estimated,
    productSource = productSource?.let(::productSourceOf),
    productCode = productCode,
    estimatedMacros = estimatedMacros,
    takenFromPantry = takenFromPantry,
)

private fun productSourceOf(source: String) = when (source) {
    "own" -> ProductSource.OWN
    "instance" -> ProductSource.INSTANCE
    else -> ProductSource.OPEN_FOOD_FACTS
}

internal fun ProductDto.toDomain() = Product(
    id = id,
    code = code,
    source = productSourceOf(source),
    name = name,
    brand = brand,
    pack = pack,
    unit = unit,
    packAmount = packAmount,
    servingAmount = servingAmount,
    calories = per100.calories,
    protein = per100.protein,
    fat = per100.fat,
    carbs = per100.carbs,
    fiber = per100.fiber,
    sugars = per100.sugars,
    salt = per100.salt,
    saturatedFat = per100.saturatedFat,
    alcoholByVolume = alcoholByVolume,
    energyWorkedOut = energyWorkedOut,
    doubtful = doubtful,
    correction = correction,
)

private fun WeekSummaryDto.toDomain() = WeekSummary(
    from = LocalDate.parse(from),
    to = LocalDate.parse(to),
    counted = counted,
    empty = empty,
    eaten = eaten?.toDomain(),
    eatenCountedCarbs = eatenCountedCarbs,
    target = target?.let { Nutrition(it.calories, it.protein, it.fat, it.carbs, it.carbsFloor) },
    kinds = target?.kinds?.toDomain(),
    withinTarget = withinTarget,
    water = water?.let { WeekWater(it.counted, it.averageMl, it.target, it.reached) },
    weight = WeightTrend(
        weight.kgPerWeek,
        weight.targetKg,
        weight.reachesTargetOn?.let(LocalDate::parse),
        targetOutOfSight = weight.targetOutOfSight,
        targetBy = weight.targetBy?.let(LocalDate::parse),
        weeksBeforeTargetBy = weight.weeksBeforeTargetBy,
    ),
)

private fun ExpenditureDto.toDomain() = Expenditure(
    state = state,
    estimate = estimate,
    maintenance = maintenance,
    correction = correction,
    target = target,
    targetCorrected = targetCorrected,
    held = held,
    kgPerWeek = kgPerWeek,
)
