// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import java.time.Instant
import java.time.LocalDate

/**
 * Domain models — the app's own representation, decoupled from wire DTOs.
 * Repositories map `data.remote.*Dto` into these; DTOs never reach `ui`.
 * Deliberately leaner than the wire shapes: only what screens render. All
 * nutrition values are backend-computed and rendered as-is (the rule).
 */

data class SessionUser(
    val id: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
    /** The language of the account's mails and of the web application (`en`, `pl`, …); the app follows the phone's. */
    val locale: String,
    /** `kg` | `lb`, or null for the unit of where the phone is. */
    val weightUnit: String? = null,
    /** `none` | `admin` | `byok`: whether the account has a model to ask, and whose. */
    val aiMode: String,
    /** The colour scheme the web set for the account, by the API's name for it ([Palette.wire]). */
    val palette: String = Palette.DEFAULT.wire,
    /** The time zone whose hours the account's reminders keep, as IANA names it; null until a client sends one. */
    val timeZone: String? = null,
)

/** Whether the account signs in with a second step, since when, and how many recovery codes it has left. */
data class SecondFactorState(val enabled: Boolean, val since: Instant?, val recoveryCodesLeft: Int)

/** A secret for an authenticator app: as text, as an `otpauth://` link, and the enrolment its first code is sent with. */
data class SecondFactorSetup(val secret: String, val uri: String, val enrolment: String)

/**
 * A session of the account: what it was opened from ([label], null where that was not said), when
 * it began and was last used, and when it ends at the latest; [current] is this phone's own.
 */
data class AccountSession(
    val id: String,
    val label: String?,
    val startedAt: Instant,
    val lastUsedAt: Instant,
    val endsAt: Instant,
    val current: Boolean,
)

/** The ways an account can have AI, as the API names them. */
object AiModes {
    /** No model is asked: the engine does everything alone. */
    const val NONE = "none"

    /** The operator's provider, within the instance's allowance. */
    const val INSTANCE = "admin"

    /** The account's own providers. */
    const val OWN = "byok"
}

/**
 * Which of OpenRouter's endpoints may serve a request of the account's own OpenRouter key, by what
 * they do with its data, as the API names the choices.
 */
object AiDataPolicies {
    /** Only those that do not train models on it; they may still keep it. The choice until another is made. */
    const val NO_TRAINING = "no_training"

    /** Only those that keep none of it. */
    const val NO_RETENTION = "no_retention"

    /** Any the OpenRouter account's own settings allow. */
    const val ANY = "any"

    /** The choices in the order the form offers them, as the web's does. */
    val ALL = listOf(NO_TRAINING, NO_RETENTION, ANY)
}

/** Whether an account may use the operator's provider, as the API says it, or what it lacks for it. */
object AdminAccess {
    const val GRANTED = "granted"

    /** The operator lets the accounts with a confirmed address use it, and this one's is not. */
    const val EMAIL_UNCONFIRMED = "email_unconfirmed"

    /** The operator lets the accounts it approved use it, and this one it has not. */
    const val NOT_APPROVED = "not_approved"
}

/**
 * What AI the account has: the [mode] it chose (`none` | `admin` | `byok`), and the instance's
 * allowance on the operator's provider: [limit] requests a month for an account, 0 where the
 * operator shares none; [used] in the last thirty days and [remaining] (null where no allowance
 * applies); when a place comes free again ([resetAt], the instance's while [instanceLimitReached]);
 * whether the operator set a provider up ([adminProviderConfigured]); whether the operator lets the
 * account use it ([adminAccess], an [AdminAccess]); and, for an account that is new, until when
 * ([newUntil]), the new accounts sharing a part of the instance's allowance, which they may have
 * used up ([newAccountsLimitReached]).
 */
data class AiStatus(
    val mode: String,
    val limit: Int,
    val used: Int,
    val remaining: Int?,
    val resetAt: Instant?,
    val instanceLimitReached: Boolean,
    val adminProviderConfigured: Boolean,
    val adminAccess: String = AdminAccess.GRANTED,
    val newUntil: Instant? = null,
    val newAccountsLimitReached: Boolean = false,
) {
    /** Whether the operator shares its provider with the accounts it lets use it: there is one, and it gives requests. */
    val shared: Boolean
        get() = adminProviderConfigured && limit > 0

    /** Whether this account may use the operator's provider now. */
    val granted: Boolean
        get() = adminAccess == AdminAccess.GRANTED
}

/**
 * A provider the account set up: which, the model it asks, its place in the order providers are
 * asked in (the lowest first), whether a key is kept for it and whether the instance can still read
 * it, the address of an Ollama server ([baseUrl]), and which of OpenRouter's endpoints may serve its
 * requests ([dataPolicy], one of [AiDataPolicies]; null for another provider and where the instance
 * does not say).
 */
data class AiProviderConfig(
    val id: String,
    val provider: String,
    val model: String,
    val priority: Int,
    val enabled: Boolean,
    val hasKey: Boolean,
    val keyUnreadable: Boolean,
    val baseUrl: String?,
    val dataPolicy: String? = null,
)

/**
 * A provider of the account's own as it is set up: which, the model to ask, its key (every provider
 * but Ollama) or its server's address (Ollama), its place in the order providers are asked in, and
 * which of OpenRouter's endpoints may serve its requests (OpenRouter alone; null for the others).
 */
data class ProviderSetup(
    val provider: String,
    val model: String,
    val apiKey: String?,
    val baseUrl: String?,
    val priority: Int,
    val dataPolicy: String? = null,
)

/**
 * How a provider answered a test: whether it did, the models it lists, and what it said where it did not;
 * and, for OpenRouter under the choice of no retention, the providers of the model that keep no data, by
 * name, or null where that was not asked or could not be read.
 */
data class ConnectionTest(val ok: Boolean, val models: List<String>, val error: String?, val noRetentionProviders: List<String>? = null)

data class Profile(
    val id: String,
    val name: String,
    val dietType: String,
    val mealCount: Int,
    /** The profile's weight in kilograms, the newest it logged: what its calorie target is worked out from. */
    val weightKg: Double,
    /** The weight the profile works towards, in kilograms, or null where it names none. */
    val targetWeightKg: Double?,
    /** The correction of the target the real expenditure brought, kcal a day; null where none is kept. */
    val expenditureCorrectionKcal: Int? = null,
    /** The newest weight came down to the target weight while the pace still loses. */
    val targetWeightReached: Boolean = false,
    /** The day the offer to keep the weight comes back, where it was put off. */
    val targetReachedLaterUntil: java.time.LocalDate? = null,
    /** Whether the profile tracks water: off, the app shows none of its water. */
    val waterTracking: Boolean = true,
    /** The profile keeps the diary alone: the dashboard leaves the planner's cards out. */
    val diaryOnly: Boolean = false,
    /** The profile keeps grams that stand as its targets: the diary says where the weight takes their protein out of bounds. */
    val gramsStand: Boolean = false,
    /** The profile's week has training or rest days: the dashboard says its deficit or surplus is the week's average. */
    val weekHasKinds: Boolean = false,
) {
    /** The offer to keep the weight is due on [today]: the target weight reached, and the offer not put off past today. */
    fun offersToKeep(today: java.time.LocalDate): Boolean =
        targetWeightReached && targetWeightKg != null && targetReachedLaterUntil?.isAfter(today) != true
}

/** The account's profiles as they were last read on this phone, at [readAt] (the phone's milliseconds). */
data class KeptProfiles(val profiles: List<Profile>, val readAt: Long)

/**
 * A profile's figures and choices as its form edits them, in the API's units (cm, kg): what its
 * calorie target is worked out from, and what its plans are made for. An empty one is null.
 */
data class ProfileFigures(
    val name: String,
    val age: Int,
    /** `male` | `female`, or null when not said. */
    val sex: String?,
    val heightCm: Double,
    val weightKg: Double,
    val targetWeightKg: Double?,
    val activityLevel: String,
    val dietType: String,
    /** `0.25` | `0.5` | `0.75` | `1.0` kg a week, or null for none. */
    val weeklyLossTarget: String?,
    val manualCalorieTarget: Int?,
    val mealCount: Int,
    val weightReminderCadence: String,
    /** What the profile aims to drink a day, in ml; null for no target. */
    val waterTargetMl: Int?,
    /** Whether the profile tracks water: off, the app shows none of its water and no reminder to drink comes. */
    val waterTracking: Boolean,
    /** Reminded the day before a dish its plan cooks for two days or two meals. */
    val cookingReminders: Boolean,
    /** Reminded to drink while the day's water falls behind its target. */
    val waterReminders: Boolean,
    /** The split of energy on the `custom` diet, in per cent; null on another. */
    val customMacroSplit: MacroSplit?,
    val allergens: List<String>,
    /**
     * The custom diet's protein in grams a kilogram of the weight, the split then giving fat its share and
     * carbohydrate the rest; null where the split is the way.
     */
    val customProteinPerKg: Double? = null,
    /** The profile keeps the diary alone: the planner's settings out of sight, kept as they are. */
    val diaryOnly: Boolean = false,
    /** Grams that stand as the macro targets, on any diet; null for the diet's targets (on the custom diet its split). */
    val macroGrams: MacroGrams? = null,
    /** How the macro targets are judged and planned for; null for aims alone. */
    val macroKinds: MacroKinds? = null,
    /** The kind of each day of the week, Monday first ([DayKind]); null for a week of usual days. */
    val weekKinds: List<String>? = null,
    /** Reminded in the evening, at [diaryReminderHour], of a day with nothing in its diary and nothing of a plan eaten. */
    val diaryReminders: Boolean = false,
    /** The hour of the evening that reminder comes at ([DIARY_REMINDER_HOURS]), by the account's time zone. */
    val diaryReminderHour: Int = DIARY_REMINDER_DEFAULT_HOUR,
    /** The day the profile wants to weigh [targetWeightKg] by; null where it names none. */
    val targetWeightBy: LocalDate? = null,
    /** Whether the diary shows each meal's share of the day on a day no plan holds. */
    val mealShares: Boolean = false,
)

