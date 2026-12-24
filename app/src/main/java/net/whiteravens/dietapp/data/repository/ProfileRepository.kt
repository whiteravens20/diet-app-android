// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import net.whiteravens.dietapp.data.remote.CaloriePreviewRequestDto
import net.whiteravens.dietapp.data.remote.DietApiService
import net.whiteravens.dietapp.data.remote.KindLimitDto
import net.whiteravens.dietapp.data.remote.MacroGramsDto
import net.whiteravens.dietapp.data.remote.MacroKindsDto
import net.whiteravens.dietapp.data.remote.MacroSplitDto
import net.whiteravens.dietapp.data.remote.NewProfileDto
import net.whiteravens.dietapp.data.remote.NewProfilePreferencesDto
import net.whiteravens.dietapp.data.remote.ProfileDto
import net.whiteravens.dietapp.data.remote.ProfilePatchDto
import net.whiteravens.dietapp.data.remote.ProfilePreferencesPatchDto
import net.whiteravens.dietapp.data.remote.apiCall
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.CaloriePreview
import net.whiteravens.dietapp.domain.CalorieQuestion
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.KindLimit
import net.whiteravens.dietapp.domain.LabelLimit
import net.whiteravens.dietapp.domain.LabelLimits
import net.whiteravens.dietapp.domain.MacroGrams
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.MacroSplit
import net.whiteravens.dietapp.domain.PlanLimits
import net.whiteravens.dietapp.domain.PreferencesChange
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.ProfileFigures
import net.whiteravens.dietapp.domain.ProfilePreferences
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * An account's profiles as they are made, changed and deleted, and what figures come to before
 * they are kept. Every number here is the API's: the app works out no calorie target of its own.
 */
