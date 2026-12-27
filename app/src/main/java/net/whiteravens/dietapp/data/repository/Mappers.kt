// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.repository

import net.whiteravens.dietapp.data.remote.AiMealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.CalorieCalculationDto
import net.whiteravens.dietapp.data.remote.DaySettingsDto
import net.whiteravens.dietapp.data.remote.DaySettingsPreviewDto
import net.whiteravens.dietapp.data.remote.GenerationReportDto
import net.whiteravens.dietapp.data.remote.JointPlanDto
import net.whiteravens.dietapp.data.remote.LabelFigureDto
import net.whiteravens.dietapp.data.remote.LabelLimitNoteDto
import net.whiteravens.dietapp.data.remote.LabelLimitsDto
import net.whiteravens.dietapp.data.remote.LabelTotalsDto
import net.whiteravens.dietapp.data.remote.LeftoverOfferDto
import net.whiteravens.dietapp.data.remote.MacroKindsDto
import net.whiteravens.dietapp.data.remote.MacrosDto
import net.whiteravens.dietapp.data.remote.CookingChangeDto
import net.whiteravens.dietapp.data.remote.ChangeUndoDto
import net.whiteravens.dietapp.data.remote.EatenInOtherPlanDto
import net.whiteravens.dietapp.data.remote.MacrosOffWhyDto
import net.whiteravens.dietapp.data.remote.MealPlanDayDto
import net.whiteravens.dietapp.data.remote.MealPlanDto
import net.whiteravens.dietapp.data.remote.MealPlanPageDto
import net.whiteravens.dietapp.data.remote.MealPlanSummaryDto
import net.whiteravens.dietapp.data.remote.MealSwapFiguresDto
import net.whiteravens.dietapp.data.remote.MealSwapPreviewDto
import net.whiteravens.dietapp.data.remote.NutritionDto
import net.whiteravens.dietapp.data.remote.PlannedIngredientDto
import net.whiteravens.dietapp.data.remote.PlannedMealDto
import net.whiteravens.dietapp.data.remote.ProfileDto
import net.whiteravens.dietapp.data.remote.RecipeDto
import net.whiteravens.dietapp.data.remote.RecipeIngredientDto
import net.whiteravens.dietapp.data.remote.RebalanceSummaryDto
import net.whiteravens.dietapp.data.remote.RecipeSearchPageDto
import net.whiteravens.dietapp.data.remote.SessionUserDto
import net.whiteravens.dietapp.data.remote.ShoppingListDto
import net.whiteravens.dietapp.data.remote.ShoppingListGroupDto
import net.whiteravens.dietapp.data.remote.ShoppingListItemDto
import net.whiteravens.dietapp.data.remote.SwapPreviewDto
import net.whiteravens.dietapp.data.remote.ThawFoodDto
import net.whiteravens.dietapp.domain.BuyLater
import net.whiteravens.dietapp.domain.CookedPlace
import net.whiteravens.dietapp.domain.CookingChange
import net.whiteravens.dietapp.domain.ChangeUndo
import net.whiteravens.dietapp.domain.DaySettingsWeek
import net.whiteravens.dietapp.domain.DayShort
import net.whiteravens.dietapp.domain.FatePortion
import net.whiteravens.dietapp.domain.GramsCome
import net.whiteravens.dietapp.domain.LeftoverOf
import net.whiteravens.dietapp.domain.LeftoverOffer
import net.whiteravens.dietapp.domain.LeftoverOther
import net.whiteravens.dietapp.domain.LeftoverPlace
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.MealCooking
import net.whiteravens.dietapp.domain.MealPlace
import net.whiteravens.dietapp.domain.CarriedTo
import net.whiteravens.dietapp.domain.PlanThawDay
import net.whiteravens.dietapp.domain.Pot
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.DayDiary
import net.whiteravens.dietapp.domain.JointPlan
import net.whiteravens.dietapp.domain.LabelFigure
import net.whiteravens.dietapp.domain.LabelLimitNote
import net.whiteravens.dietapp.domain.LabelLimits
import net.whiteravens.dietapp.domain.LabelNutrient
import net.whiteravens.dietapp.domain.LabelTotals
import net.whiteravens.dietapp.domain.DaySettings
import net.whiteravens.dietapp.domain.DaySettingsPreview
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.MealFate
import net.whiteravens.dietapp.domain.MealLine
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.MealPlanPage
import net.whiteravens.dietapp.domain.MealPlanSummary
import net.whiteravens.dietapp.domain.MealTopping
import net.whiteravens.dietapp.domain.ModelPart
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.OpenPack
import net.whiteravens.dietapp.domain.OtherPortion
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.PlanPacks
import net.whiteravens.dietapp.domain.PlanWeek
import net.whiteravens.dietapp.domain.Portion
import net.whiteravens.dietapp.domain.SharedMeal
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ProteinHeld
import net.whiteravens.dietapp.domain.Rebalance
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.RecipeIngredient
import net.whiteravens.dietapp.domain.RecipePage
import net.whiteravens.dietapp.domain.RecipeSource
import net.whiteravens.dietapp.domain.RowPacks
import net.whiteravens.dietapp.domain.ScaleChange
import net.whiteravens.dietapp.domain.ServingsMove
import net.whiteravens.dietapp.domain.SessionUser
import net.whiteravens.dietapp.domain.SubstitutionPreview
import net.whiteravens.dietapp.domain.ShoppingGroup
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.domain.ShoppingList
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.domain.SwapOffer
import net.whiteravens.dietapp.domain.TargetMoved
import net.whiteravens.dietapp.domain.DietMoved
import net.whiteravens.dietapp.domain.MealCountMoved
import net.whiteravens.dietapp.data.remote.HouseholdListDto
import net.whiteravens.dietapp.data.remote.PlanThawDto
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.DiaryTopping
import net.whiteravens.dietapp.domain.EatenElsewhere
import net.whiteravens.dietapp.domain.FreezerStock
import net.whiteravens.dietapp.domain.FrozenKept
import net.whiteravens.dietapp.domain.MacrosOffCause
import net.whiteravens.dietapp.domain.MacrosOffWhy
import net.whiteravens.dietapp.domain.FrozenRest
import net.whiteravens.dietapp.domain.HouseholdList
import net.whiteravens.dietapp.domain.HouseholdOf
import net.whiteravens.dietapp.domain.HouseholdPart
import net.whiteravens.dietapp.domain.ItemShare
import net.whiteravens.dietapp.domain.RowPantry
import net.whiteravens.dietapp.domain.LineAmount
import net.whiteravens.dietapp.domain.Thaw
import net.whiteravens.dietapp.data.remote.DayEventMealStateDto
import net.whiteravens.dietapp.data.remote.DayHistoryDto
import net.whiteravens.dietapp.data.remote.PlanChangeEffectsDto
import net.whiteravens.dietapp.domain.DayEvent
import net.whiteravens.dietapp.domain.DayEventMeal
import net.whiteravens.dietapp.domain.DayEventMealState
import net.whiteravens.dietapp.domain.DayEventUndo
import net.whiteravens.dietapp.domain.DayHistory
import net.whiteravens.dietapp.domain.DayHolds
import net.whiteravens.dietapp.domain.EffectList
import net.whiteravens.dietapp.domain.PlanEffects
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawLater
import net.whiteravens.dietapp.domain.ThawParcel