/** The kinds of day a profile's week and a day of the diary may have: how much of the week's energy each takes. */
object DayKind {
    const val NORMAL = "normal"
    const val REST = "rest"
    const val TRAINING = "training"

    /** The kinds, in the order the API lists them. */
    val ALL = listOf(NORMAL, REST, TRAINING)
}

/**
 * How a profile's protein, fat and carbohydrate are judged and planned for: each the aim it is (`aim`), protein as a
 * least (`least`: a day under it is short of it), fat and carbohydrate as a most (`most`: a day over it is over it). On
 * keto and low-carb with the diet's targets the band rules carbohydrate, whatever its kind.
 */
data class MacroKinds(val protein: String = AIM, val fat: String = AIM, val carbs: String = AIM) {
    /** Every target an aim: what a profile without kinds has. */
    val aims: Boolean get() = protein == AIM && fat == AIM && carbs == AIM

    companion object {
        const val AIM = "aim"
        const val LEAST = "least"
        const val MOST = "most"
    }
}

data class MacroSplit(val protein: Int, val fat: Int, val carbs: Int)

/** What a profile would rather not have, beyond its allergens, and how often a meal may come back. */
data class ProfilePreferences(
    val favoriteIngredientIds: List<String>,
    val excludedIngredientIds: List<String>,
    val dislikedIngredientIds: List<String>,
    val preferredCuisines: List<String>,
    val maxConsecutiveDaysSameMeal: Int,
    val maxTimesPerWeekSameMeal: Int,
    /** The most meals of a day, and of any seven days of a plan, with the same kind of protein; null for no limit. */
    val maxMealsPerDaySameKind: Int?,
    val maxMealsPerWeekSameKind: Int?,
    /** The kinds of protein held to numbers of their own. */
    val kindLimits: List<KindLimit>,
    val inventoryBiasResetEvery: Int,
    /** The limits of fibre, sugars, salt and saturated fat a day of a plan or of the diary is noted against. */
    val labelLimits: LabelLimits = LabelLimits(),
    /** Breakfasts without meat or fish: what the form of a new plan starts from. */
    val meatlessBreakfasts: Boolean = false,
    /** Sweet breakfasts, the same way: they have neither meat nor fish, and what is kept above says nothing meanwhile. */
    val sweetBreakfasts: Boolean = false,
) {
    val limits: PlanLimits
        get() = PlanLimits(
            maxConsecutiveDaysSameMeal = maxConsecutiveDaysSameMeal,
            maxTimesPerWeekSameMeal = maxTimesPerWeekSameMeal,
            maxMealsPerDaySameKind = maxMealsPerDaySameKind,
            maxMealsPerWeekSameKind = maxMealsPerWeekSameKind,
            kindLimits = kindLimits,
            inventoryBiasResetEvery = inventoryBiasResetEvery,
        )

    fun with(limits: PlanLimits) = copy(
        maxConsecutiveDaysSameMeal = limits.maxConsecutiveDaysSameMeal,
        maxTimesPerWeekSameMeal = limits.maxTimesPerWeekSameMeal,
        maxMealsPerDaySameKind = limits.maxMealsPerDaySameKind,
        maxMealsPerWeekSameKind = limits.maxMealsPerWeekSameKind,
        kindLimits = limits.kindLimits,
        inventoryBiasResetEvery = limits.inventoryBiasResetEvery,
    )
}

/**
 * A kind of protein (`chicken`, `fish`, `eggs` …) held to numbers of its own, for a day, for seven
 * days or both; a number it leaves out, null, is the profile's own for every kind.
 */
data class KindLimit(val kind: String, val perDay: Int?, val perWeek: Int?)

/** A change of some of a profile's preferences: what is set replaces what was there, and the rest stays. */
data class PreferencesChange(
    val allergens: List<String>? = null,
    val favoriteIngredientIds: List<String>? = null,
    val excludedIngredientIds: List<String>? = null,
    val dislikedIngredientIds: List<String>? = null,
    val preferredCuisines: List<String>? = null,
    val meatlessBreakfasts: Boolean? = null,
    val sweetBreakfasts: Boolean? = null,
)

/**
 * How often a plan may repeat itself: the same recipe on days in a row and in any seven days, the
 * same kind of protein in the meals of a day and of any seven days (null: no limit, and the kinds
 * held to numbers of their own), and after how many plans that leaned on the pantry the next one
 * does not (0: never).
 */
data class PlanLimits(
    val maxConsecutiveDaysSameMeal: Int,
    val maxTimesPerWeekSameMeal: Int,
    val maxMealsPerDaySameKind: Int?,
    val maxMealsPerWeekSameKind: Int?,
    val kindLimits: List<KindLimit>,
    val inventoryBiasResetEvery: Int,
)

/** A profile as it is kept: its figures and its preferences. */
data class ProfileDetails(
    val id: String,
    val figures: ProfileFigures,
    val preferences: ProfilePreferences,
    /** The correction of the target the real expenditure brought, kcal a day; null where none is kept. */
    val expenditureCorrectionKcal: Int? = null,
)

/** What a calorie target is worked out from: the parts of a profile the API's engine reads. */
data class CalorieQuestion(
    val age: Int,
    val sex: String?,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: String,
    val dietType: String,
    val customMacroSplit: MacroSplit?,
    val weeklyLossTarget: String?,
    val manualCalorieTarget: Int?,
    val customProteinPerKg: Double? = null,
    /** Grams that stand, where they set the targets: the target is what they come to, or the one typed beside them. */
    val macroGrams: MacroGrams? = null,
)

/** What figures come to: their calculation, and the same body at each pace of loss, slowest first. */
data class CaloriePreview(val calculation: CalorieTarget, val paces: List<CalorieTarget>)

/** An ingredient of the catalogue, as a picker offers it. */
data class IngredientChoice(
    val id: String,
    val name: String,
    val category: String,
    /** The ids of the foods of its kin: offered beside it where it is added to the foods to avoid or not liked. */
    val kin: List<String> = emptyList(),
)

data class Nutrition(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    /** On what a day aims at, as [Macros] has it. */
    val carbsFloor: Double? = null,
    /** On a profile's target, the fat of a day whose carbohydrate is at [carbsFloor] (`MacrosDto.fatCeiling`). */
    val fatCeiling: Double? = null,
)

/**
 * Grams of protein, fat and carbohydrate: what a plan or a day aims at under its diet's split. On a
 * diet whose carbohydrate is a ceiling (low-carb, keto) [carbsFloor] is the least the diet holds a day
 * to and [carbs] the ceiling, and fat is what protein and the day's carbohydrate leave; null elsewhere.
 */
data class Macros(val protein: Double, val fat: Double, val carbs: Double, val carbsFloor: Double? = null)

/** What a model had to do with a meal: it chose the meal's recipe (and may have said why), or it wrote or changed the recipe. */
sealed interface ModelPart {
    data class Picked(val reason: String?) : ModelPart
    data object Written : ModelPart
    data object Changed : ModelPart
}

/**
 * A named diet's protein held for the body, as the API's engine holds it: raised to the body's least ([lifted]) or held
 * at its most, [grams] a day, [perKg] for each kilogram of the body's own weight ([onRealWeight]) or of the weight at a
 * BMI of 25.
 */
data class ProteinHeld(val lifted: Boolean, val grams: Int, val perKg: Double, val onRealWeight: Boolean)

/**
 * What grams that stand come to: [calories], how far the day's target stands from it ([difference]: a target typed beside
 * them, or the maintenance a body planned no loss is held at; 0 where the grams are the target), and their protein per
 * kilogram of the present weight ([proteinPerKg]), [proteinOutside] where that is past what a profile may set
 * (`under` | `over`): the grams stand all the same.
 */
data class GramsCome(val calories: Int, val difference: Int, val proteinPerKg: Double, val proteinOutside: String?)

data class CalorieTarget(
    val bmr: Double,
    val maintenance: Double,
    /** kcal/day subtracted from maintenance — engine-computed, rendered as-is. */
    val dailyDeficit: Double,
    /** What that deficit loses at first, in kilograms a week; the engine's figure, said as it is. */
    val weeklyLossKg: Double = 0.0,
    /** The pace chosen, in kilograms a week as the API names it ("0.5"); none for keeping the weight. */
    val weeklyLossTarget: String? = null,
    /** What the pace asks for as it counts, before any other limit: from 65 a faster pace counts as half a kilogram. */
    val requestedDeficit: Double,
    val dailyTarget: Double,
    val targetMacros: Nutrition,
    /** `calculated` | `manual_override` — lets the UI explain the number. */
    val source: String,
    /** The lowest a calculated target goes for the profile. */
    val safetyFloor: Double,
    val safetyFloorApplied: Boolean,
    val deficitCapped: Boolean,
    /** From 65 the pace chosen is one of the two faster ones, and counts as 0.5 kg a week. */
    val paceHeldForAge: Boolean = false,
    val maintenanceUnderFloor: Boolean,
    /** No loss is planned for a body under 18 or underweight: the target is maintenance. */
    val goalHeld: Boolean,
    /** A correction from the real expenditure would take the target lower than the engine lets it go, and it is held there. */
    val correctionHeld: Boolean = false,
    /** The least a target this body types may be: 1200 kcal, or its maintenance where that is lower. */
    val leastTypedTarget: Double = 1200.0,
    /** `minor` | `underweight` | `older` | `below_floor` | `below_bmr` | `low_target`. */
    val warnings: List<String>,
    /** The custom diet's protein per kilogram went past a limit of a split at this weight and target, and is held there. */
    val customSplitHeld: Boolean = false,
    /** A named diet's protein held for the body; null where the diet's share stands, and on the custom diet. */
    val proteinHeld: ProteinHeld? = null,
    /** What grams that stand come to; null for a profile without them. */
    val grams: GramsCome? = null,
) {
    /**
     * Why the loss this target was asked for is a risk, of the API's warnings: under 18, underweight,
     * both or neither. None where no loss is asked for: no pace, or a target of one's own that is
     * not under maintenance. No loss is planned for such a body: the goal is held at maintenance
     * (`goalHeld`).
     */
    val lossRisks: List<String>
        get() {
            val asksForLoss = if (source == "calculated") requestedDeficit > 0 else goalHeld || dailyTarget < maintenance
            return if (asksForLoss) warnings.filter { it == "minor" || it == "underweight" } else emptyList()
        }
}