@Singleton
class ProfileRepository @Inject constructor(
    private val api: DietApiService,
    private val json: Json,
) {
    /** The account's profiles, in the order the API keeps them. */
    suspend fun profiles(): List<ProfileDetails> = apiCall(json) { api.profiles() }.map { it.toDetails() }

    suspend fun profile(id: String): ProfileDetails = apiCall(json) { api.profile(id) }.toDetails()

    /** Moves [id] to keeping its weight, its target weight reached: the profile as it then is. */
    suspend fun keepWeight(id: String): Profile = apiCall(json) { api.keepWeight(id) }.toDomain()

    /** Puts [id]'s offer to keep the weight off for two weeks. */
    suspend fun putOffKeepingWeight(id: String): Profile = apiCall(json) { api.putOffKeepingWeight(id) }.toDomain()

    /** Makes a profile, with [limits] on how often its plans repeat themselves, or the API's own where they are null. */
    suspend fun create(
        figures: ProfileFigures,
        limits: PlanLimits?,
        labelLimits: LabelLimits? = null,
        /** What its breakfasts are held to; left out, the API's own: nothing. */
        breakfasts: BreakfastChoice? = null,
    ): Profile =
        apiCall(json) {
            api.createProfile(
                NewProfileDto(
                    name = figures.name,
                    age = figures.age,
                    sex = figures.sex,
                    heightCm = figures.heightCm,
                    weightKg = figures.weightKg,
                    targetWeightKg = figures.targetWeightKg,
                    activityLevel = figures.activityLevel,
                    dietType = figures.dietType,
                    weeklyLossTarget = figures.weeklyLossTarget,
                    manualCalorieTarget = figures.manualCalorieTarget,
                    mealCount = figures.mealCount,
                    weightReminderCadence = figures.weightReminderCadence,
                    waterTargetMl = figures.waterTargetMl,
                    waterTracking = figures.waterTracking,
                    cookingReminders = figures.cookingReminders,
                    waterReminders = figures.waterReminders,
                    customMacroSplit = figures.customMacroSplit?.toDto(),
                    customProteinPerKg = figures.customProteinPerKg,
                    diaryOnly = figures.diaryOnly,
                    macroGrams = figures.macroGrams?.toDto(),
                    macroKinds = figures.macroKinds?.toDto(),
                    weekKinds = figures.weekKinds,
                    diaryReminders = figures.diaryReminders,
                    diaryReminderHour = figures.diaryReminderHour,
                    preferences = NewProfilePreferencesDto(
                        allergens = figures.allergens,
                        maxConsecutiveDaysSameMeal = limits?.maxConsecutiveDaysSameMeal,
                        maxTimesPerWeekSameMeal = limits?.maxTimesPerWeekSameMeal,
                        maxMealsPerDaySameKind = limits?.maxMealsPerDaySameKind,
                        maxMealsPerWeekSameKind = limits?.maxMealsPerWeekSameKind,
                        kindLimits = limits?.kindLimits?.map { it.toDto() },
                        inventoryBiasResetEvery = limits?.inventoryBiasResetEvery,
                        labelLimits = labelLimits?.toDto(),
                        meatlessBreakfasts = breakfasts?.meatless,
                        sweetBreakfasts = breakfasts?.sweet,
                    ),
                ),
            )
        }.toDomain()

    suspend fun delete(id: String) = apiCall(json) { api.deleteProfile(id) }

    /**
     * Keeps the parts of [figures] that [parts] names, by their names in the API, and no other part of the profile,
     * its preferences least of all: a form that keeps each change as it is made sends what it changed. A part named
     * that [figures] holds empty is emptied. The answer is the profile as it is now.
     */
    suspend fun change(id: String, figures: ProfileFigures, parts: Set<String>): ProfileDetails =
        apiCall(json) {
            /** A part named: its value, or JSON null where it is empty; a part not named is left out. */
            fun <T : Any> part(name: String, value: T?, of: (T) -> JsonElement): JsonElement? =
                if (name !in parts) null else value?.let(of) ?: JsonNull
            api.patchProfile(
                id,
                ProfilePatchDto(
                    name = part("name", figures.name) { JsonPrimitive(it) },
                    age = part("age", figures.age) { JsonPrimitive(it) },
                    sex = part("sex", figures.sex) { JsonPrimitive(it) },
                    heightCm = part("heightCm", figures.heightCm) { JsonPrimitive(it) },
                    weightKg = part("weightKg", figures.weightKg) { JsonPrimitive(it) },
                    targetWeightKg = part("targetWeightKg", figures.targetWeightKg) { JsonPrimitive(it) },
                    waterTargetMl = part("waterTargetMl", figures.waterTargetMl) { JsonPrimitive(it) },
                    waterTracking = part("waterTracking", figures.waterTracking) { JsonPrimitive(it) },
                    activityLevel = part("activityLevel", figures.activityLevel) { JsonPrimitive(it) },
                    dietType = part("dietType", figures.dietType) { JsonPrimitive(it) },
                    weeklyLossTarget = part("weeklyLossTarget", figures.weeklyLossTarget) { JsonPrimitive(it) },
                    manualCalorieTarget = part("manualCalorieTarget", figures.manualCalorieTarget) { JsonPrimitive(it) },
                    customMacroSplit = part("customMacroSplit", figures.customMacroSplit) { json.encodeToJsonElement(it.toDto()) },
                    customProteinPerKg = part("customProteinPerKg", figures.customProteinPerKg) { JsonPrimitive(it) },
                    mealCount = part("mealCount", figures.mealCount) { JsonPrimitive(it) },
                    weightReminderCadence = part("weightReminderCadence", figures.weightReminderCadence) { JsonPrimitive(it) },
                    cookingReminders = part("cookingReminders", figures.cookingReminders) { JsonPrimitive(it) },
                    waterReminders = part("waterReminders", figures.waterReminders) { JsonPrimitive(it) },
                    diaryOnly = part("diaryOnly", figures.diaryOnly) { JsonPrimitive(it) },
                    macroGrams = part("macroGrams", figures.macroGrams) { json.encodeToJsonElement(it.toDto()) },
                    macroKinds = part("macroKinds", figures.macroKinds) { json.encodeToJsonElement(it.toDto()) },
                    weekKinds = part("weekKinds", figures.weekKinds) { json.encodeToJsonElement(it) },
                    diaryReminders = part("diaryReminders", figures.diaryReminders) { JsonPrimitive(it) },
                    diaryReminderHour = part("diaryReminderHour", figures.diaryReminderHour) { JsonPrimitive(it) },
                    targetWeightBy = part("targetWeightBy", figures.targetWeightBy) { JsonPrimitive(it.toString()) },
                    mealShares = part("mealShares", figures.mealShares) { JsonPrimitive(it) },
                ),
            )
        }.toDetails()

    /**
     * Keeps the limits of the profile's plans that [parts] names, by their names in the API, as [limits] and
     * [labels] hold them, and no other preference. A limit on a kind of protein named that [limits] holds empty is
     * taken away.
     */
    suspend fun changeLimits(id: String, limits: PlanLimits, labels: LabelLimits, parts: Set<String>): ProfileDetails =
        apiCall(json) {
            fun <T> part(name: String, value: T): T? = value.takeIf { name in parts }
            fun kind(name: String, value: Int?): JsonElement? = if (name !in parts) null else value?.let { JsonPrimitive(it) } ?: JsonNull
            api.updatePreferences(
                id,
                ProfilePreferencesPatchDto(
                    maxConsecutiveDaysSameMeal = part("maxConsecutiveDaysSameMeal", limits.maxConsecutiveDaysSameMeal),
                    maxTimesPerWeekSameMeal = part("maxTimesPerWeekSameMeal", limits.maxTimesPerWeekSameMeal),
                    maxMealsPerDaySameKind = kind("maxMealsPerDaySameKind", limits.maxMealsPerDaySameKind),
                    maxMealsPerWeekSameKind = kind("maxMealsPerWeekSameKind", limits.maxMealsPerWeekSameKind),
                    kindLimits = part("kindLimits", limits.kindLimits.map { it.toDto() }),
                    inventoryBiasResetEvery = part("inventoryBiasResetEvery", limits.inventoryBiasResetEvery),
                    labelLimits = LabelLimit.entries.filter { "labelLimits.${it.key}" in parts }.takeIf { it.isNotEmpty() }?.let { named ->
                        buildJsonObject { named.forEach { limit -> put(limit.key, labels[limit]?.let(::JsonPrimitive) ?: JsonNull) } }
                    },
                ),
            )
        }.toDetails()

    /** Changes the preferences [change] sets, and no other; the answer is the profile as it is now. */
    suspend fun updatePreferences(id: String, change: PreferencesChange): ProfileDetails =
        apiCall(json) {
            api.updatePreferences(
                id,
                ProfilePreferencesPatchDto(
                    favoriteIngredientIds = change.favoriteIngredientIds,
                    excludedIngredientIds = change.excludedIngredientIds,
                    allergens = change.allergens,
                    dislikedIngredientIds = change.dislikedIngredientIds,
                    preferredCuisines = change.preferredCuisines,
                    meatlessBreakfasts = change.meatlessBreakfasts,
                    sweetBreakfasts = change.sweetBreakfasts,
                ),
            )
        }.toDetails()

    /** What the figures of [question] come to, and each pace of loss for the same body. Nothing is kept. */
    suspend fun preview(question: CalorieQuestion): CaloriePreview =
        apiCall(json) {
            api.previewCalories(
                CaloriePreviewRequestDto(
                    age = question.age,
                    sex = question.sex,
                    heightCm = question.heightCm,
                    weightKg = question.weightKg,
                    activityLevel = question.activityLevel,
                    dietType = question.dietType,
                    customMacroSplit = question.customMacroSplit?.toDto(),
                    weeklyLossTarget = question.weeklyLossTarget,
                    manualCalorieTarget = question.manualCalorieTarget,
                    customProteinPerKg = question.customProteinPerKg,
                    macroGrams = question.macroGrams?.toDto(),
                ),
            )
        }.let { answer -> CaloriePreview(answer.calculation.toDomain(), answer.paces.map { it.toDomain() }) }

    /** The catalogue's ingredients whose name holds [search], in the app's language. */
    suspend fun ingredients(search: String): List<IngredientChoice> =
        apiCall(json) { api.ingredients(search = search) }.map { IngredientChoice(it.id, it.name, it.category, it.kin) }

    /** The ingredients of [ids], to show by their names; none asked for, none asked. */
    suspend fun ingredientsOf(ids: List<String>): List<IngredientChoice> =
        if (ids.isEmpty()) emptyList()
        else apiCall(json) { api.ingredients(ids = ids.joinToString(",")) }.map { IngredientChoice(it.id, it.name, it.category, it.kin) }
}