/** DTO → domain mappers. The only place wire shapes and domain shapes meet. */

fun SessionUserDto.toDomain() = SessionUser(
    id = id,
    email = email,
    displayName = displayName,
    emailVerified = emailVerified,
    locale = locale,
    weightUnit = weightUnit,
    aiMode = aiMode,
    palette = palette,
    timeZone = timeZone,
)

fun ProfileDto.toDomain() = Profile(
    id = id,
    name = name,
    dietType = dietType,
    mealCount = mealCount,
    weightKg = weightKg,
    targetWeightKg = targetWeightKg,
    expenditureCorrectionKcal = expenditureCorrectionKcal,
    targetWeightReached = targetWeightReached,
    targetReachedLaterUntil = targetReachedLaterUntil?.let(java.time.LocalDate::parse),
    waterTracking = waterTracking,
    diaryOnly = diaryOnly,
    gramsStand = macroGrams != null,
    weekHasKinds = weekKinds != null,
)

fun NutritionDto.toDomain() = Nutrition(
    calories = calories,
    protein = protein,
    fat = fat,
    carbs = carbs,
    carbsFloor = carbsFloor,
)

fun CalorieCalculationDto.toDomain() = CalorieTarget(
    bmr = bmr,
    maintenance = maintenance,
    dailyDeficit = dailyDeficit,
    weeklyLossKg = weeklyLossKg,
    weeklyLossTarget = weeklyLossTarget,
    requestedDeficit = requestedDeficit,
    dailyTarget = dailyTarget,
    targetMacros = Nutrition(
        calories = dailyTarget,
        protein = targetMacros.protein,
        fat = targetMacros.fat,
        carbs = targetMacros.carbs,
        // The diet's band and the range of fat it leaves, which what the figures come to says.
        carbsFloor = targetMacros.carbsFloor,
        fatCeiling = targetMacros.fatCeiling,
    ),
    source = source,
    safetyFloor = safetyFloor,
    safetyFloorApplied = safetyFloorApplied,
    deficitCapped = deficitCapped,
    paceHeldForAge = paceHeldForAge,
    maintenanceUnderFloor = maintenanceUnderFloor,
    goalHeld = goalHeld,
    correctionHeld = correctionHeld,
    leastTypedTarget = leastTypedTarget,
    warnings = warnings,
    customSplitHeld = customSplitHeld,
    proteinHeld = proteinHeld?.let {
        ProteinHeld(lifted = it.held == "lifted", grams = it.grams, perKg = it.perKg, onRealWeight = it.onRealWeight)
    },
    grams = grams?.let { GramsCome(it.calories, it.difference, it.proteinPerKg, it.proteinOutside) },
)