/** A notification of one of the account's profiles: what it is about, and when it was made. */
data class AccountNotification(val id: String, val profileId: String, val about: NotificationAbout, val createdAt: Instant)

/** What a meal takes out of the freezer, as a reminder says it: [amount] in [unit] (`g` | `ml`), at [mealType] where it is the profile's own meal. */
data class ThawAhead(val name: String, val amount: Int, val unit: String, val mealType: String?)

sealed interface NotificationAbout {
    /** Time to log a weight: [daysSinceLastEntry] since the last one, none where nothing is logged yet. */
    data class WeightReminder(val daysSinceLastEntry: Int?) : NotificationAbout

    /** Ingredients or recipes the profile had marked left the catalogue: its preferences are to be looked at again. */
    data object PreferencesReview : NotificationAbout

    /** A product of the account's own the instance accepted into its base. */
    data class ProductAccepted(val name: String) : NotificationAbout

    /** A product of the account's own its reviewers turned down, with what they said. */
    data class ProductRejected(val name: String, val reason: String) : NotificationAbout

    /** An accepted product the administrator withdrew from the base, with what they said: it is the account's again. */
    data class ProductWithdrawn(val name: String, val reason: String) : NotificationAbout

    /** A product of the account's own gave way to what [fromOpenFoodFacts] or the instance's base knows of its code. */
    data class ProductReplaced(val name: String, val fromOpenFoodFacts: Boolean) : NotificationAbout

    /** Time to drink: what the profile's [day] held ([ml]) against its [target] when the reminder was made. */
    data class WaterReminder(val day: java.time.LocalDate, val ml: Int, val target: Int) : NotificationAbout

    /** Time to write the day down: by the evening of [day], nothing was written in the profile's diary, nor a meal of a plan eaten. */
    data class DiaryReminder(val day: java.time.LocalDate) : NotificationAbout

    /**
     * The dishes a plan of the profile cooks ahead on [date], each with what else it covers, and what the meals of
     * [date] take out of the freezer ([thaw]), taken out the evening before.
     */
    data class CookingReminder(
        val date: java.time.LocalDate,
        val dishes: List<CookedAhead>,
        val thaw: List<ThawAhead> = emptyList(),
        /** The same food by food, with its packages: what the reminder words and answers; none on one made before it was said. */
        val foods: List<ThawFood> = emptyList(),
    ) : NotificationAbout

    /** A kind this version of the app does not know, named as the API names it. */
    data class Other(val type: String) : NotificationAbout
}

/** A dish cooked once for later as well: its title, and what else it covers, a meal ([alsoMealType]) of the day [alsoDate]. */
data class CookedAhead(val dish: String, val alsoDate: java.time.LocalDate, val alsoMealType: String)

/** One scheduled meal. [name] is the recipe title or the custom-meal name. */
data class Meal(
    val id: String,
    /** Meal slot: `breakfast`, `lunch`, `dinner`, `snack`, `second_breakfast`. */
    val slot: String,
    val name: String,
    val recipeId: String?,
    val servings: Double,
    val eaten: Boolean,
    /** Off the plan's diet type (swapped-in favourite) — render the chip. */
    val offDiet: Boolean,
    val nutrition: Nutrition,
    /** What the meal takes of each ingredient, as planned; empty for a meal of the user's own. */
    val lines: List<MealLine>,
    /** The allergens of the meal's recipe. */
    val allergens: List<String>,
    /**
     * What the profile has ruled out since the meal was planned (`allergen` | `excluded_ingredient` | `avoided`), that
     * the dish does not fit the diet the profile has now (`diet`), or that a breakfast with meat or fish was chosen by
     * hand in a plan of breakfasts without them, or a savoury one in a plan of sweet breakfasts (`meat_at_breakfast`,
     * `savoury_breakfast`: [CHOSEN_BY_HAND]).
     */
    val conflicts: List<String>,
    /** The names of the meal's ingredients the profile would rather not eat. */
    val disliked: List<String>,
    /** A meal of the user's own, with the macros they typed; [name] is empty where they gave it none. */
    val custom: Boolean,
    /** The multiplier a rebalance gave the meal; 1 where none did. */
    val quantityScale: Double,
    /** In a plan made for cooking ahead: `cook` on the meal cooked for the next one too, `cooked` on the one eaten from it. */
    val cookAhead: String?,
    /** What a model had to do with the meal, if anything. */
    val byModel: ModelPart?,
    /** The limits the meal went outside of when it was planned, because no recipe was left inside them. */
    val outsideLimits: List<String>,
    /** For this meal on the plan's diet the profile left one recipe to choose from. */
    val onlyRecipe: Boolean,
    /** Made again with its day, it got the recipe it held: the profile and the plan's limits left it no other. */
    val sameAgain: Boolean = false,
    /** The other meals of its cooking and what all of them together take; null where it is cooked for itself. */
    val cooking: MealCooking? = null,
    /** A macronutrient of a meal of one's own was left out and estimated. */
    val estimated: Boolean = false,
    /** The steps of its recipe, as written: what it takes to cook the meal is on the phone with the plan. */
    val steps: List<String> = emptyList(),
    /** The servings its recipe gives its amounts for. */
    val recipeServings: Int? = null,
    /** Fibre, sugars, salt and saturated fat of the meal as it is eaten; none for a meal of one's own. */
    val label: LabelTotals? = null,
    /** Where its recipe is from, where it was taken in from elsewhere: said with the recipe when it is sent to somebody. */
    val recipeSource: RecipeSource? = null,
    /** A model wrote its recipe or had a part in it, whoever chose it for the meal: said with the recipe when it is sent. */
    val recipeByModel: Boolean = false,
    /** A meal of a joint plan both people eat, each a portion of their own; null for a meal of this plan alone. */
    val shared: SharedMeal? = null,
    /** A leftover: what was left of another meal, eaten here; null for every other meal. */
    val leftover: LeftoverOf? = null,
    /** Where what was left of this meal is eaten; null where nothing of it was carried. */
    val carriedTo: CarriedTo? = null,
    /** Whether what is left of it can go to the next day: null where not at all; `ok`, `no_day`, `skipped` or `no_meal`. */
    val leftoverOffer: String? = null,
    /** What is put on this person's plate beside a dish both eat; null where nothing is. Not in [nutrition]. */
    val topping: MealTopping? = null,
    /** The pot cooked already the meal is eaten from, not eaten itself; null for every other meal. */
    val pot: Pot? = null,
    /** Whether its portion is locked: no sizing of its day changes it until it is unlocked. */
    val portionHeld: Boolean = false,
    /** What is drawn for its dish, as its recipe says it; null for a meal of one's own, and from an older instance. */
    val dish: String? = null,
)

/** Where a meal's rest is eaten; [fromPot] where it is the rest of the meal's pot, beside a portion that stays its own. */
data class CarriedTo(val date: String, val slot: String, val fromPot: Boolean = false)

/**
 * The pot cooked already a meal is eaten from: what it holds for the meal ([cooked]) and what the meal's portion leaves
 * in it ([rest]), in servings as eaten; [held] where it holds a portion its day would make bigger; [offer] where the
 * rest could go (`ok`, `no_day`, `skipped`, `no_meal`), null where nothing is left or it went already.
 */
data class Pot(val cooked: Double, val rest: Double, val held: Boolean, val offer: String?)

/** A topping on one person's plate: its food and amount ([line]), and what it holds. */
data class MealTopping(val line: MealLine, val nutrition: Nutrition)

/** The meal a leftover was left of, by its day and time of day; [undoable] while the leftover is not eaten. */
data class LeftoverOf(val date: String, val slot: String, val undoable: Boolean)

/** A portion of a meal: its servings as eaten and its kcal. */
data class Portion(val servings: Double, val calories: Double)

/** A meal of the next day a leftover may take the place of. */
data class LeftoverPlace(
    val slot: String,
    val name: String,
    val calories: Double,
    /** The other person of a joint plan the meal is shared with: given a leftover for one, it stays theirs alone. */
    val sharedWith: String?,
    val cookAhead: String?,
    val cookedWith: List<CookedPlace>,
)

/** Of a shared meal, the other person's side of a leftover for both: whether they marked theirs eaten, and the times of day they can take one. */
data class LeftoverOther(val profileName: String, val eaten: Boolean, val portion: Portion, val places: List<String>)

/** Where what is left of a meal can go: the next day, of [planId], and the meals of it a leftover may replace. */
data class LeftoverOffer(
    val planId: String,
    val date: String,
    val portion: Portion,
    val places: List<LeftoverPlace>,
    val other: LeftoverOther?,
)

/** The other person's meal of a shared meal, as their plan holds it: its servings as eaten, its kcal and its lines. */
data class OtherPortion(
    val mealId: String,
    val planId: String,
    val profileName: String,
    val servings: Double,
    val calories: Double,
    val eaten: Boolean,
    /** What their portion takes of each ingredient, on their own plate. */
    val lines: List<MealLine> = emptyList(),
)