private fun MacroSplit.toDto() = MacroSplitDto(protein = protein, fat = fat, carbs = carbs)

private fun MacroGrams.toDto() = MacroGramsDto(protein = protein, fat = fat, carbs = carbs)

private fun MacroKinds.toDto() = MacroKindsDto(protein = protein, fat = fat, carbs = carbs)

private fun KindLimit.toDto() = KindLimitDto(kind = kind, perDay = perDay, perWeek = perWeek)

fun ProfileDto.toDetails() = ProfileDetails(
    id = id,
    figures = ProfileFigures(
        name = name,
        age = age,
        sex = sex,
        heightCm = heightCm,
        weightKg = weightKg,
        targetWeightKg = targetWeightKg,
        activityLevel = activityLevel,
        dietType = dietType,
        weeklyLossTarget = weeklyLossTarget,
        manualCalorieTarget = manualCalorieTarget,
        mealCount = mealCount,
        weightReminderCadence = weightReminderCadence,
        waterTargetMl = waterTargetMl,
        waterTracking = waterTracking,
        cookingReminders = cookingReminders,
        waterReminders = waterReminders,
        customMacroSplit = customMacroSplit?.let { MacroSplit(it.protein, it.fat, it.carbs) },
        allergens = preferences.allergens,
        customProteinPerKg = customProteinPerKg,
        diaryOnly = diaryOnly,
        macroGrams = macroGrams?.let { MacroGrams(it.protein, it.fat, it.carbs) },
        macroKinds = macroKinds?.let { MacroKinds(it.protein, it.fat, it.carbs) },
        weekKinds = weekKinds,
        diaryReminders = diaryReminders,
        diaryReminderHour = diaryReminderHour,
        targetWeightBy = targetWeightBy?.let(LocalDate::parse),
        mealShares = mealShares,
    ),
    preferences = ProfilePreferences(
        favoriteIngredientIds = preferences.favoriteIngredientIds,
        excludedIngredientIds = preferences.excludedIngredientIds,
        dislikedIngredientIds = preferences.dislikedIngredientIds,
        preferredCuisines = preferences.preferredCuisines,
        maxConsecutiveDaysSameMeal = preferences.maxConsecutiveDaysSameMeal,
        maxTimesPerWeekSameMeal = preferences.maxTimesPerWeekSameMeal,
        maxMealsPerDaySameKind = preferences.maxMealsPerDaySameKind,
        maxMealsPerWeekSameKind = preferences.maxMealsPerWeekSameKind,
        kindLimits = preferences.kindLimits.map { KindLimit(it.kind, it.perDay, it.perWeek) },
        inventoryBiasResetEvery = preferences.inventoryBiasResetEvery,
        labelLimits = preferences.labelLimits.toDomain(),
        meatlessBreakfasts = preferences.meatlessBreakfasts,
        sweetBreakfasts = preferences.sweetBreakfasts,
    ),
    expenditureCorrectionKcal = expenditureCorrectionKcal,
)