fun RecipeIngredientDto.toDomain() = RecipeIngredient(
    ingredientId = ingredientId,
    name = name,
    quantity = display.quantity,
    unit = display.unit,
    note = note,
    grams = display.grams,
)

fun LabelFigureDto.toDomain() = LabelFigure(grams = grams, atLeast = atLeast)

fun LabelTotalsDto.toDomain() = LabelTotals(
    fiber = fiber?.toDomain(),
    sugars = sugars?.toDomain(),
    salt = salt?.toDomain(),
    saturatedFat = saturatedFat?.toDomain(),
)

fun LabelLimitsDto.toDomain() = LabelLimits(saltAtMost, fiberAtLeast, saturatedFatAtMost, sugarsAtMost)

fun LabelLimits.toDto() = LabelLimitsDto(saltAtMost, fiberAtLeast, saturatedFatAtMost, sugarsAtMost)

/** The notes of limits a day crosses; one of a nutrient this version does not know is left out. */
fun List<LabelLimitNoteDto>.toNotes(): List<LabelLimitNote> = mapNotNull { note ->
    LabelNutrient.of(note.nutrient)?.let { LabelLimitNote(it, note.kind == "atMost", note.limit, note.figure.toDomain()) }
}

/** Where the recipes of the library everyone shares come from: nobody's to edit. */
private val LIBRARY_ORIGINS = setOf("seed", "curated")

fun RecipeDto.toDomain() = Recipe(
    id = id,
    title = title,
    description = description,
    servings = servings,
    mealTypes = mealTypes,
    dietTags = dietTags,
    ingredients = ingredients.map(RecipeIngredientDto::toDomain),
    steps = steps,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    difficulty = difficulty,
    nutritionPerServing = nutritionPerServing.toDomain(),
    byModel = when (byModel) {
        "written" -> ModelPart.Written
        "changed" -> ModelPart.Changed
        else -> null
    },
    cuisine = cuisine,
    allergens = allergens,
    source = source?.let { RecipeSource(it.url, it.license) },
    own = origin !in LIBRARY_ORIGINS,
    fromSwap = origin == "swap",
    submitted = submitted,
    labelPerServing = labelPerServing?.toDomain(),
    dish = dish,
)

fun RecipeSearchPageDto.toDomain() = RecipePage(
    items = items.map(RecipeDto::toDomain),
    page = page,
    totalPages = totalPages,
)

/**
 * A model's part in a planned meal: that it chose the meal's recipe comes first, since that is
 * about this meal; what it had to do with the recipe itself after.
 */
private fun PlannedMealDto.modelPart(): ModelPart? = when {
    modelPick != null -> ModelPart.Picked(modelPick.reason)
    recipe?.byModel == "written" -> ModelPart.Written
    recipe?.byModel == "changed" -> ModelPart.Changed
    else -> null
}