/**
 * What a meal of a joint plan shares with the other plan: the other person's portion, and the lines
 * of the whole pot, both portions (both cookings where the dish is cooked ahead). [apart]: each
 * portion is cooked on its own; otherwise in one pot, split by weight.
 */
data class SharedMeal(val id: String, val apart: Boolean, val with: OtherPortion, val pot: List<MealLine>)

/** The plan of the other profile a plan was made together with. */
data class JointPlan(
    val planId: String,
    val profileId: String,
    val profileName: String,
    /** The dishes both eat are cooked each portion apart: the plan's own setting, which a dish shared from now takes. */
    val cookApart: Boolean = false,
)

/** Another meal of a meal's cooking: of which day and time of day, and whether it was eaten. */
data class CookedPlace(val mealId: String, val date: String, val slot: String, val eaten: Boolean)

/** The other meals a dish is cooked with, the first the one it is cooked at where this is eaten from it, and what all of them take. */
data class MealCooking(val with: List<CookedPlace>, val lines: List<MealLine>)

/** A meal named by its day and time of day. */
data class MealPlace(val date: String, val slot: String)

/** What a change of a dish does to the other meals of its cooking: those that take the new dish, and those that stay as they are. */
data class CookingChange(val changes: List<MealPlace>, val stays: List<MealPlace>)

/** A line of a meal: an ingredient and its amount as the server rounds it and names its unit. */
data class MealLine(
    val ingredientId: String,
    val name: String,
    val quantity: Double,
    /** `g` | `ml` | `piece` | `slice` | `clove` | `handful`. */
    val unit: String,
    /** What the amount weighs, where it is shown in pieces of some kind. */
    val grams: Double? = null,
    /** What the recipe says of the line: "diced", "to taste". */
    val note: String? = null,
    /** Of the amount, what is the rest of a pack the meal finishes in a plan that wastes less, as it is shown. */
    val rest: LineAmount? = null,
    /**
     * Of a person's own plate of a dish both people of a joint plan eat: how much of the ingredient it holds
     * against the recipe's proportion; null where it is the recipe's.
     */
    val share: Double? = null,
    /** The amount exactly, in the unit of the recipe's line, unrounded: what a split goes by. */
    val exact: Double = quantity,
)

/** An amount as the server rounds it and names its unit. */
data class LineAmount(
    val quantity: Double,
    /** `g` | `ml` | `piece` | `slice` | `clove` | `handful`. */
    val unit: String,
    /** What the amount weighs, where it is shown in pieces of some kind. */
    val grams: Double? = null,
)

data class PlanDay(
    val id: String,
    /** ISO date (yyyy-MM-dd). */
    val date: String,
    val meals: List<Meal>,
    val nutrition: Nutrition,
    /** Its carbohydrate as its diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val countedCarbs: Double? = null,
    val calorieTarget: Double,
    /** Signed; positive = over budget. */
    val calorieDelta: Double,
    val skipped: Boolean,
    /** `over` | `under` when the day is outside a tenth either side of its target; null inside it. */
    val offTarget: String?,
    /** Sizing the day again would give a meal another portion, as the server works it out. */
    val resizes: Boolean = true,
    /** A target somebody typed puts the day under the lowest a calculated plan goes. */
    val belowSafetyFloor: Boolean,
    /** What the day holds is far from the share of macronutrients it aims at. */
    val macrosOff: Boolean = false,
    /** Of a day [macrosOff]: what it holds too much and too little of, and what makes it so. */
    val macrosOffWhy: MacrosOffWhy? = null,
    /** More than a fifth less protein than the day aims at, which its split does not show. */
    val proteinShort: Boolean = false,
    /** What the day aims at in grams under the diet's split. */
    val targetMacros: Macros,
    /** How the day's macros are judged: the kinds of the profile in force on the day; null for aims alone. */
    val macroKinds: MacroKinds? = null,
    /** The recipe each meal of the day was locked to when the plan was made, by meal. */
    val locks: Map<String, String>,
    /** What the day is set to; null from an instance whose days have no settings to change. */
    val settings: DaySettings? = null,
    /** A shopping list of the plan covers the day: a change of its meals puts the list out of date. */
    val listed: Boolean = false,
    /** What the diary adds to the day, counted in [nutrition]; null where nothing is written for it. */
    val diary: DayDiary? = null,
    /** Fibre, sugars, salt and saturated fat of the day; none from an instance that does not give them. */
    val label: LabelTotals? = null,
    /** The limits of the profile the day crosses. */
    val labelNotes: List<LabelLimitNote> = emptyList(),
) {
    /** Whether it holds the portion of a meal a sizing could otherwise move ("Zablokuj porcję"). */
    val holdsPortions: Boolean
        get() = meals.any { it.portionHeld && !it.eaten && !it.custom && it.leftover == null }
}

/** What the diary adds to a day of a plan: how many entries, what they come to, and the entries, the first written first. */
data class DayDiary(
    val entries: Int,
    val nutrition: Nutrition,
    val items: List<DiaryEntry> = emptyList(),
    /** What was eaten on the day from the profile's other plans, counted in [nutrition]. */
    val otherPlans: List<EatenElsewhere> = emptyList(),
)

/**
 * What a day of a running plan is set to: its kind ([dayType] `normal` | `rest` | `training`),
 * whether it is skipped, how many meals it has, a target of its own, the most minutes a recipe may
 * take, and whether it uses up what the pantry has to use up.
 */
data class DaySettings(
    val dayType: String = "normal",
    val skip: Boolean = false,
    val mealCount: Int,
    val calorieTarget: Int? = null,
    val cookTimeMinutes: Int? = null,
    val useUpBy: Boolean = false,
)

/** What a change of a day's settings does to one of its meals: [fate] `stays` | `resized` | `redrawn` | `removed`, and [because] where there is more to it than the day's new target. */
data class MealFate(val mealId: String, val slot: String, val fate: String, val because: String?, val portion: FatePortion? = null)

/** The portion of a dish a change of its day resizes, now and after the change: servings of its recipe, and their kcal. */
data class FatePortion(val servingsNow: Double, val servingsThen: Double, val kcalNow: Double, val kcalThen: Double)

/**
 * What a change of a day's settings would do, as the API works it out before anything is written:
 * the day's target now and after, what it then aims at, each meal's fate, the meals the day gains,
 * what the day would hold where no recipe is drawn and whether that fits the target, and whether a
 * shopping list goes out of date. [revision] goes back with the change.
 */
data class DaySettingsPreview(
    val revision: Int,
    val targetNow: Double,
    val targetThen: Double,
    val macrosThen: Macros,
    val belowSafetyFloor: Boolean,
    val meals: List<MealFate>,
    val added: List<String>,
    val dayCalories: Double?,
    val fits: Boolean?,
    val listOutOfDate: Boolean,
    val unchanged: Boolean,
    val cooking: CookingChange? = null,
    /** The week of the day; null where no day of it shares it. */
    val week: DaySettingsWeek? = null,
    /** What the day falls short of its new target by, where its dishes cannot grow enough; null where it is not short. */
    val short: DayShort? = null,
)

/**
 * What a day falls short of its new target by, in kcal, and what spreading it over the next days of the plan does:
 * how many days take part, what they take inside their windows, what is left, whether a shopping list covers one of
 * them, and, where none takes part, why ([none]): `last_day` (the plan ends with this day), `skipped` (its days after
 * it are all skipped) or `full` (they are at the top of their windows already).
 */
data class DayShort(val kcal: Double, val days: Int, val takes: Double, val left: Double, val listOutOfDate: Boolean, val none: String? = null)

/**
 * The week of the day a change of settings is for: what its days aim at on average now, with the change
 * of this day alone and with the week evened out as well, against the plan's [target]; the pace each
 * comes to in kilograms a week (less than nought for a gain); whether the change alone leaves the week
 * off its target ([unevenAlone]); the target the day gets in an evened week, and how many other days
 * evening it out changes.
 */
data class DaySettingsWeek(
    val target: Double,
    val averageNow: Double,
    val averageAlone: Double,
    val averageEvened: Double,
    val paceNow: Double,
    val paceAlone: Double,
    val paceEvened: Double,
    val unevenAlone: Boolean,
    val evenedTarget: Double,
    val otherDays: Int,
    /** A shopping list of the plan covers one of the other days evening the week out changes. */
    val listOutOfDate: Boolean = false,
)

/**
 * A week of a plan: seven of its days from its first. The kinds of day move calories between its days,
 * and they aim at the plan's [target] on average; a change of one day alone can leave the [average] off
 * it, and then [uneven] says so while days from today on can still bring it back.
 */
data class PlanWeek(
    val from: String,
    val to: String,
    val target: Double,
    val average: Double?,
    val uneven: Boolean,
    /** A shopping list of the plan covers a day of the week that evening it out can change. */
    val listOutOfDate: Boolean = false,
)

/** The profile's target now ([profileTarget]), and the one a running plan counts ([planTarget]), kcal a day. */
data class TargetMoved(val profileTarget: Int, val planTarget: Int)

/** The profile's diet now, and the one a running plan was made for. */
data class DietMoved(val profileDiet: String, val planDiet: String)

/** The profile's number of meals a day now, and the one a running plan was made for. */
data class MealCountMoved(val profileCount: Int, val planCount: Int)