/** A meal of the day of [date], with what the generation [report] said of it. */
fun PlannedMealDto.toDomain(date: String, report: GenerationReportDto?): Meal {
    val custom = source == "USER_CUSTOM" || recipe == null
    // The report speaks of the recipes the generation placed: a meal of one's own was none of them.
    fun said(day: String, slot: String) = !custom && day == date && slot == mealType
    return Meal(
        id = id,
        slot = mealType,
        name = recipe?.title ?: customName.orEmpty(),
        recipeId = recipe?.id,
        servings = servings * quantityScale,
        eaten = eatenAt != null,
        offDiet = dietOverride,
        nutrition = nutrition.toDomain(),
        label = label?.toDomain(),
        lines = ingredients.map(PlannedIngredientDto::toLine),
        allergens = recipe?.allergens.orEmpty(),
        conflicts = restrictionConflicts,
        disliked = ingredients.filter { it.ingredientId in dislikedIngredientIds }.map { it.name }.distinct(),
        custom = custom,
        quantityScale = quantityScale,
        cookAhead = cookAhead,
        byModel = modelPart(),
        outsideLimits = report?.relaxations?.firstOrNull { said(it.date, it.slot) }?.gaveWay.orEmpty(),
        onlyRecipe = report?.singleCandidate?.any { said(it.date, it.slot) } == true,
        sameAgain = report?.sameAgain?.any { said(it.date, it.slot) } == true,
        cooking = cooking?.let { cooked ->
            MealCooking(
                with = cooked.with.map { CookedPlace(it.mealId, it.date, it.mealType, it.eaten) },
                lines = cooked.ingredients.map(PlannedIngredientDto::toLine),
            )
        },
        estimated = estimated,
        steps = recipe?.steps.orEmpty(),
        recipeServings = recipe?.servings,
        recipeSource = recipe?.source?.let { RecipeSource(it.url, it.license) },
        recipeByModel = recipe?.byModel == "written" || recipe?.byModel == "changed",
        shared = shared?.let { of ->
            SharedMeal(
                id = of.id,
                apart = of.apart,
                with = of.with.let {
                    OtherPortion(it.mealId, it.planId, it.profileName, it.servings, it.calories, it.eaten, it.ingredients.map(PlannedIngredientDto::toLine))
                },
                pot = of.pot.map(PlannedIngredientDto::toLine),
            )
        },
        leftover = leftover?.let { LeftoverOf(it.date, it.mealType, it.undoable) },
        carriedTo = carriedTo?.let { CarriedTo(it.date, it.mealType, it.fromPot) },
        leftoverOffer = leftoverOffer,
        topping = topping?.let { MealTopping(it.ingredient.toLine(), it.nutrition.toDomain()) },
        pot = pot?.let { Pot(it.cooked, it.rest, it.held, it.offer) },
        portionHeld = portionHeld,
        dish = recipe?.dish,
    )
}

/** Where what is left of a meal can go, as the API offers it. */
fun LeftoverOfferDto.toDomain() = LeftoverOffer(
    planId = planId,
    date = date,
    portion = Portion(portion.servings, portion.calories),
    places = places.map { place ->
        LeftoverPlace(
            slot = place.mealType,
            name = place.name,
            calories = place.calories,
            sharedWith = place.sharedWith,
            cookAhead = place.cookAhead,
            cookedWith = place.cookedWith.map { CookedPlace(it.mealId, it.date, it.mealType, it.eaten) },
        )
    },
    other = other?.let { LeftoverOther(it.profileName, it.eaten, Portion(it.portion.servings, it.portion.calories), it.places) },
)

fun JointPlanDto.toDomain() = JointPlan(planId = planId, profileId = profileId, profileName = profileName, cookApart = cookApart)

/** What a change of a dish does to the other meals of its cooking. */
fun CookingChangeDto.toDomain() = CookingChange(
    changes = changes.map { MealPlace(it.date, it.mealType) },
    stays = stays.map { MealPlace(it.date, it.mealType) },
)

fun MacrosDto.toDomain() = Macros(protein = protein, fat = fat, carbs = carbs, carbsFloor = carbsFloor)

/** A planned amount as a meal shows it: rounded, in the unit its kind of food is counted in. */
fun PlannedIngredientDto.toLine() =
    MealLine(
        ingredientId = ingredientId,
        name = name,
        quantity = display.quantity,
        unit = display.unit,
        grams = display.grams,
        note = note,
        rest = rest?.let { LineAmount(it.display.quantity, it.display.unit, it.display.grams) },
        share = share,
        exact = quantity,
    )

fun SwapPreviewDto.toDomain() = SubstitutionPreview(
    before = before.toDomain(),
    after = after.toDomain(),
    from = from.toLine(),
    to = to.toLine(),
    sizing = sizing,
    merged = merged,
    violations = violations,
    moved = moved,
    valid = valid,
    outsideLimits = outsideLimits,
    cooking = cooking?.toDomain(),
    servings = servings?.let { ServingsMove(it.now, it.then) },
    rest = rest?.toLine(),
)

fun MealPlanDayDto.toDomain(report: GenerationReportDto?) = PlanDay(
    id = id,
    date = date,
    meals = meals.map { it.toDomain(date, report) },
    nutrition = dayNutrition.toDomain(),
    countedCarbs = countedCarbs,
    calorieTarget = calorieTarget,
    calorieDelta = calorieDelta,
    skipped = skipped,
    offTarget = offTarget,
    resizes = resizes,
    belowSafetyFloor = belowSafetyFloor,
    macrosOff = macrosOff,
    macrosOffWhy = macrosOffWhy?.toDomain(),
    proteinShort = proteinShort,
    targetMacros = targetMacros.toDomain(),
    macroKinds = macroKinds?.toDomain(),
    locks = overrides?.lockedSlots.orEmpty().associate { it.mealType to it.recipeId },
    settings = mealCount?.let { count ->
        DaySettings(
            dayType = overrides?.dayType ?: "normal",
            skip = overrides?.skip == true,
            mealCount = count,
            calorieTarget = overrides?.calorieTarget,
            cookTimeMinutes = overrides?.cookTimeBudgetMinutes,
            useUpBy = overrides?.useUpBy == true,
        )
    },
    diary = diary?.let { DayDiary(it.entries, it.nutrition.toDomain(), it.items.map { entry -> entry.toDomain() }, it.otherPlans.map { meal -> meal.toDomain() }) },
    label = dayLabel?.toDomain(),
    labelNotes = labelNotes.toNotes(),
    listed = listed,
)

fun DaySettingsPreviewDto.toDomain() = DaySettingsPreview(
    revision = revision,
    targetNow = calorieTarget.now,
    targetThen = calorieTarget.then,
    macrosThen = targetMacros.then.toDomain(),
    belowSafetyFloor = belowSafetyFloor,
    meals = meals.map { fate ->
        val portion = fate.portion?.let { FatePortion(it.servings.now, it.servings.then, it.calories.now, it.calories.then) }
        MealFate(fate.mealId, fate.mealType, fate.fate, fate.because, portion)
    },
    added = added,
    dayCalories = dayCalories,
    fits = fits,
    listOutOfDate = listOutOfDate,
    unchanged = unchanged,
    cooking = cooking?.toDomain(),
    short = short?.let { DayShort(it.kcal, it.spread.days, it.spread.takes, it.spread.left, it.spread.listOutOfDate, it.spread.none) },
    week = week?.let {
        DaySettingsWeek(
            target = it.target,
            averageNow = it.average.now,
            averageAlone = it.average.alone,
            averageEvened = it.average.evened,
            paceNow = it.pace.now,
            paceAlone = it.pace.alone,
            paceEvened = it.pace.evened,
            unevenAlone = it.unevenAlone,
            evenedTarget = it.evenedTarget,
            otherDays = it.otherDays,
            listOutOfDate = it.listOutOfDate,
        )
    },
)

/** The settings as a request carries them; the revision, the limits that may give way and the evening of the week go with a change only. */
fun DaySettings.toDto(
    revision: Int? = null,
    allowRelaxations: List<String>? = null,
    together: Boolean = false,
    evenWeek: Boolean = false,
    spreadShort: Boolean = false,
) = DaySettingsDto(
    dayType = dayType,
    skip = skip,
    mealCount = mealCount,
    calorieTarget = calorieTarget,
    cookTimeBudgetMinutes = cookTimeMinutes,
    useUpBy = useUpBy,
    revision = revision,
    allowRelaxations = allowRelaxations,
    together = together,
    evenWeek = evenWeek,
    spreadShort = spreadShort,
)