data class MealPlan(
    val id: String,
    val profileId: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String,
    val days: List<PlanDay>,
    val averageDailyNutrition: Nutrition,
    /** The same day's carbohydrate as the plan's diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val averageCountedCarbs: Double? = null,
    /** What a day of the plan holds on average of fibre, sugars, salt and saturated fat; null where the API does not say. */
    val averageLabel: LabelTotals? = null,
    /** Its weeks, the first first. */
    val weeks: List<PlanWeek> = emptyList(),
    /** Epoch millis of the cache row this came from; null when fresh off the network. */
    val syncedAt: Long?,
    /** What a day of the plan aims at on average, in grams. */
    val targetMacros: Macros,
    /** How the plan's macros are judged: the kinds of its profile now; null for aims alone. */
    val macroKinds: MacroKinds? = null,
    /** 0-1: the share of the plan's ingredients that more than one of its recipes uses. */
    val ingredientReuse: Double,
    /** What the menu buys and uses of the packs that do not keep once opened. */
    val packs: PlanPacks,
    /** Parts of the plan were chosen with a model's help. */
    val byModel: Boolean,
    /** The limits the plan was let go outside of, in the order they give way. */
    val mayGiveWay: List<String>,
    /** What the pantry had to do with the choice of recipes: `counted` | `left_out` | `unused` | `empty` | `not_asked`; null on a plan from before it was kept. */
    val pantry: String?,
    /** How many times the plan has been changed; a change made from an older one is refused. */
    val revision: Int,
    /** Where the plan's average day stands against its calories: `over` | `under` outside a tenth; null inside it. */
    val averageOff: String? = null,
    /** Its average macronutrients are far from the share aimed at. */
    val averageMacrosOff: Boolean = false,
    /** It was made for cooking ahead. */
    val cooksAhead: Boolean = false,
    /** It was made to waste less: leaning much harder on the pantry and on finishing the packs. */
    val lessWaste: Boolean = false,
    /** It was made to waste nothing: every opened pack used within days, recipes repeated more often; [lessWaste] as well. */
    val noWaste: Boolean = false,
    /** The diet the plan names itself; null where it follows its profile's, also when it is made again. */
    val ownDiet: String? = null,
    /** A running plan whose profile's target moved since it was made: both targets; null otherwise. */
    val targetMoved: TargetMoved? = null,
    /**
     * A running plan whose profile's split moved since it was made: on the custom diet its split or protein per
     * kilogram, on a named diet the grams of protein held for the body, by five or more.
     */
    val splitMoved: Boolean = false,
    /** A running plan made for a diet its profile has no more: both diets; null otherwise. */
    val dietMoved: DietMoved? = null,
    /** A running plan made for another number of meals a day than its profile has now: both numbers; null otherwise. */
    val mealCountMoved: MealCountMoved? = null,
    /** A running plan whose profile's week now gives a day from today another kind: "Przyjmij od dziś" takes it. */
    val weekMoved: Boolean = false,
    /** The plan of the other profile this one was made together with; null for a plan of one person. */
    val joint: JointPlan? = null,
    /** Of a joint plan, the times of day both have that are planned apart: no dish both may be given was left. */
    val apart: List<String> = emptyList(),
    /** Of a joint plan, breakfast is each person's own because one of the two alone has sweet breakfasts. */
    val breakfastsApart: Boolean = false,
    /**
     * Of a plan a change answered with as it left it (a day's settings, a week evened, a target taken, days made again,
     * a day's variant, a favourite set): what the change did to the lists and the freezer; null on a plan only read.
     */
    val effects: PlanEffects? = null,
    /** Of a plan a change answered with: the change taken back whole ("Cofnij zmianę"), where it is one; null otherwise. */
    val undo: ChangeUndo? = null,
) {
    /** The meals that hold something the profile has ruled out since the plan was made; a meal chosen by hand is no fault. */
    val conflicts: Int
        get() = days.sumOf { day -> day.meals.count { meal -> meal.conflicts.any { it != "diet" && it !in CHOSEN_BY_HAND } } }
}

/**
 * A conflict of a meal that is the user's own choice, not something ruled out since: a breakfast set by hand that is
 * not what the plan holds its breakfasts to, one with meat or fish, or a savoury one where they are sweet. It is said
 * quietly, and counts for nothing to check.
 */
val CHOSEN_BY_HAND: Set<String> = setOf("meat_at_breakfast", "savoury_breakfast")

/**
 * What a change of a plan did to the servings of its meals to keep the day, or the week, on its
 * target: each meal scaled, from what to what, what the day held before and after, whether the day
 * is still outside its window ([bestEffort]), and what the week could not take back, in kcal (over
 * where it is above nought).
 */
data class Rebalance(
    /** `day` | `plan`. */
    val scope: String,
    val bestEffort: Boolean,
    val changes: List<ScaleChange>,
    val unabsorbedKcal: Double,
    val caloriesBefore: Double,
    val caloriesAfter: Double,
)

/** A meal's servings scaled by a rebalance: [before] and [after] are its scales. */
data class ScaleChange(val mealId: String, val before: Double, val after: Double)

/**
 * A plan as a change left it, what the change rebalanced, if it did, and why the engine stood in for
 * a model where one was asked to do part of the change ([fallbackReason]). [worded]: a model worded
 * the text of the recipe a substitution made.
 */
data class Rebalanced(
    val plan: MealPlan,
    val rebalance: Rebalance?,
    val fallbackReason: String?,
    val worded: Boolean = false,
    /** What the change did to the shopping lists and the freezer; null where it did nothing to them. */
    val effects: PlanEffects? = null,
    /** The change taken back whole, where it is one: its card offers that, not its portions alone. */
    val undo: ChangeUndo? = null,
)

/** "Cofnij zmianę" of a change's card: the day of its own whose history takes it back whole, and that day's event of it. */
data class ChangeUndo(val dayId: String, val eventId: String)

/** A shopping list a change of a plan made stop matching its plan, of [profileId]'s plan [planId] (yyyy-MM-dd days). */
data class EffectList(
    val id: String,
    val planId: String,
    val profileId: String,
    val fromDate: String,
    val toDate: String,
    /** A part of a household's list. */
    val householdId: String?,
)

/**
 * What a change of a plan did beside its portions: the [lists] that stopped matching their plans, and
 * the days from today on whose note of what to take out of the freezer ([thaw]) or to put in it
 * ([freeze]) it changed.
 */
data class PlanEffects(val lists: List<EffectList>, val thaw: List<String>, val freeze: List<String>) {
    /** Whether it says anything at all: a card that does stays until it is put away. */
    val told: Boolean get() = lists.isNotEmpty() || thaw.isNotEmpty() || freeze.isNotEmpty()
}

/** A meal as a change of its day found it or left it: its dish ([name] null for a recipe gone), servings as eaten, kcal. */
data class DayEventMealState(val name: String?, val servings: Double, val calories: Int, val eaten: Boolean, val leftover: Boolean)

/** A meal a change of its day moved: null [before] where it came with the change, null [after] where it left with it. */
data class DayEventMeal(val mealId: String, val mealType: String, val before: DayEventMealState?, val after: DayEventMealState?)

/**
 * A change of a plan's day, as its history tells it: when, what made it ([cause], as the contract names
 * it), whether the user changed this day ([own]) or a change of the days [from] moved it, the meals it
 * moved, the day's target before and after where it moved, the user's choice of the day's portions
 * before and after where it made or ended one, and what it did to the lists and the freezer.
 */
data class DayEvent(
    val id: String,
    val at: String,
    val cause: String,
    val own: Boolean,
    val from: List<String>,
    val meals: List<DayEventMeal>,
    val target: Pair<Int, Int>?,
    val choice: Pair<String?, String?>?,
    val effects: PlanEffects,
)

/**
 * What takes back a day's last change: the whole change ([change], by its event [eventId]), its swap's own undo ([swap])
 * or its portions put back ([restore]).
 */
data class DayEventUndo(
    val swap: Boolean,
    val change: Boolean,
    val eventId: String,
    val restore: List<ScaleChange>,
    val alsoDays: List<String>,
)

/** What no sizing of a day moves: [heldMeals] are the meals whose portions the user holds ("Zablokuj porcję"). */
data class DayHolds(
    val ownMeals: List<String>,
    val eatenMeals: List<String>,
    val leftovers: List<String>,
    val rests: List<String>,
    val diaryEntries: Int,
    val heldMeals: List<String>,
)

/**
 * A day of a plan and its changes ("Historia dnia"): the plan's [revision] as read, when a spread over the rest of
 * the plan gave the day its portions, the user's own choice of them ([spreadAt]), what no sizing moves, the changes the
 * latest first, and the undo of the last where it is offered.
 */
data class DayHistory(
    val planId: String,
    val dayId: String,
    val date: String,
    val revision: Int,
    val spreadAt: String?,
    val holds: DayHolds,
    val events: List<DayEvent>,
    val undo: DayEventUndo?,
)

/**
 * A substitution of one ingredient of a meal for another: in [mealId] of [planId], the line of
 * [fromIngredientId] takes [toIngredientId]; a model rewords the text where [rewriteWithAi], a
 * substitution that moves what a serving holds by more than a tenth is made where [acceptChange],
 * and [pick] is the note of a substitute a model suggested.
 */
data class Substitution(
    val planId: String,
    val mealId: String,
    val fromIngredientId: String,
    val toIngredientId: String,
    val rewriteWithAi: Boolean = false,
    val acceptChange: Boolean = false,
    val pick: String? = null,
    /** The other meals of its cooking take the same recipe. */
    val together: Boolean = false,
)

/**
 * What a substitution would do to its meal, the portion on the plate: what the meal holds before
 * and after, as its plan would show it, what it takes of the ingredient that leaves and of the one
 * that comes, how the amount was decided (`energy` | `capped` | `mass`), whether the recipe has the
 * substitute already, what stands in its way (`off_diet` | `allergen` | `excluded_ingredient`) and
 * what of a serving it moves by more than a tenth.
 */