fun MealPlanDto.toDomain(syncedAt: Long? = null) = MealPlan(
    id = id,
    profileId = profileId,
    startDate = startDate,
    durationDays = durationDays,
    dietType = dietType,
    days = days.map { it.toDomain(report) },
    averageDailyNutrition = averageDailyNutrition.toDomain(),
    averageCountedCarbs = averageCountedCarbs,
    averageLabel = averageDailyLabel?.toDomain(),
    weeks = weeks.map { PlanWeek(it.from, it.to, it.target, it.average, it.uneven, it.listOutOfDate) },
    syncedAt = syncedAt,
    targetMacros = targetMacros.toDomain(),
    macroKinds = macroKinds?.toDomain(),
    ingredientReuse = ingredientReuseScore,
    packs = PlanPacks(
        bought = packs.bought,
        used = packs.used,
        open = packs.open.map { OpenPack(it.ingredientId, it.name, it.unit, it.packSize, it.packs, it.left, it.wasted, it.date, it.inPantry, it.forThePantry) },
        frozen = packs.frozen.map { rest ->
            FrozenRest(
                rest.ingredientId,
                rest.name,
                rest.unit,
                rest.date,
                rest.mealId,
                rest.amount,
                rest.thawed.map { it.toDomain() },
                rest.left,
                rest.inPantry,
                portion = rest.portion,
                loose = rest.loose,
            )
        },
        fromFreezer = packs.fromFreezer.map { held -> FreezerStock(held.ingredientId, held.name, held.unit, held.date, held.mealId, held.amount, held.eaten) },
        staysFrozen = packs.staysFrozen.map { kept -> FrozenKept(kept.name, kept.unit, kept.amount, kept.packages, kept.why == "later", kept.mostInTwoDays) },
        thaw = packs.thaw.map { day -> PlanThawDay(day.date, day.foods.map { it.toDomain() }, day.quiet) },
    ),
    byModel = generationMode == "ai_assisted",
    mayGiveWay = options.allowRelaxations,
    pantry = report?.pantry,
    revision = revision,
    averageOff = averageOff?.calories,
    averageMacrosOff = averageOff?.macros == true,
    cooksAhead = options.mealPrepFriendly,
    lessWaste = options.lessWaste,
    noWaste = options.noWaste,
    ownDiet = options.dietType,
    targetMoved = targetMoved?.let { TargetMoved(it.profileTarget, it.planTarget) },
    splitMoved = splitMoved,
    dietMoved = dietMoved?.let { DietMoved(it.profileDiet, it.planDiet) },
    mealCountMoved = mealCountMoved?.let { MealCountMoved(it.profileCount, it.planCount) },
    weekMoved = weekMoved,
    joint = joint?.toDomain(),
    apart = report?.apart.orEmpty(),
    breakfastsApart = report?.breakfastsApart == true,
    effects = effects?.toDomain(),
    undo = undo?.toDomain(),
)

/** "Cofnij zmianę" a change's answer names: the day whose history takes the change back whole, and its event. */
fun ChangeUndoDto.toDomain() = ChangeUndo(dayId = dayId, eventId = eventId)

fun RebalanceSummaryDto.toDomain() = Rebalance(
    scope = scope,
    bestEffort = feasibility == "best-effort",
    changes = changes.map { ScaleChange(it.mealId, it.before, it.after) },
    unabsorbedKcal = unabsorbedKcal,
    caloriesBefore = macrosBefore.calories,
    caloriesAfter = macrosAfter.calories,
)

/** What a change did to the lists and the freezer, where it did anything to them. */
fun PlanChangeEffectsDto.toDomain(): PlanEffects? = PlanEffects(
    lists = lists.map { EffectList(it.id, it.planId, it.profileId, it.fromDate, it.toDate, it.householdId) },
    thaw = thaw,
    freeze = freeze,
).takeIf { it.told }

private fun DayEventMealStateDto.toDomain() = DayEventMealState(name, servings, calories, eaten, leftover)

fun DayHistoryDto.toDomain() = DayHistory(
    planId = planId,
    dayId = dayId,
    date = date,
    revision = revision,
    spreadAt = kept?.takeIf { it.choice == "spread" }?.at,
    holds = DayHolds(holds.ownMeals, holds.eatenMeals, holds.leftovers, holds.rests, holds.diaryEntries, holds.heldMeals),
    events = events.map { event ->
        DayEvent(
            id = event.id,
            at = event.at,
            cause = event.cause,
            own = event.own,
            from = event.from,
            meals = event.meals.map { DayEventMeal(it.mealId, it.mealType, it.before?.toDomain(), it.after?.toDomain()) },
            target = event.target?.let { it.before to it.after },
            choice = event.choice?.let { it.before to it.after },
            effects = event.effects.toDomain() ?: PlanEffects(emptyList(), emptyList(), emptyList()),
        )
    },
    undo = undo?.let { undo ->
        DayEventUndo(
            swap = undo.kind == "swap",
            change = undo.kind == "change",
            eventId = undo.eventId,
            restore = undo.restore.map { ScaleChange(it.mealId, before = it.scale, after = it.scale) },
            alsoDays = undo.alsoDays,
        )
    },
)

fun MealPlanSummaryDto.toDomain() = MealPlanSummary(
    id = id,
    startDate = startDate,
    durationDays = durationDays,
    dietType = dietType,
    averageDailyNutrition = averageDailyNutrition.toDomain(),
    ingredientReuse = ingredientReuseScore,
    byModel = generationMode == "ai_assisted",
    joint = joint?.toDomain(),
)

fun MealPlanPageDto.toDomain(syncedAt: Long? = null) = MealPlanPage(
    plans = items.map(MealPlanSummaryDto::toDomain),
    page = page,
    totalPages = totalPages,
    syncedAt = syncedAt,
)

fun MealSwapPreviewDto.toDomain(planId: String, mealId: String, ask: SwapAsk, seen: List<String>) = SwapOffer(
    planId = planId,
    mealId = mealId,
    ask = ask,
    recipeId = recipe.id,
    recipeTitle = recipe.title,
    servings = servings,
    before = before.toDomain(),
    after = after.toDomain(),
    otherMeals = otherMeals,
    dayBefore = dayBefore.toDomain(),
    dayAfter = dayAfter.toDomain(),
    dayAfterCountedCarbs = dayCountedCarbs?.after,
    calorieTarget = calorieTarget,
    revision = revision,
    seen = seen,
    pick = null,
    reason = null,
    fallbackReason = null,
    targetMacros = targetMacros?.toDomain(),
    cooking = cooking?.toDomain(),
    outsideLimits = outsideLimits,
    packsClosed = packs?.closed.orEmpty().map { it.name },
    packsOpened = packs?.opened.orEmpty().map { it.name },
).withAlone(alone)

/** The offer with what it comes to where it is kept to its meal. */
private fun SwapOffer.withAlone(alone: MealSwapFiguresDto?): SwapOffer = if (alone == null) this else copy(
    alone = copy(
        servings = alone.servings,
        after = alone.after.toDomain(),
        otherMeals = alone.otherMeals,
        dayAfter = alone.dayAfter.toDomain(),
        dayAfterCountedCarbs = alone.dayCountedCarbs?.after,
        targetMacros = alone.targetMacros?.toDomain(),
        packsClosed = alone.packs?.closed.orEmpty().map { it.name },
        packsOpened = alone.packs?.opened.orEmpty().map { it.name },
    ),
)

/** An offer a model was asked for: the note and the sentence of the model's pick, or why the engine picked instead. */
fun AiMealSwapPreviewDto.toDomain(planId: String, mealId: String, ask: SwapAsk, seen: List<String>) = SwapOffer(
    planId = planId,
    mealId = mealId,
    ask = ask,
    recipeId = recipe.id,
    recipeTitle = recipe.title,
    servings = servings,
    before = before.toDomain(),
    after = after.toDomain(),
    otherMeals = otherMeals,
    dayBefore = dayBefore.toDomain(),
    dayAfter = dayAfter.toDomain(),
    dayAfterCountedCarbs = dayCountedCarbs?.after,
    calorieTarget = calorieTarget,
    revision = revision,
    seen = seen,
    pick = pick,
    reason = aiMeta.reason.takeIf { pick != null },
    fallbackReason = aiMeta.fallbackReason,
    targetMacros = targetMacros?.toDomain(),
    cooking = cooking?.toDomain(),
    outsideLimits = outsideLimits,
    toppingName = topping?.name,
    packsClosed = packs?.closed.orEmpty().map { it.name },
    packsOpened = packs?.opened.orEmpty().map { it.name },
).withAlone(alone)