data class SubstitutionPreview(
    val before: Nutrition,
    val after: Nutrition,
    val from: MealLine,
    val to: MealLine,
    val sizing: String,
    val merged: Boolean,
    val violations: List<String>,
    val moved: List<String>,
    val valid: Boolean,
    /** The limits of the plan the recipe would be outside of on this meal. */
    val outsideLimits: List<String> = emptyList(),
    val cooking: CookingChange? = null,
    /** The servings the meal comes to where its day, fitted to its target around the change, moves them. */
    val servings: ServingsMove? = null,
    /** The rest of a pack of the substitute the meal takes beside [to], in a plan that wastes less. */
    val rest: MealLine? = null,
)

/** The servings of a dish a meal has now and would have. */
data class ServingsMove(val now: Double, val then: Double)

/** A substitute a model was asked for: the ingredient, and the note and sentence of the model's pick, or why the engine picked. */
data class SuggestedSubstitute(val ingredient: IngredientChoice, val pick: String?, val reason: String?, val fallbackReason: String?)

/**
 * A meal of the user's own: its name, its time of day, what one serving holds, and how many servings
 * it is. A macronutrient left out is estimated, and the meal says so.
 */
data class CustomMeal(
    val name: String,
    val slot: String,
    val calories: Double,
    val protein: Double? = null,
    val fat: Double? = null,
    val carbs: Double? = null,
    val servings: Double,
)

/**
 * Other ways to fill a day: the day as it is (what it holds and how many packs the plan leaves more
 * than a fifth of with it), and up to three ways that differ from it, in a model's order where one
 * was asked and answered, or the engine's with why ([fallbackReason]); [weighed] where a model put them in order.
 */
data class DayWays(
    val calorieTarget: Double,
    val now: Nutrition,
    val nowWasted: Int,
    val ways: List<DayWay>,
    val weighed: Boolean,
    val fallbackReason: String?,
    /** What the diary holds for the day, counted as eaten in every figure here; null where it holds nothing. */
    val diary: Nutrition? = null,
    val cooking: CookingChange? = null,
)

/** One other way to fill a day: its meals, what it holds, the packs the plan would then leave, a model's sentence on it, and the note that takes it. */
data class DayWay(
    val meals: List<WayMeal>,
    val nutrition: Nutrition,
    val wasted: Int,
    val reason: String?,
    val offer: String,
    /** Its carbohydrate as the day's diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val countedCarbs: Double? = null,
)

/** A meal of another way to fill a day; [stays] where it is on the day already: eaten, or the user's own. */
data class WayMeal(val slot: String, val title: String, val calories: Double, val stays: Boolean)

/**
 * Swaps that would use up what a plan opens, for the plan at [revision]: one for a meal, the one
 * that leaves the least first, in a model's order where one was asked and answered ([weighed]), or
 * the engine's with why ([fallbackReason]).
 */
data class UseUpFound(val revision: Int, val swaps: List<UseUpSwap>, val weighed: Boolean, val fallbackReason: String?)

/**
 * A recipe in the place of a meal that would use up what the plan opens: the meal, the recipe it
 * holds and the one that would come, what it takes more of each food and what would be left of it,
 * what the meal holds before and after, the other meals its dish is cooked for, which change with it
 * ([cooking]), a model's sentence on it, and the note of a model's pick.
 */
data class UseUpSwap(
    val mealId: String,
    val date: String,
    val slot: String,
    val fromTitle: String,
    val toId: String,
    val toTitle: String,
    val takes: List<UseUpTake>,
    val before: Nutrition,
    val after: Nutrition,
    val cooking: CookingChange?,
    val reason: String?,
    val pick: String?,
) {
    /** The days it changes: the meal's own, and those of the other meals its dish is cooked for. */
    val dates: Set<String> get() = setOf(date) + cooking?.changes.orEmpty().map { it.date }
}

/** What a swap takes more of a food, what would be left of it in its packs, all of them together, and in how many of them. */
data class UseUpTake(val name: String, val unit: String, val amount: Int, val left: Int, val packs: Int)

/**
 * What a plan's menu buys and uses of the packs that do not keep once opened, and the packs it does not finish; of a
 * plan that wastes nothing, the rests of meat and fish it freezes ([frozen]); and what it takes of what the pantry
 * held in the freezer when it was made ([fromFreezer]).
 */
data class PlanPacks(
    val bought: Double,
    val used: Double,
    val open: List<OpenPack>,
    val frozen: List<FrozenRest> = emptyList(),
    val fromFreezer: List<FreezerStock> = emptyList(),
    /** What the freezer holds of the menu's foods that the plan leaves there, and why. */
    val staysFrozen: List<FrozenKept> = emptyList(),
    /** What each day takes out of the freezer the day before, food by food, with what was said of it. */
    val thaw: List<PlanThawDay> = emptyList(),
)

/**
 * A package a day takes out of the freezer: of a pantry's freezer ([parcel] of [profileId]'s), or a portion of a rest
 * the plan froze itself (both null); for the meal [mealType] of [date] (null: a meal of the other plan); [out] where it
 * was taken out already.
 */
data class ThawParcel(
    val parcel: Int?,
    val profileId: String?,
    val amount: Int,
    val mealType: String?,
    val date: String,
    val out: Boolean = false,
)

/** What the next day eats of a food taken out: [amount] at its first meal [mealType] (null: the other plan's). */
data class ThawLater(val amount: Int, val date: String, val mealType: String?)

/**
 * A food a day takes out of the freezer, as the server groups it: its [parcels], what they hold together ([amount]),
 * the meals of the day that eat it, what the next day eats of it ([later]) and what neither day does ([left]).
 */
data class ThawFood(
    val planId: String,
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    val parcels: List<ThawParcel>,
    val amount: Int,
    val mealTypes: List<String>,
    val later: ThawLater?,
    val left: Int,
)

/** What a day ([date], yyyy-MM-dd) takes out of the freezer the day before; [quiet]: "Nic nie wyjmuję" was said of it. */
data class PlanThawDay(val date: String, val foods: List<ThawFood>, val quiet: Boolean)

/** Packages the plan leaves in the freezer: [why] whole (too much for the days a thawed one keeps) or later (frozen after the plan). */
data class FrozenKept(
    val name: String,
    val unit: String,
    val amount: Int,
    val packages: Int,
    val later: Boolean,
    val mostInTwoDays: Int,
)

/**
 * What a day off its split holds too much and too little of (`protein` | `fat` | `carbs`), and each thing that makes it
 * so. Null for the one of the two its profile's limits let be: more than a least, or less than a most.
 */
data class MacrosOffWhy(val over: String?, val under: String?, val causes: List<MacrosOffCause>)

/** One thing that keeps a day off its split. */
sealed interface MacrosOffCause {
    /** What the plan does not change holds [share] per cent of the day, itself far from the split. */
    data class Fixed(val share: Int) : MacrosOffCause

    data class CookTime(val minutes: Int) : MacrosOffCause

    data class FewerMeals(val count: Int) : MacrosOffCause

    data object UseUp : MacrosOffCause

    data class ByHand(val count: Int) : MacrosOffCause

    /** One dish alone fit these times of day when the plan was made. */
    data class SingleDish(val slots: List<String>) : MacrosOffCause

    data object NoWaste : MacrosOffCause

    data class Repeats(val count: Int) : MacrosOffCause

    data object ProteinKinds : MacrosOffCause

    /** None of the others: the diet's dishes themselves. */
    data object Diet : MacrosOffCause
}

/** What a meal takes out of the freezer on [date] (yyyy-MM-dd); [mealId] null where the meal is none of this plan's. */
data class Thaw(val date: String, val mealId: String?, val amount: Int)

/**
 * The rest of a pack of meat or fish the plan freezes on [date], as the meal [mealId] opens it, in portions frozen
 * apart: one for each later day that takes from it ([thawed]) and one for later ([left]).
 */
data class FrozenRest(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    /** The day it goes in the freezer (yyyy-MM-dd). */
    val date: String,
    val mealId: String?,
    val amount: Int,
    val thawed: List<Thaw>,
    /** What is left of it once the plan is over: what "Dodaj do spiżarni" gives the pantry. */
    val left: Int,
    val inPantry: Boolean,
    /** What to freeze [left] in: the most the plan eats of the food on a day and the next; null where none of it. */
    val portion: Int? = null,
    /** Of what was bought by weight rather than of a pack. */
    val loose: Boolean = false,
)

/**
 * What the pantry held in the freezer of an ingredient when the plan was made, as one portion: out whole the day
 * before [date], for the meal [mealId], and eaten while it keeps thawed: [eaten] of [amount].
 */
data class FreezerStock(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    /** The day of the first meal that takes it (yyyy-MM-dd). */
    val date: String,
    val mealId: String?,
    val amount: Int,
    val eaten: Int,
)

/** A pack the menu opens and does not finish: what is left of the last one, and whether that is more than a fifth of it. */
data class OpenPack(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    val packSize: Double,
    val packs: Int,
    val left: Int,
    val wasted: Boolean,
    /** The day the last of them is opened: what names it to the server. */
    val date: String = "",
    /** Given to the pantry already. */
    val inPantry: Boolean = false,
    /** Enough is left to give the pantry: a spoonful of a pack or more; less the plan only says. */
    val forThePantry: Boolean = false,
)

/**
 * How a recipe is asked for in the place of a meal: [strategy] is `random` (any recipe of the
 * plan's diet for the meal), `favorite` (the favourite [favoriteRecipeId] picked by hand),
 * `favorite_ingredients` (one that uses most of the profile's favourite ingredients) or `ai` (a
 * model picks among those the engine puts first). [allowOffDiet] is "show all my favourites":
 * the plan's diet is no bar, nor, for a favourite picked by hand, the meal's time of day.
 */
data class SwapAsk(
    val strategy: String,
    val favoriteRecipeId: String? = null,
    val allowOffDiet: Boolean = false,
    /** Of a shared meal: a dish for both people, held to what both may be given, each to their own portion. */
    val forAll: Boolean = false,
)

/**
 * A recipe offered in the place of a meal, and what taking it would do. Nothing is written until
 * it is taken; [revision] is the plan's at the time of the offer, and [seen] the recipes offered
 * for the meal so far, which the next offer leaves out. An offer a model was asked for carries the
 * note of the model's [pick] with its [reason], or why the engine picked instead ([fallbackReason]).
 */
data class SwapOffer(
    val planId: String,
    val mealId: String,
    val ask: SwapAsk,
    val recipeId: String,
    val recipeTitle: String,
    val servings: Double,
    val before: Nutrition,
    val after: Nutrition,
    /** How many other meals of the day take another portion with it; null from an instance whose figures are those before the day is fitted around the dish. */
    val otherMeals: Int? = null,
    val dayBefore: Nutrition,
    val dayAfter: Nutrition,
    /** The carbohydrate of [dayAfter] as the plan's diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val dayAfterCountedCarbs: Double? = null,
    val calorieTarget: Double,
    val revision: Int,
    val seen: List<String>,
    val pick: String?,
    val reason: String?,
    val fallbackReason: String?,
    /** What the day aims at of protein, fat and carbohydrate. */
    val targetMacros: Macros? = null,
    val cooking: CookingChange? = null,
    /** The limits of the plan the recipe would be outside of on this meal. */
    val outsideLimits: List<String> = emptyList(),
    /** The name of the topping a model named for this person's plate; the plan sets its amount. */
    val toppingName: String? = null,
    /**
     * The foods of which taking the offer uses up what is left of an opened pack, as "Swap it in" takes it (with the
     * other meals of its cooking where it names some); none from an instance that does not say.
     */
    val packsClosed: List<String> = emptyList(),
    /** The foods of which it leaves more than a fifth of a pack. */
    val packsOpened: List<String> = emptyList(),
    /**
     * The same offer kept to its meal, the others of its cooking as they are; null where no other meal takes the dish,
     * and from an instance that does not say.
     */
    val alone: SwapOffer? = null,
)

/** One plan in a profile's list: what the list shows, without the days. */
data class MealPlanSummary(
    val id: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String,
    val averageDailyNutrition: Nutrition,
    /** 0-1: the share of the plan's ingredients that more than one of its recipes uses. */
    val ingredientReuse: Double,
    /** Parts of the plan were chosen with a model's help. */
    val byModel: Boolean,
    /** The plan of the other profile this one was made together with; null for a plan of one person. */
    val joint: JointPlan? = null,
)

/**
 * What a profile's plan of the moment comes to: the plan under way, else the one that begins next,
 * else the one that ended last ([status]). Every figure is the API's: what a day holds and aims at
 * on average, the meals eaten of those due, those that fit the diet and those of favourites, the
 * ingredients used again, how far the shopping is, and the days one by one.
 */
data class PlanOverview(
    val planId: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String,
    /** `active` | `upcoming` | `past`. */
    val status: String,
    val energy: Double,
    val energyTarget: Double,
    val macros: Macros,
    val macrosTarget: Macros,
    /** The carbohydrate of [macros] as the plan's diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val countedCarbs: Double? = null,
    /** How the macros are judged: the kinds of the profile now; null for aims alone. */
    val macroKinds: MacroKinds? = null,
    val eaten: Share,
    val onDiet: Share,
    val favourites: Share,
    /** 0-1: the share of the plan's ingredients that more than one of its recipes uses. */
    val ingredientReuse: Double,
    val shoppingLists: Int,
    val shoppingEntries: Int,
    val shoppingTicked: Int,
    val days: List<OverviewDay>,
)

/** [meals] out of [of]. */
data class Share(val meals: Int, val of: Int) {
    /** The share as a part of one; none where there is nothing to count. */
    val part: Double get() = if (of == 0) 0.0 else meals.toDouble() / of
}

/** A day of a plan of the moment: what it holds and aims at, in kilocalories, or that it is skipped. */
data class OverviewDay(val date: String, val calories: Double, val target: Double, val skipped: Boolean)

/** A page of a profile's plans, the newest first; [syncedAt] is set when it came from the cache. */
data class MealPlanPage(
    val plans: List<MealPlanSummary>,
    val page: Int,
    val totalPages: Int,
    val syncedAt: Long?,
)

/** A line of a recipe in the amount the API shows it: rounded, in the unit its kind of food is counted in. */
data class RecipeIngredient(
    val ingredientId: String,
    val name: String,
    val quantity: Double,
    /** `g` | `ml` | `piece` | `slice` | `clove` | `handful`. */
    val unit: String,
    val note: String?,
    /** What the amount weighs, where it is shown in pieces of some kind. */
    val grams: Double? = null,
)

data class Recipe(
    val id: String,
    val title: String,
    val description: String,
    val servings: Int,
    /** Meal slots this recipe fits (`breakfast`, `lunch`, …). */
    val mealTypes: List<String>,
    val dietTags: List<String>,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    /** `easy` | `medium` | `hard`. */
    val difficulty: String,
    val nutritionPerServing: Nutrition,
    /** What a model had to do with the recipe: wrote it, or changed it; null where nothing. */
    val byModel: ModelPart?,
    /** The kitchen the recipe belongs to, where it belongs to one. */
    val cuisine: String?,
    val allergens: List<String>,
    /** Where a recipe taken in from somewhere else is from; null for one written here. */
    val source: RecipeSource?,
    /** One of the account's own, not of the library everyone shares: its owner may edit it. */
    val own: Boolean,
    /** Made by swapping an ingredient: it stays its owner's and cannot be suggested for the library. */
    val fromSwap: Boolean,
    /** One of the account's own the curators have already: it is not offered to them again. */
    val submitted: Boolean,
    /** Fibre, sugars, salt and saturated fat of a serving; none from an instance that does not give them. */
    val labelPerServing: LabelTotals? = null,
    /** What is drawn for the dish ([net.whiteravens.dietapp.ui.components.dishOf]); none from an older instance. */
    val dish: String? = null,
) {
    val totalMinutes: Int get() = prepMinutes + cookMinutes
}

/** Where a recipe taken in from somewhere else is from ([url], where there is one) and the licence it may be passed on under. */
data class RecipeSource(val url: String?, val license: String)

/**
 * How the recipe library is narrowed; every part left empty leaves it open. What a profile marked
 * and its favourite ingredients are asked about with [profileId].
 */
data class RecipeFilter(
    val search: String = "",
    val dietType: String? = null,
    val mealType: String? = null,
    val difficulty: String? = null,
    val maxCalories: Int? = null,
    val maxPrepMinutes: Int? = null,
    val cuisine: String? = null,
    /** What a serving holds, in grams: at least this much protein, at most this much fat and carbohydrate. */
    val minProtein: Double? = null,
    val maxFat: Double? = null,
    val maxCarbs: Double? = null,
    /** Ingredients every recipe of the result holds, with their names to show. */
    val ingredients: List<IngredientChoice> = emptyList(),
    /** Allergens no recipe of the result holds. */
    val withoutAllergens: List<String> = emptyList(),
    val profileId: String? = null,
    /** `marked` | `often` | `avoid`. */
    val marked: String? = null,
    val favoriteIngredients: Boolean = false,
) {
    /** How many ways of narrowing are at work, the words aside. */
    val atWork: Int get() = listOfNotNull(dietType, mealType, difficulty, maxCalories, maxPrepMinutes, marked).size + more + (if (favoriteIngredients) 1 else 0)

    /** How many of the narrower ways are at work. */
    val more: Int get() = listOfNotNull(cuisine, minProtein, maxFat, maxCarbs).size + (if (ingredients.isNotEmpty()) 1 else 0) + (if (withoutAllergens.isNotEmpty()) 1 else 0)

    /** Whether anything but the words narrows the library. */
    val narrowed: Boolean get() = dietType != null || mealType != null || difficulty != null || maxCalories != null || maxPrepMinutes != null || more > 0 || marked != null || favoriteIngredients

    /** The filter with only the words left. */
    fun cleared(): RecipeFilter = RecipeFilter(search = search, profileId = profileId)

    companion object {
        /** The most ingredients a search may ask every recipe to hold. */
        const val MAX_INGREDIENTS = 10
    }
}

/**
 * How a profile's marked recipes are narrowed and put in order: by words of the title, a meal, how
 * they are marked (`favorite` | `often` | `avoid`) and a tag of the profile's; the mark made last
 * first (`newest`), by title (`title`), or the lightest serving first (`calories`).
 */
data class FavoriteFilter(
    val search: String = "",
    val mealType: String? = null,
    val sentiment: String? = null,
    val tag: String? = null,
    val sort: String = NEWEST,
) {
    /** Whether anything narrows the list; the order does not. */
    val narrowed: Boolean get() = search.isNotBlank() || mealType != null || sentiment != null || tag != null

    /** How many of the filters of the window narrow the list: the meal, the mark and the tag; the words and the order do not. */
    val atWork: Int get() = listOfNotNull(mealType, sentiment, tag).size

    /** The filters of the window taken away; the words searched for and the order stay. */
    fun cleared(): FavoriteFilter = copy(mealType = null, sentiment = null, tag = null)

    companion object {
        /** The order the API lists marks in where none is asked for. */
        const val NEWEST = "newest"

        /** The orders the API takes, as the web lists them. */
        val SORTS = listOf(NEWEST, "title", "calories")

        /** The ways a profile marks a recipe, as the web lists them. */
        val SENTIMENTS = listOf("favorite", "often", "avoid")

        /** The longest the words searched for may be. */
        const val SEARCH_LENGTH = 200

        /** The most tags a marked recipe holds, and the longest a tag is: the API's own bounds. */
        const val MOST_TAGS = 20
        const val TAG_LENGTH = 40
    }
}

/**
 * The choices a model writes a recipe of one's own from, for [profileId]: each part left null is the
 * model's to choose. The profile's allergens are always left out; its excluded ingredients where
 * [respectExclusions], and its favourite ingredients are put first where [useFavoriteIngredients].
 */
data class RecipeDraftAsk(
    val profileId: String,
    val dietType: String,
    val mealType: String? = null,
    val cuisine: String? = null,
    val cookingMethod: String? = null,
    val complexity: String? = null,
    val kcalTarget: Int? = null,
    val prepMinutes: Int? = null,
    val useFavoriteIngredients: Boolean = false,
    val respectExclusions: Boolean = true,
    val addToFavorites: Boolean = true,
)

/** One page of recipe search results. */
data class RecipePage(
    val items: List<Recipe>,
    val page: Int,
    val totalPages: Int,
)

/** [packs] of a row's packs, bought from the day [from] (yyyy-MM-dd) on at the earliest: bought sooner, they would no longer keep. */
data class BuyLater(val packs: Int, val from: String)

/**
 * A row of a shopping list: one ingredient summed across the meals of the list's days, every
 * quantity in [unit]. What is at home ([atHome]) starts at what the pantry had when the list was
 * made and is the user's to correct; [purchasedQuantity] is everything the user has for the row,
 * the part at home included, and null until the row is first changed.
 */
data class ShoppingItem(
    val id: String,
    val name: String,
    /** How much the plan needs, rounded up to what one buys. */
    val totalQuantity: Double,
    val toBuyQuantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    /** What to call [unit] when showing the row: `slice` for bread, `clove` for garlic. */
    val displayUnit: String,
    val atHome: Double,
    val purchasedQuantity: Double?,
    /** The earliest best-before of the pantry's rows the part at home came from. */
    val pantryBestBefore: String?,
    val estimatedCalories: Double,
    /** What is left to buy in the packs the ingredient is sold in; null where it is not sold in packs, or nothing is left to buy. */
    val packs: RowPacks?,
    val checked: Boolean,
    /** Of a row of fresh meat or fish, which of its [packs] to buy later than the list's first day, and from which day. */
    val buyLater: List<BuyLater> = emptyList(),
    /** What a piece weighs, for a row counted in pieces of some kind; null for one weighed. */
    val gramsPerPiece: Double? = null,
    /** What each profile's plan needs of the row, on a household list; none on a plan's own. */
    val shares: List<ItemShare> = emptyList(),
    /** Whose pantry holds what is at home, where more than the row's own counts. */
    val pantries: List<RowPantry> = emptyList(),
    /** What the freezer keeps of the food that the row does not count: the plan leaves it there. */
    val frozenKept: Double = 0.0,
    /** The day what was bought for the row was bought by weight ("Kupione na wagę"); null where in packs or not yet. */
    val boughtLooseOn: String? = null,
    /** Fresh meat or fish sold in packs, which may be bought by weight instead. */
    val byWeight: Boolean = false,
    /** Part of what it counts at home is fresh stock past its day nobody said is still good: a list made now would not count it. */
    val pastInPantry: Boolean = false,
) {
    /** Everything the user has for the row. */
    val have: Double get() = purchasedQuantity ?: atHome

    /** What is still to be obtained for the row: its need less everything the user has for it. */
    val stillToBuy: Double get() = (totalQuantity - have).coerceAtLeast(0.0)

    /** What [quantity] of the row weighs, where it is counted in pieces of some kind; null for nothing or a row weighed. */
    fun gramsOf(quantity: Double): Double? = gramsPerPiece?.takeIf { quantity > 0.0 }?.let { quantity * it }

    /**
     * Whether [packs] are what is still to be bought of the row: they are counted from the need less
     * what is at home, so they say nothing once a part of the rest was bought.
     */
    val packsStand: Boolean get() = packs != null && !checked && have == atHome
}

/**
 * What changes of a shopping row, null for a part that stays: its tick, what is at home, and
 * everything the user has for it, the part at home included, 0 where that is cleared.
 */
data class RowChange(
    val checked: Boolean? = null,
    val atHome: Double? = null,
    val have: Double? = null,
    /** Whether what was bought was bought by weight; null where that does not change. */
    val loose: Boolean? = null,
) {
    val isEmpty: Boolean get() = checked == null && atHome == null && have == null && loose == null
}

/**
 * What a shopping list could do without: the proposals that save the most first, or in a model's
 * order where one was asked and answered ([weighed]), or the engine's with why ([fallbackReason]).
 */
data class ListProposals(val proposals: List<ListProposal>, val weighed: Boolean, val fallbackReason: String?)

/** Something a shopping list could do without, with a model's sentence on it where one was asked. */
sealed interface ListProposal {
    val reason: String?

    /** [to] in the place of [from] in [meals] of the list's days: [packsSaved] fewer packs to buy. Made in the plan, meal by meal. */
    data class Merge(val from: String, val to: String, val meals: List<ProposalMeal>, val packsSaved: Int, override val reason: String?) : ListProposal

    /** [left] of a pack of [packSize] of [name] will be left, in [unit], and an opened pack of it does not keep. */
    data class Leftover(val name: String, val unit: String, val left: Int, val packSize: Double, override val reason: String?) : ListProposal
}

/** A meal of a list's days that a proposal names. */
data class ProposalMeal(val date: String, val slot: String, val title: String)

/** [count] packs of [size] [sizeUnit] each, which give the row [quantity] in its own unit. */
data class RowPacks(val count: Int, val size: Double, val sizeUnit: String, val quantity: Double)

data class ShoppingGroup(
    /** Product category key, doubles as the section header i18n key. */
    val category: String,
    val items: List<ShoppingItem>,
    /** What the entries of the aisle come to in kilocalories, an estimate as each of theirs is. */
    val estimatedCalories: Double,
)

data class ShoppingList(
    val id: String,
    val planId: String,
    val fromDate: String,
    val toDate: String,
    val groups: List<ShoppingGroup>,
    val totalEstimatedCalories: Double,
    /** The plan's menu changed after the list was made, so it no longer matches what the plan needs. */
    val stale: Boolean,
    val createdAt: String,
    /** Epoch millis of the cache row this came from; null when fresh off the network. */
    val syncedAt: Long?,
    /** The household list this one is a part of; null for a list of its own. */
    val household: HouseholdOf? = null,
) {
    val rows: Int get() = groups.sumOf { it.items.size }
    val ticked: Int get() = groups.sumOf { group -> group.items.count { it.checked } }

    /** Whether the list is for a day of the days from [from] to [to] (yyyy-MM-dd). */
    fun meets(from: String, to: String): Boolean = fromDate <= to && from <= toDate
}

/** What a profile's plan needs of a row of a household list, in the row's unit. */
data class ItemShare(val profileId: String, val profile: String, val totalQuantity: Double)

/** What the pantry of a profile holds of what is at home for a row, in the row's unit. */
data class RowPantry(val profileId: String, val profile: String, val quantity: Double)

/** The household list a plan's own list is a part of, and the profiles it is for. */
data class HouseholdOf(val id: String, val profiles: List<String>)

/**
 * One list from the plans of several profiles for the same days, each plan's own list of the days a
 * part of it ([parts]): its rows summed by ingredient, each with what each profile needs of it.
 */
data class HouseholdList(
    val id: String,
    val fromDate: String,
    val toDate: String,
    val parts: List<HouseholdPart>,
    val groups: List<ShoppingGroup>,
    val totalEstimatedCalories: Double,
    /** A plan's menu of the days changed after the list was made. */
    val stale: Boolean,
    /** Epoch millis of the cache row this came from; null when fresh off the network. */
    val syncedAt: Long? = null,
) {
    val rows: Int get() = groups.sumOf { it.items.size }
    val ticked: Int get() = groups.sumOf { group -> group.items.count { it.checked } }

    /** The names of the profiles it is for, in its parts' order. */
    val profiles: List<String> get() = parts.map { it.profile }
}

/** A plan's own list as a part of a household list: whose plan it is, its days, and whether it is out of date. */
data class HouseholdPart(
    val listId: String,
    val planId: String,
    val profileId: String,
    val profile: String,
    val fromDate: String,
    val toDate: String,
    val stale: Boolean,
)

/** What the app knows of the version of the server it talks to. */
sealed interface ServerVersion {
    /** Not asked yet, or no answer: nothing to say. */
    data object Unknown : ServerVersion

    /** The version this build was checked against. */
    data object Checked : ServerVersion

    /** A version this build was not checked against; the app talks to it all the same. */
    data class Other(val server: String, val checkedAgainst: String) : ServerVersion

    /** An answer the app cannot read: a version it does not support. */
    data object Unsupported : ServerVersion
}

/** What answers at an address typed for the server, asked before the address is kept. */
sealed interface ServerProbe {
    /** A Diet App API answers there. */
    data object Answers : ServerProbe

    /** Its API answers there, but its database is down. */
    data object DatabaseDown : ServerProbe

    /** Something answers there that is not a Diet App API: a website, a proxy's page, another service. */
    data object NotTheApi : ServerProbe

    /** No server has that name. */
    data object UnknownHost : ServerProbe

    /** Nothing answers there, or not in time. */
    data object NoAnswer : ServerProbe

    /** The server's certificate is not one the phone trusts. */
    data object Untrusted : ServerProbe
}

/** What a sign-in came to: a session, or the second step an account with two-step sign-in asks for. */
sealed interface SignInResult {
    data object SignedIn : SignInResult

    /** [challenge] is answered with a code from the authenticator app or a recovery code. */
    data class SecondStep(val challenge: String) : SignInResult
}