fun ShoppingListItemDto.toDomain() = ShoppingItem(
    id = id,
    name = name,
    totalQuantity = totalQuantity,
    toBuyQuantity = toBuyQuantity,
    unit = unit,
    displayUnit = displayUnit,
    atHome = alreadyHaveQuantity,
    purchasedQuantity = purchasedQuantity,
    pantryBestBefore = pantryBestBefore,
    estimatedCalories = estimatedCalories,
    packs = packs?.let { RowPacks(it.count, it.size, it.sizeUnit, it.quantity) },
    checked = checked,
    buyLater = buyLater.map { BuyLater(it.packs, it.from) },
    gramsPerPiece = gramsPerPiece,
    shares = shares.map { ItemShare(it.profileId, it.profile, it.totalQuantity) },
    pantries = pantries.map { RowPantry(it.profileId, it.profile, it.quantity) },
    frozenKept = frozenKept,
    pastInPantry = pastInPantry,
    boughtLooseOn = boughtLooseOn,
    byWeight = byWeight,
)

fun ShoppingListGroupDto.toDomain() = ShoppingGroup(
    category = category,
    items = items.map(ShoppingListItemDto::toDomain),
    estimatedCalories = estimatedCalories,
)

fun ShoppingListDto.toDomain(syncedAt: Long? = null) = ShoppingList(
    id = id,
    planId = planId,
    fromDate = fromDate,
    toDate = toDate,
    groups = groups.map(ShoppingListGroupDto::toDomain),
    totalEstimatedCalories = totalEstimatedCalories,
    stale = stale,
    createdAt = createdAt,
    syncedAt = syncedAt,
    household = household?.let { HouseholdOf(it.id, it.profiles) },
)

fun HouseholdListDto.toDomain(syncedAt: Long? = null) = HouseholdList(
    id = id,
    fromDate = fromDate,
    toDate = toDate,
    parts = parts.map { HouseholdPart(it.listId, it.planId, it.profileId, it.profile, it.fromDate, it.toDate, it.stale) },
    groups = groups.map(ShoppingListGroupDto::toDomain),
    totalEstimatedCalories = totalEstimatedCalories,
    stale = stale,
    syncedAt = syncedAt,
)

private fun PlanThawDto.toDomain() = Thaw(date, mealId, amount)

/** A day's why as the screen says it; a cause of a kind this version does not know is left unsaid, not named as another. */
fun MacrosOffWhyDto.toDomain() = MacrosOffWhy(
    over = over.takeIf { missed != "under" },
    under = under.takeIf { missed != "over" },
    causes = causes.mapNotNull { cause ->
        when (cause.kind) {
            "fixed" -> MacrosOffCause.Fixed(cause.share ?: 0)
            "cookTime" -> MacrosOffCause.CookTime(cause.minutes ?: 0)
            "fewerMeals" -> MacrosOffCause.FewerMeals(cause.count ?: 0)
            "useUp" -> MacrosOffCause.UseUp
            "byHand" -> MacrosOffCause.ByHand(cause.count ?: 0)
            "singleDish" -> MacrosOffCause.SingleDish(cause.slots)
            "noWaste" -> MacrosOffCause.NoWaste
            "repeats" -> MacrosOffCause.Repeats(cause.count ?: 0)
            "proteinKinds" -> MacrosOffCause.ProteinKinds
            "diet" -> MacrosOffCause.Diet
            else -> null
        }
    }.distinct(),
)

/** A meal eaten on its day from another plan of the profile, as the diary and a plan's day show it. */
internal fun EatenInOtherPlanDto.toDomain() = EatenElsewhere(
    DiaryPlanMeal(
        id,
        mealType,
        name,
        recipeId,
        eaten,
        nutrition.calories,
        fromPot,
        topping?.let { DiaryTopping(it.name, it.display.quantity, it.display.unit, it.display.grams) },
    ),
    planId,
    Macros(nutrition.protein, nutrition.fat, nutrition.carbs),
)

/** How a profile's macros are judged, as the API names the kinds. */
fun MacroKindsDto.toDomain() = MacroKinds(protein = protein, fat = fat, carbs = carbs)

/** A food a day takes out of the freezer, as the plan and the reminder say it. */
internal fun ThawFoodDto.toDomain() = ThawFood(
    planId = planId,
    ingredientId = ingredientId,
    name = name,
    unit = unit,
    parcels = parcels.map { ThawParcel(it.parcel, it.profileId, it.amount, it.mealType, it.date, it.out) },
    amount = amount,
    mealTypes = mealTypes,
    later = later?.let { ThawLater(it.amount, it.date, it.mealType) },
    left = left,
)
