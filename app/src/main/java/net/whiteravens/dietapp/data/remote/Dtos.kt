// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import net.whiteravens.dietapp.domain.DIARY_REMINDER_DEFAULT_HOUR

/**
 * Wire DTOs: what the client sends to the API and reads from it. `ContractTest`
 * holds every call to the copy of the API's contract in contract/; moving to
 * another version of the API is described in docs/contracts/api-contract.md.
 *
 * Enum-like fields are deliberately kept as `String` (allowed values documented
 * per field) so a value added on the platform never breaks deserialisation —
 * the same tolerance `Json { ignoreUnknownKeys }` gives us for new fields.
 * Defaults mirror the Zod `.default()` / `.optional()` markers.
 */

// ── Error envelope (packages/shared/src/error.ts) ───────────────────────────

/**
 * A field a request was refused for: where it is, the API's English sentence, and the kind of
 * refusal with its bound, which the client words itself.
 */
@Serializable
data class ApiErrorIssueDto(
    val path: String,
    val message: String,
    /** Zod's kind of refusal: `too_small`, `too_big`, `custom`, and others. */
    val code: String,
    /** The least the field takes, where it held too little. */
    val minimum: Double? = null,
    /** The most the field takes, where it held too much. */
    val maximum: Double? = null,
    /** Whether the bound itself is taken. */
    val inclusive: Boolean? = null,
)

/** Uniform error envelope for every non-2xx API response. */
@Serializable
data class ApiErrorDto(
    val statusCode: Int,
    /** Stable machine-readable code, e.g. `INVALID_CREDENTIALS`. Translate from this, not [message]. */
    val error: String,
    val message: String,
    val issues: List<ApiErrorIssueDto>? = null,
    /** What the code has more to say, where it has any (the meal no recipe was left for, …). */
    val details: JsonObject? = null,
)

// ── Config (GET /config) ────────────────────────────────────────────────────

/** What the instance tells anybody, signed in or not: its version, and whether it asks for the anti-abuse check. */
@Serializable
data class PublicConfigDto(
    val instance: InstanceDto,
    val turnstile: TurnstileDto,
    val accounts: AccountsConfigDto = AccountsConfigDto(),
    val email: EmailConfigDto = EmailConfigDto(),
    val catalogue: CatalogueConfigDto = CatalogueConfigDto(),
    val plans: PlansConfigDto = PlansConfigDto(),
    val products: ProductsConfigDto = ProductsConfigDto(),
    val ai: AiConfigDto = AiConfigDto(),
    val profiles: ProfilesConfigDto = ProfilesConfigDto(),
    val pantry: PantryConfigDto = PantryConfigDto(),
    /** What the diary offers besides its days; nothing from an instance that does not say. */
    val diary: DiaryConfigDto = DiaryConfigDto(),
)

/**
 * What a profile may hold that came after the first clients, as the instance names it: an instance older than a part
 * says nothing of it, and refuses it. Each is offered only where it is named.
 */
@Serializable
data class ProfilesConfigDto(
    /** A profile may keep the diary alone (`diaryOnly`). */
    val diaryOnly: Boolean = false,
    /** A profile may set grams that stand as its macro targets (`macroGrams`). */
    val macroGrams: Boolean = false,
    /** The kinds each macro target may take (`macroKinds`); none from an instance that does not say. */
    val macroKinds: MacroKindChoicesDto? = null,
    /** The cuisines a profile may like and a recipe may be of; none from an instance that does not say. */
    val cuisines: List<String> = emptyList(),
    /** The allergens a profile may rule out and a recipe is flagged with; none from an instance that does not say. */
    val allergens: List<String> = emptyList(),
    /**
     * A profile may keep a kind for each day of its week (`weekKinds`), and a day of the diary no plan holds a kind or
     * a target of its own (`PUT /diary/day-setting`); not from an instance that does not say, which refuses both.
     */
    val weekKinds: Boolean = false,
    /**
     * A profile may be reminded in the evening to write its day down, at an hour of its choice (`diaryReminders`,
     * `diaryReminderHour`); not from an instance that does not say, which refuses both.
     */
    val diaryReminders: Boolean = false,
    /**
     * A profile may name the day it wants to weigh its target weight by (`targetWeightBy`), and the week's summary says
     * how far its trend lands from it; not from an instance that does not say, which keeps no such day.
     */
    val goalDate: Boolean = false,
    /** A profile may show each meal's share of the day in the diary (`mealShares`); not from an instance that does not say. */
    val mealShares: Boolean = false,
)

/** The kinds each macro target may take: protein an aim or a least, fat and carbohydrate an aim or a most. */
@Serializable
data class MacroKindChoicesDto(val protein: List<String>, val fat: List<String>, val carbs: List<String>)

/** Whether the pantry may be cleared at once (`DELETE /inventory`); not from an instance that does not say. */
@Serializable
data class PantryConfigDto(val clear: Boolean = false)

/** The diary's add window may offer what a profile ate often and lately (`GET /diary/recent`). */
@Serializable
data class DiaryConfigDto(val recent: Boolean = false)

/**
 * What the add window of a meal offers before anything is chosen (`GET /diary/recent`): what was eaten often at that
 * meal, then lately, at most six of each.
 */
@Serializable
data class DiaryRecentDto(val frequent: List<DiaryRecentItemDto> = emptyList(), val recent: List<DiaryRecentItemDto> = emptyList())

/**
 * Something eaten before, by its `kind`: a recipe in servings, an ingredient in its amount, a product in grams or
 * millilitres, or a meal of one's own by its name with the figures of a serving that were given; each with the energy
 * that amount holds now (`calories`).
 */
@Serializable
data class DiaryRecentItemDto(
    val kind: String,
    val recipe: RecipeDto? = null,
    val ingredient: IngredientDto? = null,
    val product: ProductDto? = null,
    val servings: Double? = null,
    val amount: DiaryRecentAmountDto? = null,
    val quantity: Double? = null,
    val name: String? = null,
    val nutrition: DiaryRecentNutritionDto? = null,
    val calories: Int,
)

/** An amount of an ingredient as it was eaten last. */
@Serializable
data class DiaryRecentAmountDto(val quantity: Double, val unit: String)

/** The figures of a serving of a meal of one's own that were given; one estimated is not there. */
@Serializable
data class DiaryRecentNutritionDto(val calories: Double, val protein: Double? = null, val fat: Double? = null, val carbs: Double? = null)

/** What the instance says of AI: the terms of its own, where it offers one; an instance that says nothing of them names none. */
@Serializable
data class AiConfigDto(val operator: OperatorAiTermsDto? = null)

/**
 * The terms of the instance's own AI as they apply: which of OpenRouter's endpoints its requests
 * may reach (null for another provider, which has no such choice), which accounts may use it, and
 * how many requests an account, and all of them together, may make in a month.
 */
@Serializable
data class OperatorAiTermsDto(
    val dataPolicy: String? = null,
    val access: String,
    val monthlyLimit: Int,
    val instanceMonthlyLimit: Int,
)

/**
 * What the instance offers of products with a barcode: whether it has any way to know one, whether
 * a code it does not hold is asked of Open Food Facts, and whether a product of one's own may say
 * its alcohol. An instance that says nothing of them offers none.
 */
@Serializable
data class ProductsConfigDto(val offered: Boolean = false, val lookups: Boolean = false, val alcohol: Boolean = false)

/**
 * What the instance says of plans: the most a recipe repeats in a plan that names no number, where
 * it sets one; the meals of a day at each number of meals a day (`"2"` to `"5"`), in the order of
 * the day; the limits of a plan that can give way, in the order in which they do; and what a plan
 * that wastes less does on each diet with a split of its own.
 */
@Serializable
data class PlansConfigDto(
    val maxRepeatsPerRecipe: Int? = null,
    val mealSlots: Map<String, List<String>> = emptyMap(),
    val relaxations: List<String> = emptyList(),
    val lessWaste: Map<String, LessWasteEffectDto> = emptyMap(),
    /** What a plan that wastes nothing does on each diet with a split of its own. */
    val noWaste: Map<String, LessWasteEffectDto> = emptyMap(),
    val waste: WasteRulesDto? = null,
    /** What a day of each named diet aims at, in whole per cent; none from an API that does not say. */
    val splits: Map<String, MacroSplitDto> = emptyMap(),
    /** The named diets whose carbohydrate the instance counts less its fibre; none from an API that does not say. */
    val carbsLessFibre: List<String> = emptyList(),
    /** How many breakfasts without meat or fish each diet has, and the fewest it is offered them with; null from an API that does not say. */
    val meatlessBreakfasts: BreakfastsOfferedDto? = null,
    /** The same of sweet breakfasts; null from an API that does not say. */
    val sweetBreakfasts: BreakfastsOfferedDto? = null,
)

/** The breakfasts of each diet's catalogue that keep to a rule ([byDiet]), and the fewest a diet is offered the setting with ([least]). */
@Serializable
data class BreakfastsOfferedDto(val least: Int, val byDiet: Map<String, Int> = emptyMap())

/** A share in hundredths, as a plan has it without "less waste" ([now]) and with it ([less]). */
@Serializable
data class ShareChangeDto(val now: Int, val less: Int)

/**
 * What a plan that wastes less does on a diet, as the instance measured it: the share of the
 * pantry's stock a week uses and of the opened packs that keep badly, and how many in a hundred
 * fewer different recipes the week has.
 */
@Serializable
data class LessWasteEffectDto(val pantry: ShareChangeDto, val packs: ShareChangeDto, val fewerRecipes: Int)

/** How the two levels of a plan that wastes less plan ("Mniej marnowania", "Bez marnowania"). */
@Serializable
data class WasteRulesDto(val less: LessWasteRulesDto, val none: NoWasteRulesDto)

/** How many hundredths of a day's calorie target the rests of packs a plan that wastes less gives its meals may add to it. */
@Serializable
data class LessWasteRulesDto(val restsOfDay: Int)

/**
 * Of a plan that wastes nothing: what the rests of packs may add to a day, the repeats it allows
 * whatever the profile says, and the days an opened pack of meat or fish, and of anything else, is eaten within at most.
 */
@Serializable
data class NoWasteRulesDto(
    val restsOfDay: Int,
    val daysInARow: Int,
    val timesAWeek: Int,
    val twiceADay: Boolean,
    val meatAndFishDays: Int,
    val otherDays: Int,
)

/** How many profiles an account may have on the instance; two where it does not say, as the API's default. */
@Serializable
data class AccountsConfigDto(val maxProfiles: Int = 2)

/**
 * How well the catalogue serves each diet at each number of meals a day (`"2"` to `"5"`), as the
 * API says it: what tells a diet with no recipe, or few, for a plan.
 */
@Serializable
data class CatalogueConfigDto(val supply: Map<String, Map<String, SupplyDto>> = emptyMap())

/**
 * How well the catalogue serves a diet at a number of meals a day: `none`, `thin` or `enough`, by
 * the recipes the thinnest meal of the day has, and the largest smaller number of meals a day it
 * can make a plan for.
 */
@Serializable
data class SupplyDto(val level: String, val recipes: Int, val fewerMeals: Int? = null)

/** Whether the instance sends mail at all: a confirmation mail or a password reset needs it. */
@Serializable
data class EmailConfigDto(
    val enabled: Boolean = false,
    /** Confirming an address lets its account use the instance's AI: all a confirmation unlocks, where it unlocks anything. */
    val confirmationUnlocksAi: Boolean = false,
)

/** Cloudflare Turnstile: on or off, and the site key a page shows the check with. */
@Serializable
data class TurnstileDto(val enabled: Boolean, val siteKey: String? = null)

/** The instance's version, and how to reach whoever runs it where they published it. */
@Serializable
data class InstanceDto(val version: String, val operatorContact: String? = null, val supportUrl: String? = null)

// ── Health (GET /health) ────────────────────────────────────────────────────

/** Whether the API is up and reaches its database (`db`: `up` or `down`). */
@Serializable
data class HealthDto(val status: String, val db: String)

// ── Auth (packages/shared/src/auth.ts) ──────────────────────────────────────

/** A mail with a link to set a new password, asked for an address; [turnstileToken] as for a sign-in. */
@Serializable
data class PasswordResetRequestDto(val email: String, val turnstileToken: String? = null)

/** [turnstileToken]: the anti-abuse check's answer, where the instance has the check on. */
@Serializable
data class LoginRequest(val email: String, val password: String, val turnstileToken: String? = null)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String,
    val turnstileToken: String? = null,
)

/** POST `/auth/login/second-factor`: the sign-in's challenge, with a code from the authenticator app or a recovery code. */
@Serializable
data class SecondFactorSignInRequest(val challenge: String, val code: String)

/** The second step of a sign-in: the challenge to answer, and for how many seconds it holds. */
@Serializable
data class SecondFactorChallengeDto(val challenge: String, val expiresIn: Double)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class AuthTokens(
    val accessToken: String,
    /** Always in the answer to a client that does not ask for it as a cookie, as this one never does. */
    val refreshToken: String,
    /** Access-token TTL, seconds. */
    val expiresIn: Double,
)

@Serializable
data class AuthUser(
    val id: String,
    val email: String,
    val displayName: String,
    /** `user` | `admin`. */
    val role: String,
    val emailVerified: Boolean,
)

/**
 * Returned by register, refresh and the second step of a sign-in. [sessionId] names the session the
 * tokens belong to, the same from sign-in to sign-out, through every refresh.
 */
@Serializable
data class AuthResponse(val user: AuthUser, val tokens: AuthTokens, val sessionId: String? = null)

/**
 * `POST /auth/browser-code`: the session's next pair, as a refresh gives it, and a [code] with
 * which the web application's page signs the browser in, good for [codeExpiresIn] seconds and once.
 */
@Serializable
data class BrowserCodeResponse(
    val user: AuthUser,
    val tokens: AuthTokens,
    val sessionId: String? = null,
    val code: String,
    val codeExpiresIn: Int,
)

/**
 * `POST /auth/login` answers one of two shapes: a session ([user] and [tokens]), or, for an
 * account with two-step sign-in, a challenge ([secondFactor]) to answer with a code.
 */
@Serializable
data class LoginResponseDto(
    val user: AuthUser? = null,
    val tokens: AuthTokens? = null,
    val sessionId: String? = null,
    val secondFactor: SecondFactorChallengeDto? = null,
)

// ── Session user & settings (packages/shared/src/settings.ts) ───────────────

/** `AuthUser` + preference fields; returned by `GET /users/me` and every settings mutation. */
@Serializable
data class SessionUserDto(
    val id: String,
    val email: String,
    val displayName: String,
    /** `user` | `admin`. */
    val role: String,
    val emailVerified: Boolean,
    /** Platform `Locale` enum: `en` | `pl` (may grow — render as-is). */
    val locale: String,
    /** `light` | `dark` | `system`. */
    val theme: String,
    /** Palette family, e.g. `default` | `ocean` | `forest` | `sunset` | `mono` | `rose`. */
    val palette: String,
    /** `none` | `admin` | `byok`. */
    val aiMode: String,
    /** `kg` | `lb`, or null for the unit of the account's language. */
    val weightUnit: String? = null,
    /** The time zone the account's clients last sent (as IANA names it), whose hours its reminders keep; null until one sends it. */
    val timeZone: String? = null,
)

/** PATCH `/users/me` with the AI mode chosen: `none`, `admin` or `byok`; the account's other settings are left as they are. */
@Serializable
data class UpdateUserSettingsRequest(val aiMode: String)

/** PATCH `/users/me` with the phone's time zone, as IANA names it; the account's other settings are left as they are. */
@Serializable
data class TimeZoneRequest(val timeZone: String)

/** PATCH `/users/me` with the unit the account's weights are shown in: `kg`, `lb`, or null, sent as null, to go by where the phone is. */
@Serializable
data class WeightUnitRequest(val weightUnit: String?)

/** Whether the account signs in with a second step, since when, and how many recovery codes it has left. */
@Serializable
data class SecondFactorStateDto(val enabled: Boolean, val since: String?, val recoveryCodesLeft: Int)

/** POST `/users/me/second-factor/setup`: the password, for which a secret is handed out. */
@Serializable
data class SecondFactorSetupRequest(val currentPassword: String)

/**
 * A secret to set an authenticator app up with: as text, as an `otpauth://` link, and the enrolment
 * its first code is sent with, which runs out after [expiresIn] seconds.
 */
@Serializable
data class SecondFactorSetupDto(val secret: String, val uri: String, val enrolment: String, val expiresIn: Double)

/** POST `/users/me/second-factor`: the enrolment, and the authenticator app's first code. */
@Serializable
data class SecondFactorConfirmRequest(val enrolment: String, val code: String)

/** The password and a code from the authenticator app, or a recovery code: to switch the second step off, or for new recovery codes. */
@Serializable
data class SecondFactorProofRequest(val currentPassword: String, val code: String)

/**
 * The account's password, which deleting the account asks for, and with two-step sign-in on a [code] as well: from the
 * authenticator app, or a recovery code. Left out while it is null.
 */
@Serializable
data class DeleteAccountRequest(val currentPassword: String, val code: String? = null)

/** The recovery codes of a second step, given once. */
@Serializable
data class RecoveryCodesDto(val recoveryCodes: List<String>)

/**
 * An open session of the account, as `GET /users/me/sessions` lists it: [label] is what it was
 * opened from ("Firefox · Linux"), null where the request said nothing usable; it ends at [endsAt]
 * at the latest, sooner when left unused.
 */
@Serializable
data class AccountSessionDto(
    val id: String,
    val label: String?,
    val startedAt: String,
    val lastUsedAt: String,
    val endsAt: String,
)

// ── AI (packages/shared/src/ai.ts) ──────────────────────────────────────────

/**
 * What AI the account has now, as `GET /ai/quota` says it: the mode it chose (`none` | `admin` |
 * `byok`); the requests a month an account may make on the operator's provider ([limit], 0 where
 * the operator shares none), how many of them it made in the last thirty days and has left (null
 * where no allowance applies to it); when a place comes free again; whether all accounts together
 * used what the instance allows; whether the operator set a provider up at all; whether the account
 * may use it (`granted` | `email_unconfirmed` | `not_approved`); and, for an account that is new,
 * until when, and whether the new accounts used their part of the instance's allowance. An instance
 * from before the operator chose which accounts may use its provider says none of the last three,
 * and lets every account use it.
 */
@Serializable
data class AiQuotaStatusDto(
    val mode: String,
    val limit: Int,
    val used: Int,
    val remaining: Int?,
    val resetAt: String?,
    val instanceLimitReached: Boolean,
    val adminProviderConfigured: Boolean,
    val adminAccess: String = "granted",
    val newUntil: String? = null,
    val newAccountsLimitReached: Boolean = false,
)

/**
 * A provider the account set up, as `GET /ai/providers` lists it, never with its key: whether one
 * is kept, and whether the instance can still read it; [baseUrl] is an Ollama server's address.
 */
@Serializable
data class AiProviderConfigDto(
    val id: String,
    /** `openai` | `anthropic` | `openrouter` | `ollama`. */
    val provider: String,
    val model: String,
    val priority: Int,
    val enabled: Boolean,
    val hasKey: Boolean,
    val keyUnreadable: Boolean,
    val baseUrl: String?,
    /** `no_training` | `no_retention` | `any`: which of OpenRouter's endpoints may serve it; null for another provider, and absent before the instance had the choice. */
    val dataPolicy: String? = null,
)

/**
 * PUT `/ai/providers`: the account's configuration of a provider, made the first time and changed
 * afterwards. [apiKey] is the provider's key, which every provider but Ollama needs, kept sealed and
 * never shown again; left out, a saved configuration keeps the key it has. [baseUrl] is an Ollama
 * server's address; the lowest [priority] is asked first.
 */
@Serializable
data class AiProviderConfigRequest(
    val provider: String,
    val model: String,
    val apiKey: String? = null,
    val baseUrl: String? = null,
    val priority: Int,
    val enabled: Boolean,
    /** Which of OpenRouter's endpoints may serve its requests, OpenRouter alone; left out, a saved configuration keeps its own. */
    val dataPolicy: String? = null,
)

/**
 * POST `/ai/test`: a provider's key, or an Ollama server's address, tried and not kept; a key left out
 * is the one the account saved for the provider. [model] for a provider that lists none; [dataPolicy]
 * is OpenRouter's choice of endpoints, under which the answer names the model's providers that keep no data.
 */
@Serializable
data class AiTestConnectionRequest(
    val provider: String,
    val apiKey: String? = null,
    val baseUrl: String? = null,
    val model: String? = null,
    val dataPolicy: String? = null,
)

/**
 * Whether the provider answered, the models it lists, and what it said where it did
 * not; and, for OpenRouter under the choice of no retention, the providers of the model that keep no data,
 * null where that was not asked or could not be read.
 */
@Serializable
data class AiTestConnectionResponseDto(
    val ok: Boolean,
    val models: List<String>,
    val error: String?,
    val noRetentionProviders: List<String>? = null,
)

// ── Nutrition (packages/shared/src/nutrition.ts) ────────────────────────────

/**
 * Macronutrient triple, grams. On what a day aims at on a diet whose carbohydrate is a ceiling (low-carb,
 * keto), [carbsFloor] is the least the diet holds a day to and [carbs] the ceiling; fat is then what
 * protein and the day's carbohydrate leave. Null elsewhere. On a profile's target (`CalorieTargetMacros`),
 * [fatCeiling] is the fat of a day whose carbohydrate is at the floor: with [fat], at the ceiling, the range
 * a day's fat moves in; null without a band, and from an API that does not say.
 */
@Serializable
data class MacrosDto(
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val carbsFloor: Double? = null,
    val fatCeiling: Double? = null,
)

/** What a plan holds and what it aims at. */
@Serializable
data class PlannedTargetDto(val planned: Double, val target: Double)

/** The grams of each macro a plan holds and aims at. */
@Serializable
data class PlannedTargetMacrosDto(
    val planned: MacrosDto,
    val target: MacrosDto,
    /** The carbohydrate of [planned] as the plan's diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val countedCarbs: Double? = null,
    /** How they are judged: the kinds of the profile now; null for aims alone. */
    val kinds: MacroKindsDto? = null,
)

/** A number of meals out of how many there are. */
@Serializable
data class ShareDto(val meals: Int, val of: Int)

/** The plan an overview is of. */
@Serializable
data class OverviewPlanDto(val id: String, val startDate: String, val durationDays: Int, val dietType: String, val status: String)

/** The shopping lists of a plan: how many, and how many of their entries are ticked. */
@Serializable
data class OverviewShoppingDto(val lists: Int, val entries: Int, val ticked: Int)

/** A day of a plan as its overview counts it. */
@Serializable
data class OverviewDayDto(val date: String, val calories: Double, val target: Double, val skipped: Boolean)

/** What a profile's plan of the moment comes to. */
@Serializable
data class PlanOverviewDto(
    val plan: OverviewPlanDto,
    val energy: PlannedTargetDto,
    val macros: PlannedTargetMacrosDto,
    val eaten: ShareDto,
    val onDiet: ShareDto,
    val favourites: ShareDto,
    val ingredientReuse: Double,
    val shopping: OverviewShoppingDto,
    val days: List<OverviewDayDto>,
)

/** GET `/meal-plans/overview`: the overview, or none for a profile with no plan. */
@Serializable
data class PlanOverviewAnswerDto(val overview: PlanOverviewDto? = null)

/** Full nutrition snapshot — calories plus macros; [carbsFloor] as [MacrosDto] has it, on what a week aims at. */
@Serializable
data class NutritionDto(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val carbsFloor: Double? = null,
)

/** Result of the deterministic calorie engine — rendered, never recomputed here. */
@Serializable
data class CalorieCalculationDto(
    /** Mifflin-St Jeor basal metabolic rate. */
    val bmr: Double,
    /** bmr * activity multiplier (TDEE). */
    val maintenance: Double,
    /** `0.25` | `0.5` | `0.75` | `1.0`, or null when maintaining. */
    val weeklyLossTarget: String? = null,
    /** kcal a day the chosen pace asks for, before any limit. */
    val requestedDeficit: Double,
    /** kcal/day subtracted from maintenance. */
    val dailyDeficit: Double,
    /** What that deficit loses at first, in kilograms a week; nothing for a target at or over maintenance. */
    val weeklyLossKg: Double = 0.0,
    /** Final daily calorie target. */
    val dailyTarget: Double,
    val targetMacros: MacrosDto,
    /** `calculated` | `manual_override`. */
    val source: String,
    /** The lowest a calculated target goes for this profile. */
    val safetyFloor: Double,
    /** The pace asked for more than a quarter of maintenance, or more than 1 % of the body's weight a week, and was slowed. */
    val deficitCapped: Boolean,
    /** From 65 the pace chosen is one of the two faster ones, and counts as 0.5 kg a week. */
    val paceHeldForAge: Boolean = false,
    /** The target was raised to the floor. */
    val safetyFloorApplied: Boolean,
    /** Maintenance itself is under the floor: no loss is planned, the target is maintenance. */
    val maintenanceUnderFloor: Boolean,
    /** The profile asks to lose weight and is under 18 or underweight: no loss is planned, the target is maintenance. */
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
    val proteinHeld: ProteinHeldDto? = null,
    /** What grams that stand come to; null for a profile without them, and from an API that does not say. */
    val grams: GramsComeDto? = null,
)

/**
 * What a profile's grams that stand come to: their energy, how far the day's target stands from it (a target typed beside
 * them, or the maintenance a body planned no loss is held at), and their protein per kilogram of the present weight, with
 * where that is outside what a profile may set (`under` | `over`).
 */
@Serializable
data class GramsComeDto(val calories: Int, val difference: Int, val proteinPerKg: Double, val proteinOutside: String? = null)

/** Protein, fat and carbohydrate in whole grams a day that stand whatever the weight, the pace or the diet (`macroGrams`). */
@Serializable
data class MacroGramsDto(val protein: Int, val fat: Int, val carbs: Int)

/** How a profile's protein (`aim` | `least`), fat and carbohydrate (`aim` | `most`) are judged and planned for (`macroKinds`). */
@Serializable
data class MacroKindsDto(val protein: String, val fat: String, val carbs: String)

/**
 * A named diet's protein held for the body: the diet's share of the target came under the body's least (`lifted`) or
 * over its most (`cut`), and the targets hold it there.
 */
@Serializable
data class ProteinHeldDto(
    /** `lifted` | `cut`. */
    val held: String,
    /** Grams a day. */
    val grams: Int,
    /** The grams for each kilogram of the weight they are counted on. */
    val perKg: Double,
    /** Counted on the body's own weight; otherwise on the weight at a BMI of 25, under the body's. */
    val onRealWeight: Boolean,
)

/** A figure of fibre, sugars, salt or saturated fat, in grams: [atLeast] where a part of what it sums gives none. */
@Serializable
data class LabelFigureDto(val grams: Double, val atLeast: Boolean)

/** Fibre, sugars, salt and saturated fat of a serving, a meal or a day; null where nothing of it gives the figure. */
@Serializable
data class LabelTotalsDto(
    val fiber: LabelFigureDto? = null,
    val sugars: LabelFigureDto? = null,
    val salt: LabelFigureDto? = null,
    val saturatedFat: LabelFigureDto? = null,
)

/**
 * What a profile allows or aims at of them, in grams a day; null where it sets nothing. None has a
 * default: the API takes all four, a null one included, and a request writes no value equal to its
 * default.
 */
@Serializable
data class LabelLimitsDto(
    val saltAtMost: Double?,
    val fiberAtLeast: Double?,
    val saturatedFatAtMost: Double?,
    val sugarsAtMost: Double?,
) {
    companion object {
        val NONE = LabelLimitsDto(saltAtMost = null, fiberAtLeast = null, saturatedFatAtMost = null, sugarsAtMost = null)
    }
}

/**
 * A limit of the profile that a day crosses: [nutrient] `fiber` | `sugars` | `salt` |
 * `saturatedFat`, [kind] `atMost` | `atLeast`, and what the day comes to.
 */
@Serializable
data class LabelLimitNoteDto(val nutrient: String, val kind: String, val limit: Double, val figure: LabelFigureDto)

// ── Profiles (packages/shared/src/profile.ts) ───────────────────────────────

@Serializable
data class ProfilePreferencesDto(
    val favoriteIngredientIds: List<String> = emptyList(),
    val excludedIngredientIds: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    /**
     * Ingredients the profile would rather not eat: a recipe holding one is taken only where
     * every recipe left for the meal does. To rule one out there is [excludedIngredientIds].
     */
    val dislikedIngredientIds: List<String> = emptyList(),
    val preferredCuisines: List<String> = emptyList(),
    val maxConsecutiveDaysSameMeal: Int = 2,
    val maxTimesPerWeekSameMeal: Int = 3,
    /**
     * The most meals of a day, and of any seven days of a plan, with the same kind of protein; null
     * for no limit, which is what a profile starts with.
     */
    val maxMealsPerDaySameKind: Int? = null,
    val maxMealsPerWeekSameKind: Int? = null,
    /** The kinds of protein held to numbers of their own. */
    val kindLimits: List<KindLimitDto> = emptyList(),
    val inventoryBiasResetEvery: Int = 5,
    /** The limits of fibre, sugars, salt and saturated fat a day of a plan or of the diary is noted against. */
    val labelLimits: LabelLimitsDto = LabelLimitsDto.NONE,
    /** Breakfasts without meat or fish: what the form of a new plan starts from; off from an API that does not say. */
    val meatlessBreakfasts: Boolean = false,
    /** Sweet breakfasts, the same way. */
    val sweetBreakfasts: Boolean = false,
)

/**
 * A kind of protein held to numbers of its own (packages/shared `KindLimit`): `chicken` | `turkey` |
 * `beef` | `pork` | `fish` | `seafood` | `eggs` | `dairy` | `legumes`. Both numbers are always sent, a
 * null one being the profile's own for every kind.
 */
@Serializable
data class KindLimitDto(val kind: String, val perDay: Int?, val perWeek: Int?)

/** The split of a day's energy a profile on the `custom` diet aims at, in percent. */
@Serializable
data class MacroSplitDto(val protein: Int, val fat: Int, val carbs: Int)

@Serializable
data class ProfileDto(
    val id: String,
    val userId: String,
    val name: String,
    val age: Int,
    /** `male` | `female`, or null. */
    val sex: String? = null,
    val heightCm: Double,
    val weightKg: Double,
    /** The weight the profile works towards, in kg; null when it named none. */
    val targetWeightKg: Double? = null,
    /** The day (`YYYY-MM-DD`) the profile wants to weigh it by; null where it named none, or the instance keeps none. */
    val targetWeightBy: String? = null,
    /** Whether the diary shows each meal's share of the day on a day no plan holds; off from an instance that does not say. */
    val mealShares: Boolean = false,
    /** `sedentary` | `light` | `moderate` | `active` | `very_active`. */
    val activityLevel: String,
    /** Platform `DietType` enum, e.g. `balanced` | `high_protein` | `keto` | `custom` … */
    val dietType: String,
    /** `0.25` | `0.5` | `0.75` | `1.0`, or null. */
    val weeklyLossTarget: String? = null,
    /** Manual kcal target; overrides the calculated value when set. */
    val manualCalorieTarget: Int? = null,
    /** Default meal count (2-5) for new plans. */
    val mealCount: Int,
    /** How often the profile is reminded to log its weight: `off` | `daily` | `weekly`. */
    val weightReminderCadence: String,
    /** What the profile aims to drink a day, in ml; null for no target. */
    val waterTargetMl: Int? = null,
    /** Whether the profile tracks water: off, the app shows none of its water and no reminder to drink comes. */
    val waterTracking: Boolean = true,
    /** Reminded at 6 pm the day before a dish its plan cooks for two days or two meals. */
    val cookingReminders: Boolean = true,
    /** Reminded to drink while the day's water falls behind its target. */
    val waterReminders: Boolean = false,
    /** Reminded in the evening of a day with nothing in its diary and nothing of a plan eaten; not from an API that does not say. */
    val diaryReminders: Boolean = false,
    /** The hour of the evening that reminder comes at, by the account's time zone. */
    val diaryReminderHour: Int = DIARY_REMINDER_DEFAULT_HOUR,
    /** The profile keeps the diary alone: the planner's settings and cards out of sight; not from an API that does not say. */
    val diaryOnly: Boolean = false,
    /** Grams that stand as the macro targets; null for the diet's targets, and from an API that does not say. */
    val macroGrams: MacroGramsDto? = null,
    /** How the macro targets are judged and planned for; null for aims alone, and from an API that does not say. */
    val macroKinds: MacroKindsDto? = null,
    /**
     * The kind of each day of its week, Monday first (`normal`, `rest`, `training`); null for a week of usual days, and
     * from an API that does not say.
     */
    val weekKinds: List<String>? = null,
    /** The split of energy on the `custom` diet; null on another diet that kept none. */
    val customMacroSplit: MacroSplitDto? = null,
    /** The custom diet's protein in grams a kilogram of the weight; null where the split is the way. */
    val customProteinPerKg: Double? = null,
    val preferences: ProfilePreferencesDto = ProfilePreferencesDto(),
    /** The correction of the target the real expenditure brought, in kcal a day; null where none is kept. */
    val expenditureCorrectionKcal: Int? = null,
    /** The newest weight came down to the target weight while the pace still loses, the target not typed in. */
    val targetWeightReached: Boolean = false,
    /** The day (`YYYY-MM-DD`) the offer to keep the weight comes back, where it was put off. */
    val targetReachedLaterUntil: String? = null,
    val createdAt: String,
    val updatedAt: String,
)

/**
 * A new profile (`POST /profiles`). Every field the form shows is sent, an empty one as null, so
 * that a choice of none (no pace of loss, no sex given, no own target) is the profile's own and not
 * the API's default.
 */
@Serializable
data class NewProfileDto(
    val name: String,
    val age: Int,
    val sex: String?,
    val heightCm: Double,
    val weightKg: Double,
    val targetWeightKg: Double?,
    val activityLevel: String,
    val dietType: String,
    val weeklyLossTarget: String?,
    val manualCalorieTarget: Int?,
    val mealCount: Int,
    val weightReminderCadence: String,
    val waterTargetMl: Int?,
    val waterTracking: Boolean,
    val cookingReminders: Boolean,
    val waterReminders: Boolean,
    val customMacroSplit: MacroSplitDto?,
    /** Sent only where protein is per kilogram: an API that came before it refuses no profile that leaves it out. */
    val customProteinPerKg: Double? = null,
    /** Sent only where the profile keeps the diary alone, which only an instance that names it is offered. */
    val diaryOnly: Boolean = false,
    /** Sent only where grams that stand set the targets, which only an instance that names them is offered. */
    val macroGrams: MacroGramsDto? = null,
    /** Sent only where a target is a limit, which only an instance that names the kinds is offered. */
    val macroKinds: MacroKindsDto? = null,
    /** Sent only where the week has training or rest days, which only an instance that names the week is offered. */
    val weekKinds: List<String>? = null,
    /** Sent only where the reminder to write the day down is on, which only an instance that names it is offered. */
    val diaryReminders: Boolean = false,
    /** Sent only where it is another hour than the API's, which only an instance that names the reminder is offered. */
    val diaryReminderHour: Int = DIARY_REMINDER_DEFAULT_HOUR,
    val preferences: NewProfilePreferencesDto,
)

/**
 * What a new profile is given of its preferences: its allergens, and the limits on how often a plan
 * repeats itself where the form asked for them; the API sets the rest.
 */
@Serializable
data class NewProfilePreferencesDto(
    val allergens: List<String>,
    val maxConsecutiveDaysSameMeal: Int? = null,
    val maxTimesPerWeekSameMeal: Int? = null,
    val maxMealsPerDaySameKind: Int? = null,
    val maxMealsPerWeekSameKind: Int? = null,
    val kindLimits: List<KindLimitDto>? = null,
    val labelLimits: LabelLimitsDto? = null,
    val inventoryBiasResetEvery: Int? = null,
    val meatlessBreakfasts: Boolean? = null,
    val sweetBreakfasts: Boolean? = null,
)

/**
 * Some of a profile's preferences (`PATCH /profiles/:id/preferences`): the ones set, and no other. A limit on a kind of
 * protein is set as a JSON value, null among them where the limit is taken away.
 */
@Serializable
data class ProfilePreferencesPatchDto(
    val favoriteIngredientIds: List<String>? = null,
    val excludedIngredientIds: List<String>? = null,
    val allergens: List<String>? = null,
    val dislikedIngredientIds: List<String>? = null,
    val preferredCuisines: List<String>? = null,
    val maxConsecutiveDaysSameMeal: Int? = null,
    val maxTimesPerWeekSameMeal: Int? = null,
    val maxMealsPerDaySameKind: JsonElement? = null,
    val maxMealsPerWeekSameKind: JsonElement? = null,
    val kindLimits: List<KindLimitDto>? = null,
    val inventoryBiasResetEvery: Int? = null,
    /** The limits from labels it names, each alone: a value, or null where it is turned off. */
    val labelLimits: JsonObject? = null,
    val meatlessBreakfasts: Boolean? = null,
    val sweetBreakfasts: Boolean? = null,
)

/**
 * Some parts of a profile (`PATCH /profiles/:id`), as a form that keeps each change sends them: a part set is sent as
 * a JSON value, null among them where the part is emptied, and a part left out (null here) is not sent at all.
 */
@Serializable
data class ProfilePatchDto(
    val name: JsonElement? = null,
    val age: JsonElement? = null,
    val sex: JsonElement? = null,
    val heightCm: JsonElement? = null,
    val weightKg: JsonElement? = null,
    val targetWeightKg: JsonElement? = null,
    val targetWeightBy: JsonElement? = null,
    val mealShares: JsonElement? = null,
    val waterTargetMl: JsonElement? = null,
    val waterTracking: JsonElement? = null,
    val activityLevel: JsonElement? = null,
    val dietType: JsonElement? = null,
    val weeklyLossTarget: JsonElement? = null,
    val manualCalorieTarget: JsonElement? = null,
    val customMacroSplit: JsonElement? = null,
    val customProteinPerKg: JsonElement? = null,
    val mealCount: JsonElement? = null,
    val weightReminderCadence: JsonElement? = null,
    val cookingReminders: JsonElement? = null,
    val waterReminders: JsonElement? = null,
    val diaryOnly: JsonElement? = null,
    val macroGrams: JsonElement? = null,
    val macroKinds: JsonElement? = null,
    val weekKinds: JsonElement? = null,
    val diaryReminders: JsonElement? = null,
    val diaryReminderHour: JsonElement? = null,
)

/**
 * What typed figures come to (`POST /profiles/calories`), before there is a profile or without
 * changing one: the same fields as a profile's, nothing kept.
 */
@Serializable
data class CaloriePreviewRequestDto(
    val age: Int,
    val sex: String?,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: String,
    val dietType: String,
    val customMacroSplit: MacroSplitDto?,
    val weeklyLossTarget: String?,
    val manualCalorieTarget: Int?,
    /** Sent only where protein is per kilogram. */
    val customProteinPerKg: Double? = null,
    /** Sent only where grams that stand set the targets. */
    val macroGrams: MacroGramsDto? = null,
)

/** The calculation for the typed figures, and the same body at each pace of loss, slowest first. */
@Serializable
data class CaloriePreviewDto(val calculation: CalorieCalculationDto, val paces: List<CalorieCalculationDto>)

// ── Notifications (packages/shared/src/notification.ts) ─────────────────────

/**
 * A notification of one of the account's profiles. [type] is `weight_reminder` (its [payload] holds
 * `daysSinceLastEntry`) or `preferences_review` (the ingredients and recipes it had marked that the
 * catalogue no longer has).
 */
@Serializable
data class NotificationDto(
    val id: String,
    val profileId: String,
    val type: String,
    val payload: JsonElement? = null,
    val readAt: String? = null,
    val createdAt: String,
)

/** How many rows a change touched. */
@Serializable
data class UpdatedDto(val updated: Int)

// ── Weights (packages/shared/src/weight.ts) ─────────────────────────────────

/** A weight logged for a profile, in kilograms whatever unit the account reads it in. */
@Serializable
data class WeightEntryDto(
    val id: String,
    val profileId: String,
    val kg: Double,
    /** When the weight was taken (ISO-8601). */
    val recordedAt: String,
    val createdAt: String,
)

/**
 * A day of a profile's weights, as a chart draws it, in the time zone the client named: its last
 * entry, and the mean of the seven days of the calendar that end with it, both in kilograms to the
 * hundredth.
 */
@Serializable
data class WeightDayDto(
    /** The day (`YYYY-MM-DD`). */
    val date: String,
    val kg: Double,
    val mean: Double,
)

/** POST `/weights`: a weight of a profile, taken at [recordedAt] (an instant as ISO 8601). */
@Serializable
data class LogWeightRequest(val profileId: String, val kg: Double, val recordedAt: String)

// ── Water (packages/shared/src/water.ts) ────────────────────────────────────

/** One entry of water: what "Usuń ostatni wpis" names and removes. */
@Serializable
data class WaterEntryDto(
    val id: String,
    val ml: Int,
    /** When it was written (ISO-8601). */
    val at: String,
)

/** What one of the days up to the asked one holds. */
@Serializable
data class WaterDayPointDto(
    /** The day (`YYYY-MM-DD`). */
    val day: String,
    val ml: Int,
)

/** The water of a profile's day: in all against the profile's target, its last entry, and the seven days that end with it. */
@Serializable
data class WaterDayDto(
    val day: String,
    val ml: Int,
    /** The profile's target a day, in millilitres; null where it names none. */
    val target: Int?,
    val entries: Int,
    val last: WaterEntryDto?,
    /** The seven days that end with this one, the oldest first. */
    val days: List<WaterDayPointDto>,
)

@Serializable
data class AddWaterRequest(val profileId: String, val day: String, val ml: Int)

// ── The week in sum (packages/shared/src/summary.ts) ────────────────────────

/**
 * What the diary and the weights say of what a profile really uses, worked out once a week:
 * [state] is `too_little`, `near`, `proposed`, `later` or `kept`.
 */
@Serializable
data class ExpenditureDto(
    val state: String,
    val days: Int,
    val weights: Int,
    /** The expenditure worked out, in kcal a day; null with too little to go by. */
    val estimate: Int?,
    /** How much the fitted weight changed a week, in kg, falling below zero; null where none was fitted, and from an older instance. */
    val kgPerWeek: Double? = null,
    /** The formula's maintenance, with no correction. */
    val maintenance: Int,
    /** The correction proposed or kept, in kcal a day against the formula; null where there is none. */
    val correction: Int?,
    /** The daily target as it stands, and as it would with the correction proposed. */
    val target: Int,
    val targetCorrected: Int?,
    /** The correction would take the target lower than the engine lets it go, and it stops there. */
    val held: Boolean = false,
    val checkedOn: String?,
    val laterUntil: String?,
)

/** The profile whose real expenditure is acted on. */
@Serializable
data class ExpenditureRequest(val profileId: String)

/** The water of a week: the days that hold some, what they hold on average, and how many reached the target. */
@Serializable
data class WeekWaterDto(
    val counted: Int,
    /** In millilitres; null where no day holds water. */
    val averageMl: Int?,
    /** The profile's target a day; null where it names none. */
    val target: Int?,
    val reached: Int,
)

/** Where a profile's weights lead: the fitted line's pace a week, the weight worked towards, and the day it is reached. */
@Serializable
data class WeightTrendDto(
    val kgPerWeek: Double?,
    val targetKg: Double?,
    /** The day (`YYYY-MM-DD`) the line reaches the target weight; null where it is flat, leads away or gets there out of sight. */
    val reachesTargetOn: String?,
    /** The line leads to the target weight and reaches it later than the API names a day for; an older instance does not say so. */
    val targetOutOfSight: Boolean = false,
    /** The day (`YYYY-MM-DD`) the profile wants to weigh its target weight by; null where it names none. */
    val targetBy: String? = null,
    /** How many weeks, rounded, before that day the line reaches the target weight: negative after it; null where either day is not known. */
    val weeksBeforeTargetBy: Int? = null,
)

/** What the days of a week aim at on average, with the band and the kinds of the macros of its last day. */
@Serializable
data class WeekTargetDto(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val carbsFloor: Double? = null,
    val kinds: MacroKindsDto? = null,
)

/** A profile's week in sum: what its days ate on average against their targets, what they drank, where the weight leads. */
@Serializable
data class WeekSummaryDto(
    val from: String,
    val to: String,
    /** The days with an entry or an eaten meal, and those with neither, which no average counts. */
    val counted: Int,
    val empty: Int,
    val eaten: NutritionDto?,
    /** The same days' carbohydrate as their diet counts it, on average: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val eatenCountedCarbs: Double? = null,
    val target: WeekTargetDto?,
    val withinTarget: Int,
    /** What the days drank; null for a profile that does not track water. */
    val water: WeekWaterDto? = null,
    val weight: WeightTrendDto,
)

// ── Ingredients (packages/shared/src/ingredient.ts) ─────────────────────────

/**
 * An ingredient of the catalogue: its name in the language asked for, the unit it is weighed or
 * measured in, and what turns another unit into that one.
 */
@Serializable
data class IngredientDto(
    val id: String,
    val name: String,
    val category: String,
    /** `g` | `ml` | `piece`. */
    val canonicalUnit: String,
    /** What 100 of [canonicalUnit] hold, in kcal. */
    val caloriesPer100: Double? = null,
    /** The grams a piece of it weighs, where a piece has a weight. */
    val gramsPerPiece: Double? = null,
    /** The grams a millilitre of it weighs, where it is weighed and measured both. */
    val density: Double? = null,
    /** What a piece of it is called where it is counted: `piece` | `slice` | `clove` | `handful`. */
    val displayUnit: String? = null,
    /** What a pack it is sold in holds, in [canonicalUnit]; none where it is not sold in packs, or from an API that does not say it. */
    val packSize: Double? = null,
    val allergens: List<String> = emptyList(),
    /**
     * The units an amount of it can be given in, in a recipe of one's own: those the API converts
     * into [canonicalUnit], that one first.
     */
    val recipeUnits: List<String>,
    /**
     * The units the pantry takes it in, the one to offer first first: what is counted ([displayUnit])
     * in its pieces alone. An amount in another unit is refused with `UNIT_NOT_CONVERTIBLE`.
     */
    val pantryUnits: List<String>,
    /** The ids of the foods of its kin, offered beside it where it is added to the foods to avoid; none from an API that does not say it. */
    val kin: List<String> = emptyList(),
)

// ── Pantry (packages/shared/src/inventory.ts) ───────────────────────────────

/** A row of a profile's pantry: how much of an ingredient it holds, in the row's own unit. */
@Serializable
data class InventoryItemDto(
    val id: String,
    val ingredient: IngredientDto,
    /** How much of it the row holds, exactly, in [unit]. */
    val quantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    /** The quantity as it is shown: rounded, a piece called what the ingredient calls it. */
    val display: DisplayAmountDto,
    /** The day it is best eaten before (yyyy-MM-dd); null where none is kept. */
    val bestBefore: String? = null,
    /** In the freezer: a package of its own beside what is fresh of the ingredient; a food may have many. */
    val frozen: Boolean = false,
    /** Fresh stock that holds food taken out of the freezer ("Wyjęte"), the day it was: never frozen again. */
    val thawedOn: String? = null,
    /**
     * Fresh stock past [bestBefore] that the user said is still good: it counts at home again until its day or
     * amount is changed; none from an API that does not say it.
     */
    val keptPastDate: Boolean = false,
)

/**
 * POST `/inventory/:id/still-good`: fresh stock past its day is still good, until [bestBefore] where one is given,
 * or until its day or amount is changed where none is.
 */
@Serializable
data class StillGoodRequest(val bestBefore: String? = null)

/**
 * A food of what eating took, or would take, off the pantry, each amount as a row of the pantry shows it: what is
 * counted in its pieces, the rest to the gram or millilitre. What is shown as taken is what is taken.
 */
@Serializable
data class EatenFromPantryDto(
    val ingredientId: String,
    val name: String,
    /** What the meal or the entry ate of it, rounded as it is taken. */
    val eaten: DisplayAmountDto,
    /** What the pantry holds of it fresh now. */
    val held: DisplayAmountDto,
    /** What is taken: of an offer the lesser of the two, of what was taken what it took. */
    val taken: DisplayAmountDto,
    /**
     * Of a meal of a joint plan: the part of [taken] the other person's pantry lends, what this person's own pantry
     * lacks, and whose pantry that is; null where nothing is lent.
     */
    val borrowed: BorrowedFromPantryDto? = null,
)

/** A part of what eating took, or would take, off the pantry of the other person of a joint plan, and their name. */
@Serializable
data class BorrowedFromPantryDto(val amount: DisplayAmountDto, val from: String)

/**
 * What eating a meal of a plan, or an entry of the diary of an ingredient or a recipe, does to the pantry on a day no
 * shopping list covers ("Zdejmij ze spiżarni to, co zjedzono"): nothing by itself. [offer] is what taking it would
 * take now; [taken] what was taken, which giving it back returns. [profileName] says whose pantry it is.
 */
@Serializable
data class EatenPantryDto(
    val profileName: String = "",
    val offer: List<EatenFromPantryDto> = emptyList(),
    val taken: List<EatenFromPantryDto> = emptyList(),
)

/**
 * POST `/inventory`: some of an ingredient put into a profile's pantry, in [unit], and added to the
 * row of that ingredient and unit where there is one. A [bestBefore] left out leaves that row's day.
 */
@Serializable
data class UpsertInventoryItemRequest(
    val profileId: String,
    val ingredientId: String,
    val quantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    val bestBefore: String? = null,
    /** Into the freezer, as packages of their own beside what is fresh of the ingredient; left out for what is fresh. */
    val frozen: Boolean = false,
    /** How many packages what goes into the freezer is split into; left out for one. */
    val portions: Int = 1,
)

/**
 * GET `/inventory/{id}/portion`: the size to freeze a row in, the most the profile's plans eat of its food in two days
 * from tomorrow on, in [unit] (the row's where it converts); null where no plan takes the food from packs.
 */
@Serializable
data class InventoryPortionDto(val portion: Int? = null, val unit: String)

/** POST `/inventory/{id}/freeze`: a fresh row put into the freezer, split into [portions] packages; left out for one. */
@Serializable
data class FreezePantryRowRequest(val portions: Int = 1)

/**
 * PATCH `/inventory/:id`: what changed of a row, nothing else: its quantity in the row's unit, and
 * its best-before day (yyyy-MM-dd), [JsonNull] where it has none any more.
 */
@Serializable
data class PatchInventoryItemRequest(val quantity: Double? = null, val bestBefore: JsonElement? = null)

// ── Recipes (packages/shared/src/recipe.ts) ─────────────────────────────────

/**
 * An amount as it is shown: rounded, in `g` | `ml` | `piece` | `slice` | `clove` | `handful`, and
 * what it weighs where it is shown in pieces of some kind.
 */
@Serializable
data class DisplayAmountDto(val quantity: Double, val unit: String, val grams: Double? = null)

@Serializable
data class RecipeIngredientDto(
    val ingredientId: String,
    /** The ingredient's name in the language the request asked for. */
    val name: String,
    val quantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    /** The quantity as it is shown. */
    val display: DisplayAmountDto,
    val note: String? = null,
)

/** Where a recipe taken in from somewhere else is from, and the licence it may be passed on under. */
@Serializable
data class RecipeSourceDto(val url: String? = null, val license: String)

@Serializable
data class RecipeDto(
    val id: String,
    val title: String,
    val description: String,
    val servings: Int,
    /** Platform `MealType` values, e.g. `breakfast` | `lunch` | `dinner` | `snack` | `second_breakfast`. */
    val mealTypes: List<String>,
    val dietTags: List<String>,
    val ingredients: List<RecipeIngredientDto>,
    val steps: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    /** `easy` | `medium` | `hard`. */
    val difficulty: String,
    /** The cuisine the recipe belongs to, when it belongs to one. */
    val cuisine: String? = null,
    val allergens: List<String>,
    /** Per-serving nutrition, engine-computed. */
    val nutritionPerServing: NutritionDto,
    /** Fibre, sugars, salt and saturated fat of a serving; none from an instance that does not give them. */
    val labelPerServing: LabelTotalsDto? = null,
    /** `seed` | `ai` | `swap` | `curated` | `manual`. */
    val origin: String,
    /**
     * `written`: a recipe of the user's a model wrote; `changed`: one in which a model chose the
     * ingredient swapped in, or reworded the text around it; null otherwise.
     */
    val byModel: String? = null,
    /** To be shown with a recipe taken in from somewhere else; null for one written here. */
    val source: RecipeSourceDto? = null,
    /**
     * In the list of the account's own: it was put before the curators already, by its owner or,
     * one the instance's model wrote, by itself as it was written.
     */
    val submitted: Boolean = false,
    /** What is drawn for the dish, one of the contract's `DishKind`; null from an instance that does not say. */
    val dish: String? = null,
    /** What the dish is: as set on it, or as its ingredients and title suggest; null from an instance that does not say. */
    val traits: DishTraitsDto? = null,
)

/** A dish's taste (`savoury` | `sweet`), form (`plate` | `soup` | `salad` | `sandwich` | `porridge_dessert`) and starch base. */
@Serializable
data class DishTraitsDto(
    val taste: String,
    val form: String,
    /** `none` | `rice` | `pasta` | `potatoes` | `groats` | `bread`. */
    val starchBase: String,
)

/**
 * POST `/recipes/drafts/from-prompt`: a recipe of the account's own a model writes from these
 * choices, none of them a text of the user's. What is left null is the model's to choose; the
 * profile's allergens hold whatever is chosen.
 */
@Serializable
data class AiDraftRecipeRequest(
    val profileId: String,
    val mealType: String? = null,
    val dietType: String? = null,
    val cuisine: String? = null,
    val cookingMethod: String? = null,
    val complexity: String? = null,
    /** What a serving is to hold, 200 to 1200 kcal. */
    val kcalTarget: Int? = null,
    /** The most minutes of preparing and cooking, 5 to 120. */
    val prepTimeMaxMinutes: Int? = null,
    val useFavoriteIngredients: Boolean = false,
    val respectExclusions: Boolean = true,
    val addToFavorites: Boolean = true,
)

/** The recipe a model wrote, with the nutrition the engine worked out, and what the model was. */
@Serializable
data class AiDraftRecipeResponseDto(val recipe: RecipeDto, val aiMeta: AiGenerationMetaDto)

/** A line of a recipe written by hand: how much of an ingredient of the catalogue, in [unit], with a note where there is one. */
@Serializable
data class OwnRecipeLineDto(
    val ingredientId: String,
    val quantity: Double,
    /** `g` | `ml` | `piece`, one of the ingredient's `recipeUnits`. */
    val unit: String,
    val note: String? = null,
)

/** POST `/recipes/preview`: what a serving of a recipe being written would hold. */
@Serializable
data class OwnRecipePreviewRequest(
    val servings: Int,
    val ingredients: List<OwnRecipeLineDto>,
    /** The title as written so far, which the dish's traits are proposed from with the ingredients. */
    val title: String = "",
)

/** What a serving of a recipe being written would hold, its allergens and the diets it fits, as the engine works them out. */
@Serializable
data class OwnRecipePreviewDto(
    val nutritionPerServing: NutritionDto,
    val allergens: List<String>,
    val dietTags: List<String>,
    val labelPerServing: LabelTotalsDto? = null,
    /** The traits the ingredients and the title suggest; null from an instance that does not propose them. */
    val traits: DishTraitsDto? = null,
)

/**
 * POST `/recipes` and PUT `/recipes/:id`: a recipe of the account's own written by hand, or a new
 * version of one, in the language of the request.
 */
@Serializable
data class OwnRecipeRequest(
    val title: String,
    val description: String,
    val steps: List<String>,
    val servings: Int,
    val mealTypes: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    /** `easy` | `medium` | `hard`. */
    val difficulty: String,
    val ingredients: List<OwnRecipeLineDto>,
    /** The kitchen the recipe belongs to; none where it belongs to none. */
    val cuisine: String? = null,
    /** What the dish is, as the writer chose or left the proposal; each null is read as proposed. */
    val taste: String? = null,
    val form: String? = null,
    val starchBase: String? = null,
)

/** The details of `RECIPE_INVALID`: each rule the recipe would break, by its place. */
@Serializable
data class RecipeProblemsDto(val problems: List<RecipeProblemDto>)

/** A rule a recipe would break: where (`titles.en`, `steps.en[3]`, `ingredients[0].quantity`) and which. */
@Serializable
data class RecipeProblemDto(val path: String, val rule: String)

/** The details of `RECIPE_ALREADY_YOURS`: the recipe of the account's own that has these ingredients already. */
@Serializable
data class AlreadyYoursDto(val recipeId: String)

/** Paginated recipe list — returned by `GET /recipes`. */
@Serializable
data class RecipeSearchPageDto(
    val items: List<RecipeDto>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
)

// ── Meal plans (packages/shared/src/meal-plan.ts) ───────────────────────────

/** A line of a meal: what the meal takes of an ingredient, scaled and rounded to the meal. */
@Serializable
data class PlannedIngredientDto(
    val ingredientId: String,
    val name: String,
    val quantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    val display: DisplayAmountDto,
    val note: String? = null,
    /** Of the amount, what is the rest of a pack the meal finishes in a plan that wastes less; absent where there is none. */
    val rest: RestOfPackDto? = null,
    /**
     * Of a person's own plate of a dish both people of a joint plan eat: how much of the ingredient their
     * portion holds against the recipe's proportion, from half to one and a half; absent where it is the recipe's.
     */
    val share: Double? = null,
)

/** The rest of a pack in a line of a meal: in the line's unit, and as it is shown. */
@Serializable
data class RestOfPackDto(val quantity: Double, val display: DisplayAmountDto)

/** Set when a model chose the recipe of a meal: the reason it gave, when it gave one. */
@Serializable
data class ModelPickDto(val reason: String? = null)

/** A single scheduled meal within a plan day. */
@Serializable
data class PlannedMealDto(
    val id: String,
    val mealType: String,
    /** Null for a meal of the user's own. */
    val recipe: RecipeDto? = null,
    /**
     * What this meal takes of each ingredient, scaled to the meal, where [recipe] holds the
     * recipe as written for its own servings. Empty for a meal of the user's own.
     */
    val ingredients: List<PlannedIngredientDto>,
    /** `CATALOGUE` | `USER_CUSTOM`. */
    val source: String,
    /** Display name for a custom meal (null for catalogue meals). */
    val customName: String? = null,
    val servings: Double,
    /** The multiplier a rebalance gave the meal; the amount eaten is servings * quantityScale. */
    val quantityScale: Double,
    /** Mark-eaten timestamp, or null. */
    val eatenAt: String? = null,
    /** The user's hold on its portion ("Zablokuj porcję"): no sizing of its day moves it until it is taken off. */
    val portionHeld: Boolean = false,
    /** True when a swapped-in favourite is off the plan's diet type. */
    val dietOverride: Boolean,
    /**
     * What the profile has ruled out since the meal was planned (`allergen` | `excluded_ingredient` | `avoided`), or
     * that the dish does not fit the diet the profile has now (`diet`): the meal stays, and says so.
     */
    val restrictionConflicts: List<String>,
    /** The meal's ingredients the profile would rather not eat, as the profile has them now. */
    val dislikedIngredientIds: List<String>,
    val modelPick: ModelPickDto? = null,
    /**
     * In a plan made for cooking ahead: `cook` on the meal cooked for the next one as well,
     * `cooked` on the meal eaten from it; null otherwise.
     */
    val cookAhead: String? = null,
    /** The other meals of its cooking and what all of them together take; null where it is cooked for itself. */
    val cooking: MealCookingDto? = null,
    /** A macronutrient of a meal of one's own was left out and estimated. */
    val estimated: Boolean = false,
    /** Effective: per-serving macros * servings * quantityScale. */
    val nutrition: NutritionDto,
    /** Fibre, sugars, salt and saturated fat of the meal as it is eaten; none for a meal of one's own. */
    val label: LabelTotalsDto? = null,
    /**
     * A meal of a joint plan both people eat: the same dish at the same day and time of day of the
     * other plan, each with a portion of their own. Null for a meal of this plan alone.
     */
    val shared: SharedMealOfDto? = null,
    /**
     * A leftover: what was left of the meal at the place [LeftoverOfDto] names, eaten here in the place of
     * the dish planned; null for every other meal.
     */
    val leftover: LeftoverOfDto? = null,
    /**
     * Where what was left of this meal is eaten, a leftover, and whether that is the rest of a pot cooked already,
     * beside a portion that stays the meal's own; null where nothing of it was carried.
     */
    val carriedTo: CarriedToDto? = null,
    /**
     * Whether what is left of this meal can go to a meal of the next day: null where it cannot at all;
     * `ok`, or why the next day cannot take it: `no_day` | `skipped` | `no_meal`.
     */
    val leftoverOffer: String? = null,
    /**
     * What is put on this person's plate beside the dish of a meal both eat, where the shared dishes leave their
     * day off its split; null where nothing is. Not in [nutrition], which is the dish's: the day counts both.
     */
    val topping: MealToppingDto? = null,
    /**
     * Of a meal eaten from a pot cooked already, not eaten itself: what was cooked for it, what its portion leaves in
     * the pot, whether the pot holds its portion where its day would give it more, and where the rest could go.
     */
    val pot: PotDto? = null,
)

/** Where a meal's rest is eaten (`PlannedMeal.carriedTo`); [fromPot] where it is the rest of the meal's pot. */
@Serializable
data class CarriedToDto(val date: String, val mealType: String, val fromPot: Boolean = false)

/**
 * The pot cooked already a meal is eaten from (`PlannedMeal.pot`): the day it was cooked, what it holds for the meal
 * and what the meal's portion leaves in it, in servings as eaten; [held] where the pot holds the portion that its day
 * would make bigger; [offer] where the rest could go: `ok`, or why the next day cannot take it (`no_day` | `skipped` |
 * `no_meal`), null where nothing is left or it went already.
 */
@Serializable
data class PotDto(
    val cookedOn: String,
    val cooked: Double,
    val rest: Double,
    val held: Boolean = false,
    val offer: String? = null,
)

/** A topping on one person's plate: the food and amount, and what that holds. */
@Serializable
data class MealToppingDto(val ingredient: PlannedIngredientDto, val nutrition: NutritionDto)

/** The meal a leftover was left of, by its day and time of day; [undoable] while the leftover is not eaten. */
@Serializable
data class LeftoverOfDto(val date: String, val mealType: String, val undoable: Boolean)

/** The other person's meal of a shared meal, as their plan holds it; [servings] as eaten. */
@Serializable
data class OtherPortionDto(
    val mealId: String,
    val planId: String,
    val profileName: String,
    val servings: Double,
    val calories: Double,
    val eaten: Boolean,
    /** What the other person's portion takes of each ingredient, on their own plate. */
    val ingredients: List<PlannedIngredientDto> = emptyList(),
)

/**
 * What a meal of a joint plan shares with the other plan: the other person's portion, and what the
 * dish takes in all, [pot] (both portions, or both cookings where the dish is cooked ahead). [apart]
 * is each portion cooked on its own; otherwise the dish is cooked in one pot and split by weight.
 */
@Serializable
data class SharedMealOfDto(
    val id: String,
    val apart: Boolean,
    val with: OtherPortionDto,
    val pot: List<PlannedIngredientDto>,
)

/**
 * The plan of the other profile a plan was made together with, and whether the dishes both eat are cooked each portion
 * apart ([cookApart]), the plan's own setting, which a dish shared from now takes; false from an API that does not say it.
 */
@Serializable
data class JointPlanDto(val planId: String, val profileId: String, val profileName: String, val cookApart: Boolean = false)

/** Another meal of a meal's cooking. */
@Serializable
data class CookedPlaceDto(val mealId: String, val date: String, val mealType: String, val eaten: Boolean)

/** The other meals a dish is cooked with, the first the one it is cooked at where this is eaten from it, and what all of them take. */
@Serializable
data class MealCookingDto(val with: List<CookedPlaceDto>, val ingredients: List<PlannedIngredientDto>)

/** A meal named by its day and time of day. */
@Serializable
data class MealPlaceDto(val date: String, val mealType: String)

/** What a change of a dish does to the other meals of its cooking: those that take the new dish, and those that stay as they are. */
@Serializable
data class CookingChangeDto(val changes: List<MealPlaceDto>, val stays: List<MealPlaceDto>)

@Serializable
data class LockedSlotDto(val mealType: String, val recipeId: String)

/** What was asked of one day of a plan, where it differs from the plan; null on a day asked nothing of. */
@Serializable
data class MealPlanDayOverridesDto(
    val mealCount: Int? = null,
    val skip: Boolean? = null,
    val calorieTarget: Int? = null,
    /** `normal` | `rest` | `training`. */
    val dayType: String? = null,
    val cookTimeBudgetMinutes: Int? = null,
    val useUpBy: Boolean? = null,
    val lockedSlots: List<LockedSlotDto>? = null,
)

@Serializable
data class MealPlanDayDto(
    val id: String,
    val date: String,
    val meals: List<PlannedMealDto>,
    /** Sum of meal nutrition. */
    val dayNutrition: NutritionDto,
    /** Its carbohydrate as its diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val countedCarbs: Double? = null,
    val calorieTarget: Double,
    /** What the day aims at of protein, fat and carbohydrate, in grams. */
    val targetMacros: MacrosDto,
    /** How the day's macros are judged: the kinds of the profile in force on the day; null for aims alone. */
    val macroKinds: MacroKindsDto? = null,
    /** Signed delta vs. target — positive means over budget. */
    val calorieDelta: Double,
    /** `over` | `under` when the day is outside a tenth either side of its target; null inside it. */
    val offTarget: String? = null,
    /**
     * Sizing the day again would give a meal another portion (it stands off its target, from today on); true from an
     * API that does not say it, whose day is then judged by its meals alone.
     */
    val resizes: Boolean = true,
    /** What the day holds is far from the share of macronutrients it aims at. */
    val macrosOff: Boolean = false,
    /** Of a day [macrosOff]: what it holds too much and too little of, and what makes it so; null otherwise and from an API that does not say it. */
    val macrosOffWhy: MacrosOffWhyDto? = null,
    /** More than a fifth less protein than the day aims at, which its split does not show. */
    val proteinShort: Boolean = false,
    /** The user skips the day: no shortfall, left out of the plan's averages; what was eaten of it stays. */
    val skipped: Boolean,
    /** A target somebody typed has put the day under the lowest a calculated plan goes. */
    val belowSafetyFloor: Boolean,
    val overrides: MealPlanDayOverridesDto? = null,
    /** How many meals the day is set for; none from an instance whose days have no settings to change. */
    val mealCount: Int? = null,
    /** What the diary adds to the day, counted in [dayNutrition]; null where nothing is written for it. */
    val diary: DayDiaryDto? = null,
    /** Fibre, sugars, salt and saturated fat of the day, its meals and its diary entries together. */
    val dayLabel: LabelTotalsDto? = null,
    /** The limits of the profile the day crosses. */
    val labelNotes: List<LabelLimitNoteDto> = emptyList(),
    /** A shopping list of the plan covers the day; false from an API that does not say it. */
    val listed: Boolean = false,
)

/**
 * What the diary adds to a day of a plan: how many entries, what they come to, and the entries
 * themselves, the first written first; none from an instance that does not list them.
 */
@Serializable
data class DayDiaryDto(
    val entries: Int,
    val nutrition: NutritionDto,
    val items: List<DiaryEntryDto> = emptyList(),
    /** What was eaten on the day from the profile's other plans, counted in [nutrition]; none from an API that does not say it. */
    val otherPlans: List<EatenInOtherPlanDto> = emptyList(),
)

/** The settings of a day of a running plan, as POST `.../settings/preview` and PUT `.../settings` take them. */
@Serializable
data class DaySettingsDto(
    /** `normal` | `rest` | `training`. */
    val dayType: String,
    val skip: Boolean,
    val mealCount: Int,
    /** A target of the day's own; null for the one its kind gives. Sent null as null: the API requires it. */
    val calorieTarget: Int?,
    /** The most minutes a recipe of the day may take; null for no limit. Sent null as null too. */
    val cookTimeBudgetMinutes: Int?,
    val useUpBy: Boolean,
    /** The plan's revision the preview was for: sent with the change, not with the preview. */
    val revision: Int? = null,
    /** The limits that may give way where the day's recipes cannot be drawn inside them. */
    val allowRelaxations: List<String>? = null,
    /** The other meals of a cooking take the dish that is drawn for theirs. */
    val together: Boolean = false,
    /** The week of the day is evened out with the change: its days from today on get the targets that bring its average back. */
    val evenWeek: Boolean = false,
    /** What the day falls short of its new target by goes to the next days of the plan, each inside its window (`DayShortDto`). */
    val spreadShort: Boolean = false,
)

/** POST `/meal-plans/:id/weeks/even`: the week of a plan that [date] is in, evened out on the plan at [revision]. */
@Serializable
data class EvenWeekRequestDto(val date: String, val revision: Int)

/** Three figures of a week: now, with a change of one day alone, and with the week evened out as well. */
@Serializable
data class WeekFiguresDto(val now: Double, val alone: Double, val evened: Double)

/**
 * The week of the day a change of settings is for: what its days aim at on average against the plan's
 * [target], the pace each average comes to in kilograms a week, whether the change alone leaves it off
 * the target, the target the day gets in an evened week and how many other days evening it out changes.
 */
@Serializable
data class DaySettingsWeekDto(
    val target: Double,
    val average: WeekFiguresDto,
    val pace: WeekFiguresDto,
    val unevenAlone: Boolean,
    val evenedTarget: Double,
    val otherDays: Int,
    /** A shopping list of the plan covers one of the other days evening the week out changes. */
    val listOutOfDate: Boolean = false,
)

/** A week of a plan: its first and last day, the plan's target, what its days aim at on average, and whether that is off the target while days to come could bring it back. */
@Serializable
data class PlanWeekDto(
    val from: String,
    val to: String,
    val target: Double,
    val average: Double? = null,
    val uneven: Boolean = false,
    /** A shopping list of the plan covers a day of the week that evening it out can change. */
    val listOutOfDate: Boolean = false,
)

/** What a change of a day's settings does to one of its meals, and why. */
@Serializable
data class DayMealFateDto(
    val mealId: String,
    val mealType: String,
    /** `stays` | `resized` | `redrawn` | `removed`. */
    val fate: String,
    /** `eaten` | `own` | `fewer_meals` | `skipped` | `over_cook_time` | `use_up`; null where the day's new target or number of meals says it. */
    val because: String? = null,
    /** The portion of a `resized` dish, now and after the change; null for every other fate, and where recipes are drawn. */
    val portion: FatePortionDto? = null,
)

/** A dish's portion now and after a change of its day: servings of its recipe, and their kcal. */
@Serializable
data class FatePortionDto(val servings: NowThenDto, val calories: NowThenDto)

/** What a day falls short of its new target by, in kcal, and what spreading it over the next days of the plan does. */
@Serializable
data class DayShortDto(val kcal: Double, val spread: DayShortSpreadDto)

/**
 * How many days take part in a spread, the kcal they take inside their windows, what is left, whether a shopping list
 * covers one of them, and, where none takes part, why: `last_day` | `skipped` | `full`.
 */
@Serializable
data class DayShortSpreadDto(val days: Int, val takes: Double, val left: Double, val listOutOfDate: Boolean, val none: String? = null)

/** A pair of numbers: as a day has it now, and as the change would make it. */
@Serializable
data class NowThenDto(val now: Double, val then: Double)

@Serializable
data class NowThenMacrosDto(val now: MacrosDto, val then: MacrosDto)

/** POST `/meal-plans/:id/days/:dayId/settings/preview`: what a change of the day's settings would do. Nothing is written. */
@Serializable
data class DaySettingsPreviewDto(
    val revision: Int,
    val date: String,
    val calorieTarget: NowThenDto,
    val targetMacros: NowThenMacrosDto,
    val belowSafetyFloor: Boolean,
    val meals: List<DayMealFateDto>,
    /** The meals the day would gain, in the order they are eaten. */
    val added: List<String>,
    /** What the day would hold where no recipe is drawn; null where recipes are. */
    val dayCalories: Double? = null,
    val fits: Boolean? = null,
    /** What the day falls short of its new target by where its dishes cannot grow enough; null where it is not short or recipes are drawn. */
    val short: DayShortDto? = null,
    val listOutOfDate: Boolean,
    val unchanged: Boolean,
    val cooking: CookingChangeDto? = null,
    /** The week of the day; null where no day of it shares it, and from an API that does not say it. */
    val week: DaySettingsWeekDto? = null,
)

@Serializable
data class MealPlanDto(
    val id: String,
    val profileId: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String,
    val days: List<MealPlanDayDto>,
    /** Its weeks, the first first; none from an API that does not say them. */
    val weeks: List<PlanWeekDto> = emptyList(),
    val averageDailyNutrition: NutritionDto,
    /** The same day's carbohydrate as the plan's diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val averageCountedCarbs: Double? = null,
    /** What a day of the plan holds on average of fibre, sugars, salt and saturated fat; none from an API that does not say. */
    val averageDailyLabel: LabelTotalsDto? = null,
    val targetMacros: MacrosDto,
    /** How the plan's macros are judged: the kinds of its profile now; null for aims alone. */
    val macroKinds: MacroKindsDto? = null,
    /** Where those averages stand against what the days of the plan aim at. */
    val averageOff: AverageOffDto? = null,
    /** 0-1 optimiser reuse score. */
    val ingredientReuseScore: Double,
    /** What the menu, as it is now, buys and uses of packs that do not keep. */
    val packs: PlanPacksDto,
    /** `deterministic` | `ai_assisted`. */
    val generationMode: String,
    /** What the plan was asked for. */
    val options: PlanOptionsDto,
    /** What its generation had to do; null on a plan made before that was kept. */
    val report: GenerationReportDto? = null,
    /** How many times the plan has been changed; a change from an older one is refused with `PLAN_CHANGED`. */
    val revision: Int,
    /** A running plan whose profile's target moved since it was made, by 100 kcal or more: both targets; null otherwise. */
    val targetMoved: TargetMovedDto? = null,
    /**
     * A running plan whose profile's split moved since it was made: on the custom diet its split or protein per
     * kilogram, on a named diet the grams of protein held for the body, by five or more.
     */
    val splitMoved: Boolean = false,
    /** A running plan made for a diet the profile has no more, none chosen for the plan itself: both diets; null otherwise. */
    val dietMoved: DietMovedDto? = null,
    /** A running plan made for another number of meals a day than its profile has now: both numbers; null otherwise. */
    val mealCountMoved: MealCountMovedDto? = null,
    /**
     * A running plan whose profile's week now gives a day from today another kind, a day still at the kind the plan
     * took: "Przyjmij od dziś" (retarget) takes it with the target. Not from an API that does not say.
     */
    val weekMoved: Boolean = false,
    /** The plan of the other profile this one was made together with; null for a plan of one person. */
    val joint: JointPlanDto? = null,
    val createdAt: String,
    /**
     * Of a change answered with the plan as it left it (`ChangedPlan`: a day's settings, a week evened, a target
     * taken, days made again, a day's variant, a favourite set): what it did to the lists and the freezer; null where
     * it did nothing to them, and on every plan that is only read.
     */
    val effects: PlanChangeEffectsDto? = null,
    /** Of a change's answer: the change taken back whole, where it is one (`ChangeUndoDto`). */
    val undo: ChangeUndoDto? = null,
)

/** The profile's target now, and the one a running plan counts, in kcal a day. */
@Serializable
data class TargetMovedDto(val profileTarget: Int, val planTarget: Int)

/** Takes the profile's target into a running plan from today, on the plan at [revision]. */
@Serializable
data class RetargetRequestDto(val revision: Int)

/** The profile's diet now, and the one a running plan was made for. */
@Serializable
data class DietMovedDto(val profileDiet: String, val planDiet: String)

/** The profile's number of meals a day now, and the one a running plan was made for. */
@Serializable
data class MealCountMovedDto(val profileCount: Int, val planCount: Int)

/** POST `/meal-plans/:id/meal-count`: the profile's number of meals a day taken into a running plan from today, on the plan at [revision]. */
@Serializable
data class TakeMealCountRequest(val revision: Int)

/** Where a plan's averages stand: [calories] `over` | `under` outside a tenth of the target, [macros] far from the share aimed at. */
@Serializable
data class AverageOffDto(val calories: String? = null, val macros: Boolean = false)

/** A pack the menu opens and does not finish. */
@Serializable
data class PlanOpenPackDto(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`: what the pack and what is left of it are counted in. */
    val unit: String,
    val packSize: Double,
    /** How many packs the menu takes of the ingredient. */
    val packs: Int,
    /** What the menu leaves of the last of them. */
    val left: Int,
    /** More of it is left than the fifth of a pack a plan accepts. */
    val wasted: Boolean,
    /** The day the last of them is opened; empty from a server older than this client. */
    val date: String = "",
    /** The last day it keeps once opened. */
    val until: String = "",
    /** Enough is left to give the pantry: a spoonful of a pack (a twentieth) or more. */
    val forThePantry: Boolean = false,
    /** Given to the pantry already ("Dodaj do spiżarni"): it is given once. */
    val inPantry: Boolean = false,
)

/** What a meal takes out of the freezer, on [date]: taken out the day before, or that day where it is the plan's first. */
@Serializable
data class PlanThawDto(val date: String, val mealId: String? = null, val amount: Int)

/**
 * The rest of a pack of meat or fish a plan that wastes nothing puts in the freezer on [date], as the meal [mealId]
 * opens it, in portions frozen apart: one for each later day that takes from it ([thawed]), and one of what is left
 * once the plan is over ([left]), which the pantry may be given ([inPantry] once it was).
 */
@Serializable
data class PlanFrozenRestDto(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    val date: String,
    val mealId: String? = null,
    val amount: Int,
    val thawed: List<PlanThawDto> = emptyList(),
    val left: Int,
    /** What to freeze [left] in: the most the plan eats of the food on a day and the next; null where none of it. */
    val portion: Int? = null,
    /** Of what was bought by weight rather than of a pack. */
    val loose: Boolean = false,
    val inPantry: Boolean = false,
)

/**
 * What the pantry held in the freezer of an ingredient when the plan was made, as one portion: out whole the day
 * before [date], for the meal [mealId], and eaten while it keeps thawed ([eaten] of [amount]).
 */
@Serializable
data class PlanFreezerStockDto(
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    val date: String,
    val mealId: String? = null,
    val amount: Int,
    val eaten: Int,
    /** The package's number in its owner's freezer ([profileId]); 0 from an API that does not say it. */
    val parcel: Int = 0,
    val profileId: String? = null,
)

/**
 * A package a day takes out of the freezer, as the server groups it ([ThawFoodDto]): of a pantry's freezer ([parcel]
 * of [profileId]'s), or a portion of a rest the plan froze itself (both null); for the meal [mealType] of [date]
 * (null: a meal of the other plan), and [out] where it was taken out already.
 */
@Serializable
data class ThawParcelDto(
    val parcel: Int? = null,
    val profileId: String? = null,
    val amount: Int,
    val mealType: String? = null,
    val date: String,
    val out: Boolean = false,
)

/** What the next day eats of a food taken out ([amount], at its first meal [mealType]). */
@Serializable
data class ThawLaterDto(val amount: Int, val date: String, val mealType: String? = null)

/**
 * A food a day takes out of the freezer: its [parcels], what they hold together, the meals of the day that eat it,
 * what the next day eats of it ([later]) and what neither day does ([left]).
 */
@Serializable
data class ThawFoodDto(
    val planId: String,
    val ingredientId: String,
    val name: String,
    /** `g` | `ml`. */
    val unit: String,
    val parcels: List<ThawParcelDto>,
    val amount: Int,
    val mealTypes: List<String> = emptyList(),
    val later: ThawLaterDto? = null,
    val left: Int = 0,
)

/** What a day ([date]) takes out of the freezer the day before, food by food; [quiet]: "Nic nie wyjmuję" was said. */
@Serializable
data class PlanThawDayDto(val date: String, val foods: List<ThawFoodDto> = emptyList(), val quiet: Boolean = false)

/** A package said to be taken out ("Wyjęte"), as the person read it. */
@Serializable
data class ThawTakenDto(
    val planId: String,
    val ingredientId: String,
    val parcel: Int?,
    val profileId: String?,
    val amount: Int,
)

/** The answer to what a day takes out of the freezer: [answer] `taken` with [taken], or `none`. */
@Serializable
data class ThawAnswerRequestDto(val answer: String, val date: String, val taken: List<ThawTakenDto>? = null)

/** What was answered for a day. */
@Serializable
data class ThawAnswerDto(val date: String, val none: Boolean, val taken: List<ThawTakenDto> = emptyList())

@Serializable
data class PlanPacksDto(
    val bought: Double,
    val used: Double,
    val open: List<PlanOpenPackDto>,
    val frozen: List<PlanFrozenRestDto> = emptyList(),
    val fromFreezer: List<PlanFreezerStockDto> = emptyList(),
    /** What the freezer holds of the menu's foods that the plan leaves there, and why; none from an API that does not say it. */
    val staysFrozen: List<PlanFrozenKeptDto> = emptyList(),
    /** What each day takes out of the freezer the day before, food by food; none from an API that does not say it. */
    val thaw: List<PlanThawDayDto> = emptyList(),
)

/**
 * Packages of [name] the plan leaves in the freezer, [amount] in [unit] together: [why] `whole`, it would not eat one
 * whole in the days a thawed package keeps ([mostInTwoDays] the most it eats in two), or `later`, frozen after the
 * plan was made.
 */
@Serializable
data class PlanFrozenKeptDto(
    val ingredientId: String,
    val name: String,
    val unit: String,
    val amount: Int,
    val packages: Int,
    val why: String,
    val mostInTwoDays: Int,
)

/**
 * What a day off its split holds too much ([over]) and too little ([under]) of, which of the two its profile's limits
 * hold against it ([missed]: `both` | `over` | `under`; both from an API that does not say it), and each thing that
 * makes it so.
 */
@Serializable
data class MacrosOffWhyDto(val over: String, val under: String, val missed: String = "both", val causes: List<MacrosOffCauseDto>)

/** One thing that keeps a day off its split: its [kind], with what that kind names. */
@Serializable
data class MacrosOffCauseDto(
    val kind: String,
    val share: Int? = null,
    val minutes: Int? = null,
    val count: Int? = null,
    val slots: List<String> = emptyList(),
)

/** "Dodaj do spiżarni" of the rest the plan freezes of [ingredientId] on [date]: what is left of it goes into the pantry as frozen, once. */
@Serializable
data class KeepFrozenRequest(val ingredientId: String, val date: String)

/** "Dodaj do spiżarni" of what a pack the menu opens leaves: the pack by its food and the day it is opened. */
@Serializable
data class KeepLeftRequest(val ingredientId: String, val date: String)

/** What a plan was asked for when it was made. */
@Serializable
data class PlanOptionsDto(
    val dietType: String? = null,
    val mealCount: Int? = null,
    val calorieTargetOverride: Int? = null,
    val mealPrepFriendly: Boolean,
    val respectExclusions: Boolean,
    val respectFavorites: Boolean,
    val respectInventory: Boolean,
    /** It leans much harder on the pantry and on finishing the packs; false on a plan from before it was offered. */
    val lessWaste: Boolean = false,
    /** It uses up every opened pack within days, recipes repeated more often; false on a plan from before it was offered. */
    val noWaste: Boolean = false,
    /** Its breakfasts are without meat or fish; false on a plan from before it was offered. */
    val meatlessBreakfasts: Boolean = false,
    /** Its breakfasts are sweet; false on a plan from before it was offered. */
    val sweetBreakfasts: Boolean = false,
    val maxRepeatsPerRecipe: Int? = null,
    /** The limits the plan may give way on when no recipe is left inside them. */
    val allowRelaxations: List<String>,
)

/** A meal outside a limit, because no recipe was left inside it, and the limits it gave way on. */
@Serializable
data class RelaxedMealDto(val date: String, val slot: String, val gaveWay: List<String>)

/** A meal for which the diet and the meal left one recipe to choose from. */
@Serializable
data class SingleCandidateDto(val date: String, val slot: String)

/** What the generation of a plan had to do to fill it, as far as it still holds. */
@Serializable
data class GenerationReportDto(
    val relaxations: List<RelaxedMealDto>,
    val singleCandidate: List<SingleCandidateDto>,
    /**
     * Meals of days made again by themselves that got the recipe they held: the diet, the profile and the plan's
     * limits left them no other. None from an API that does not say it.
     */
    val sameAgain: List<SingleCandidateDto> = emptyList(),
    /** `counted` | `left_out` | `unused` | `empty` | `not_asked`. */
    val pantry: String,
    /** Of a joint plan, the times of day both have that are planned apart: no recipe both may be given was left. */
    val apart: List<String> = emptyList(),
    /** Of a joint plan, breakfast is planned apart because one of the two alone has sweet breakfasts. */
    val breakfastsApart: Boolean = false,
)

/** One plan in the list of a profile's plans: what the list shows, without its days. */
@Serializable
data class MealPlanSummaryDto(
    val id: String,
    val profileId: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String,
    val averageDailyNutrition: NutritionDto,
    /** 0-1 optimiser reuse score. */
    val ingredientReuseScore: Double,
    /** `deterministic` | `ai_assisted`. */
    val generationMode: String,
    /** The plan of the other profile this one was made together with; null for a plan of one person. */
    val joint: JointPlanDto? = null,
    val createdAt: String,
)

/** `GET /meal-plans`: a page of a profile's plans. A plan's days come with `GET /meal-plans/:id`. */
@Serializable
data class MealPlanPageDto(
    val items: List<MealPlanSummaryDto>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
)

/** POST `/meal-plans/generate`: a plan asked for, and the days that differ from it (`dayOverrides`). */
@Serializable
data class GeneratePlanRequest(
    val profileId: String,
    val startDate: String,
    val durationDays: Int,
    val dietType: String? = null,
    val mealCount: Int? = null,
    val calorieTargetOverride: Int? = null,
    val mealPrepFriendly: Boolean = false,
    val respectExclusions: Boolean = true,
    val respectFavorites: Boolean = true,
    val respectInventory: Boolean = true,
    /** Lean much harder on the pantry and on finishing the packs; the pantry then counts whatever [respectInventory] says. */
    val lessWaste: Boolean = false,
    /** Use up every opened pack within days, the same recipe allowed more often; the plan wastes less as well. */
    val noWaste: Boolean = false,
    /**
     * Breakfasts without meat or fish, on a diet that has meat or fish at all; left out, the profile's preference (of a
     * plan made together, either profile's).
     */
    val meatlessBreakfasts: Boolean? = null,
    /** Sweet breakfasts, which have neither meat nor fish; left out, the profile's preference. Of a plan made together, this one's alone. */
    val sweetBreakfasts: Boolean? = null,
    val maxRepeatsPerRecipe: Int? = null,
    /** The limits that may give way when no recipe is left inside them, in the order they do. */
    val allowRelaxations: List<String>? = null,
    val dayOverrides: List<DayOverrideDto>? = null,
    /**
     * Another profile of the account to plan together with: it gets a plan of its own on the same
     * days, by its own profile, and at the times of day both have both plans hold the same dish. Sent
     * without [dayOverrides]; counted as two makings of a plan.
     */
    val withProfileId: String? = null,
    /**
     * Of a plan made together: the dishes both eat are cooked each portion apart, as the API takes it unless told;
     * sent only where it is not, false.
     */
    val cookApart: Boolean = true,
)

/** The days of a profile's plans in a span of days: those no plan holds are left out. */
@Serializable
data class PlanCalendarDto(val days: List<PlanCalendarDayDto>)

/**
 * A day a plan holds: the plan made last that holds it, how many plans hold it, what it holds and
 * aims at in kcal, whether it is more than a tenth off (`over` | `under`), its meals eaten out of
 * its meals, and whether the plan skips it.
 */
@Serializable
data class PlanCalendarDayDto(
    val date: String,
    val planId: String,
    val plans: Int,
    val calories: Double,
    val target: Double,
    val offTarget: String? = null,
    val eaten: EatenMealsDto,
    val skipped: Boolean,
)

@Serializable
data class EatenMealsDto(val meals: Int, val of: Int)

/** What one day of a new plan is made with where it differs from the plan; a day that differs in nothing is not sent. */
@Serializable
data class DayOverrideDto(
    val date: String,
    val mealCount: Int? = null,
    val skip: Boolean? = null,
    val calorieTarget: Int? = null,
    /** `rest` | `training`; a normal day says nothing. */
    val dayType: String? = null,
    val cookTimeBudgetMinutes: Int? = null,
    val useUpBy: Boolean? = null,
    val lockedSlots: List<LockedSlotDto>? = null,
)

/**
 * What a refusal with the code `PLAN_NEEDS_RELAXATION` carries in its details: the limits that
 * would have to give way, in the order they do, and the meals that would go outside them.
 */
@Serializable
data class RelaxationNeededDto(val needs: List<String>, val meals: List<RelaxedMealDto>)

/** A recipe a profile marked (`favorite`, `often` or `avoid`) under tags of its own, with the recipe itself. */
@Serializable
data class MarkedRecipeDto(
    val id: String,
    val tags: List<String> = emptyList(),
    val sentiment: String,
    val markedAt: String,
    val recipe: RecipeDto,
)

/** POST `/favorites`: how a profile marks a recipe, and under which of its tags. */
@Serializable
data class AddFavoriteRequest(val profileId: String, val recipeId: String, val tags: List<String>, val sentiment: String)

/** A profile's favourite set: a recipe for each meal it names. */
@Serializable
data class FavoriteSetDto(val id: String, val profileId: String, val label: String, val slots: Map<String, String>)

/** POST `/favorite-sets/{id}/apply`: the plan, and the days of it (yyyy-MM-dd) the set's recipes go on. */
@Serializable
data class ApplyFavoriteSetRequest(val planId: String, val dayDates: List<String>, val together: Boolean = false)

/** POST `/meal-plans/swap-meal/preview`: ask for a recipe to put in the place of a meal. Nothing is written. */
@Serializable
data class SwapOfferRequest(
    val planId: String,
    val plannedMealId: String,
    /** `random` | `favorite` | `favorite_ingredients`. */
    val strategy: String,
    /** Required when strategy is `favorite`. */
    val favoriteRecipeId: String? = null,
    val respectInventory: Boolean = true,
    val allowOffDiet: Boolean = false,
    /** Recipes offered already for the meal, which the next offer leaves out. */
    val skip: List<String> = emptyList(),
    /** Of a shared meal: a dish for both people, held to what both may be given. */
    val forAll: Boolean = false,
)

/** The carbohydrate of a day now and with a swap's new meal, as the plan's diet counts it. */
@Serializable
data class CountedCarbsPairDto(val before: Double, val after: Double)

/** What an offer comes to where the swap is kept to its meal, and the others of the same cooking stay as they are. */
@Serializable
data class MealSwapFiguresDto(
    val servings: Double,
    val after: NutritionDto,
    val otherMeals: Int? = null,
    val dayAfter: NutritionDto,
    val dayCountedCarbs: CountedCarbsPairDto? = null,
    val targetMacros: MacrosDto? = null,
    val packs: MealSwapPacksDto? = null,
)

/** A recipe offered in the place of a meal, with what the swap would do to the meal and to its day. */
@Serializable
data class MealSwapPreviewDto(
    val recipe: RecipeDto,
    /** Servings of the recipe the meal would be. */
    val servings: Double,
    val before: NutritionDto,
    val after: NutritionDto,
    /**
     * How many other meals of the day would take another portion, the day fitted to its target around the dish; absent
     * from an older instance, whose figures are those before that.
     */
    val otherMeals: Int? = null,
    /** The day now and with the new meal. */
    val dayBefore: NutritionDto,
    val dayAfter: NutritionDto,
    /** The carbohydrate of the two as the plan's diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val dayCountedCarbs: CountedCarbsPairDto? = null,
    /** What the day aims at, in kilocalories. */
    val calorieTarget: Double,
    /** What the day aims at of protein, fat and carbohydrate. */
    val targetMacros: MacrosDto? = null,
    val cooking: CookingChangeDto? = null,
    /** The same where the swap is kept to this meal; none where no other meal takes the dish, or from an older instance. */
    val alone: MealSwapFiguresDto? = null,
    /** The limits of the plan the recipe would be outside of on this meal. */
    val outsideLimits: List<String> = emptyList(),
    /** What taking the offer does to the packs of the plan's kitchen; none from an instance that does not say. */
    val packs: MealSwapPacksDto? = null,
    /** The revision of the plan the offer was made from: sent back to take it. */
    val revision: Int,
)

/** A food of the plan's kitchen whose opened packs a swap would change, named as the plan's packs name it. */
@Serializable
data class MealSwapPackFoodDto(val ingredientId: String, val name: String)

/**
 * What a swap would do to the packs of the plan's kitchen, as taking the offer does it: the foods of which it would
 * leave fewer opened packs more than a fifth full (`closed`), those of which it would leave more (`opened`), and which
 * way the count of such packs goes (`closes`, `same`, `worsens`).
 */
@Serializable
data class MealSwapPacksDto(
    val standing: String,
    val closed: List<MealSwapPackFoodDto> = emptyList(),
    val opened: List<MealSwapPackFoodDto> = emptyList(),
)

/**
 * POST `/meal-plans/swap-meal`: take an offer. A plan changed since the offer's revision is
 * refused with `PLAN_CHANGED`, and the client reloads it.
 */
@Serializable
data class ApplyMealSwapRequest(
    val planId: String,
    val plannedMealId: String,
    val recipeId: String,
    val revision: Int,
    /** The strategy the offer was asked with; `random` for one a model picked. */
    val strategy: String,
    val allowOffDiet: Boolean = false,
    /** The other meals of its cooking take the same recipe. */
    val together: Boolean = false,
    /** The note that came with an offer a model picked: the meal then says that a model chose its recipe. */
    val pick: String? = null,
    /** Of a shared meal: the dish goes on the other person's meal too, as the offer was asked. */
    val forAll: Boolean = false,
)

/** POST `/meal-plans/swap-meal/undo`: the last swap of a plan taken back, on the plan as that swap left it. */
@Serializable
data class UndoSwapRequest(val planId: String, val revision: Int)

/** POST `/meal-plans/ai-swap-meal/preview`: a model asked which of the recipes the engine puts first to take. */
@Serializable
data class AiSwapOfferRequest(
    val planId: String,
    val plannedMealId: String,
    val respectInventory: Boolean = true,
    val skip: List<String> = emptyList(),
    /** Of a shared meal: a dish for both people, held to what both may be given. */
    val forAll: Boolean = false,
)

/** Who picked an offer a model was asked for: the model, or the engine and why. */
@Serializable
data class AiGenerationMetaDto(
    val provider: String? = null,
    val model: String? = null,
    val failoverChain: List<String> = emptyList(),
    val usedDeterministicFallback: Boolean,
    /** Why the engine picked; null when the model did. */
    val fallbackReason: String? = null,
    /** The model's own sentence on its pick. */
    val reason: String? = null,
)

/** An offer a model was asked for: the offer, who picked it, and the note of a model's pick (null when the engine picked). */
@Serializable
data class AiMealSwapPreviewDto(
    val recipe: RecipeDto,
    val servings: Double,
    val before: NutritionDto,
    val after: NutritionDto,
    val otherMeals: Int? = null,
    val dayBefore: NutritionDto,
    val dayAfter: NutritionDto,
    val dayCountedCarbs: CountedCarbsPairDto? = null,
    val calorieTarget: Double,
    val revision: Int,
    val aiMeta: AiGenerationMetaDto,
    val pick: String? = null,
    val targetMacros: MacrosDto? = null,
    val cooking: CookingChangeDto? = null,
    val alone: MealSwapFiguresDto? = null,
    val outsideLimits: List<String> = emptyList(),
    /** The topping the model named for this person's plate beside a dish both eat; its amount is the plan's to set. */
    val topping: OfferedToppingDto? = null,
    /** What taking the offer does to the packs of the plan's kitchen; none from an instance that does not say. */
    val packs: MealSwapPacksDto? = null,
)

/** A topping a model named: the food's name. */
@Serializable
data class OfferedToppingDto(val name: String)

@Serializable
data class RebalanceChangeDto(val mealId: String, val before: Double, val after: Double)

@Serializable
data class RebalanceSummaryDto(
    /** `day` | `plan`. */
    val scope: String,
    /** `in-window` | `best-effort`. */
    val feasibility: String,
    val changes: List<RebalanceChangeDto>,
    /** What the balancing could not take back into the day or the rest of the plan, in kilocalories. */
    val unabsorbedKcal: Double,
    val macrosBefore: NutritionDto,
    val macrosAfter: NutritionDto,
)

/** What a change of a plan that may balance it answers: a swap, a meal of one's own, a meal marked eaten. */
@Serializable
data class RebalanceResultDto(
    val plan: MealPlanDto,
    val rebalance: RebalanceSummaryDto? = null,
    /** What the change did to the shopping lists and the freezer; null where it did nothing to them. */
    val effects: PlanChangeEffectsDto? = null,
    /** The change taken back whole, where it is one: its card offers that, not its portions alone. */
    val undo: ChangeUndoDto? = null,
)

/** "Cofnij zmianę" of a change's card: the day of its own whose history takes it back whole, and that day's event of it. */
@Serializable
data class ChangeUndoDto(val dayId: String, val eventId: String)

/** POST `/meal-plans/{id}/days/{dayId}/undo`: the change of the event named taken back whole. */
@Serializable
data class UndoChangeRequest(val eventId: String)

/** PATCH `/meal-plans/{id}/meals/{mealId}/hold`: "Zablokuj porcję" ([held]) or "Odblokuj porcję". */
@Serializable
data class HoldPortionRequest(val held: Boolean)

/** A shopping list a change of a plan made stop matching its plan: the list's screen opens on it. */
@Serializable
data class EffectListDto(
    val id: String,
    val planId: String,
    val profileId: String,
    val fromDate: String,
    val toDate: String,
    /** A part of a household's list: the household's list is where it is read. */
    val householdId: String? = null,
)

/**
 * What a change of a plan did beside its portions: the lists of the plan that matched it before and
 * no longer do, and the days from today on whose note of what to take out of the freezer ([thaw]) or
 * to put in it ([freeze]) it changed (yyyy-MM-dd).
 */
@Serializable
data class PlanChangeEffectsDto(
    val lists: List<EffectListDto> = emptyList(),
    val thaw: List<String> = emptyList(),
    val freeze: List<String> = emptyList(),
)

/** A meal as a change of its day found it, or left it: its dish's name (null for a recipe gone), servings as eaten, kcal. */
@Serializable
data class DayEventMealStateDto(
    val name: String? = null,
    val servings: Double,
    val calories: Int,
    val eaten: Boolean,
    val leftover: Boolean = false,
)

/** A meal a change of its day moved: null [before] where the change put it in, null [after] where it took it off. */
@Serializable
data class DayEventMealDto(
    val mealId: String,
    val mealType: String,
    val before: DayEventMealStateDto? = null,
    val after: DayEventMealStateDto? = null,
)

/** A figure a change moved, before and after. */
@Serializable
data class MovedFigureDto(val before: Int, val after: Int)

/** The user's choice of a day's portions before and after a change (`undo` | `spread` | `kept`, null for none). */
@Serializable
data class MovedChoiceDto(val before: String? = null, val after: String? = null)

/** A change of a plan's day, as its history tells it. */
@Serializable
data class DayEventDto(
    val id: String,
    val at: String,
    /** What made it: `swap`, `eaten`, `diary`, `resize`, `undo`, `spread`, `kept` and the others of the contract. */
    val cause: String,
    /** The user changed this day; false where a change of other days moved it through a rest of a pack. */
    val own: Boolean,
    /** Of a change of other days: the days it was of. */
    val from: List<String> = emptyList(),
    val meals: List<DayEventMealDto> = emptyList(),
    val target: MovedFigureDto? = null,
    val choice: MovedChoiceDto? = null,
    val effects: PlanChangeEffectsDto = PlanChangeEffectsDto(),
)

/** What takes back the day's last change: `restore` (its portions) or `swap` (the swap's own undo). */
@Serializable
data class DayEventUndoDto(
    val kind: String,
    val eventId: String,
    val restore: List<RestoreScaleDto> = emptyList(),
    val alsoDays: List<String> = emptyList(),
)

/** The user's choice that holds a day's portions, and when it was made. */
@Serializable
data class KeptChoiceDto(val choice: String, val at: String)

/** What no sizing of a day moves: its meals of one's own, eaten meals, leftovers, rests of packs and diary entries. */
@Serializable
data class DayHoldsDto(
    val ownMeals: List<String> = emptyList(),
    val eatenMeals: List<String> = emptyList(),
    val leftovers: List<String> = emptyList(),
    val rests: List<String> = emptyList(),
    val diaryEntries: Int = 0,
    /** The meals whose portions the user holds ("Zablokuj porcję"). */
    val heldMeals: List<String> = emptyList(),
)

/** GET `/meal-plans/{id}/days/{dayId}/history`: a day of a plan and its changes, the latest first. */
@Serializable
data class DayHistoryDto(
    val planId: String,
    val dayId: String,
    val date: String,
    val revision: Int,
    val kept: KeptChoiceDto? = null,
    val holds: DayHoldsDto = DayHoldsDto(),
    val events: List<DayEventDto> = emptyList(),
    val undo: DayEventUndoDto? = null,
)

/** POST `/meal-plans/{id}/days/{dayId}/keep`: "Zostaw porcje jak są", from the plan at [revision]. */
@Serializable
data class KeepDayRequest(val revision: Int)

/** An ingredient the catalogue's own rules name in the place of one of a planned meal. */
@Serializable
data class SubstituteSuggestionDto(val fromIngredientId: String, val to: IngredientDto, val moved: List<String> = emptyList())

/** POST `/meal-plans/swap-ingredient/preview` and `/apply`: the line that leaves and the ingredient that comes in its place. */
@Serializable
data class SwapIngredientRequest(
    val planId: String,
    val plannedMealId: String,
    val fromIngredientId: String,
    val toIngredientId: String,
    /** A model rewords the recipe's text around the substitute: one of the account's AI requests. */
    val rewriteWithAi: Boolean = false,
    /** Made although it moves what a serving holds by more than a tenth. */
    val acceptChange: Boolean = false,
    /** The other meals of its cooking take the same recipe. */
    val together: Boolean = false,
    /** The note that came with a substitute a model suggested. */
    val pick: String? = null,
)

/** What a substitution would do to the meal it is made in, as its plan would show it, before anything is written. */
@Serializable
data class SwapPreviewDto(
    val before: NutritionDto,
    val after: NutritionDto,
    /** What the meal takes of the ingredient that leaves, all its lines together. */
    val from: PlannedIngredientDto,
    /** What it would take of the one that comes in its place. */
    val to: PlannedIngredientDto,
    /** `energy` | `capped` | `mass`: how the amount of the substitute was decided. */
    val sizing: String,
    /** The recipe has the substitute already: its amount grows. */
    val merged: Boolean,
    /** The servings the meal has and would have, where the fit of its day moves them; absent from an older instance. */
    val servings: NowThenDto? = null,
    /** The rest of a pack of the substitute the meal would take beside [to]; absent from an older instance. */
    val rest: PlannedIngredientDto? = null,
    /** `off_diet` | `allergen` | `excluded_ingredient`. */
    val violations: List<String>,
    /** `calories` | `protein` | `fat` | `carbs`: what of a serving moves by more than a tenth. */
    val moved: List<String>,
    /** The limits of the plan the recipe would be outside of on this meal. */
    val outsideLimits: List<String> = emptyList(),
    val cooking: CookingChangeDto? = null,
    val valid: Boolean,
)

/** POST `/meal-plans/swap-ingredient/ai-suggest`: a model asked which ingredient of the engine's pool to take. */
@Serializable
data class AiSuggestIngredientRequest(val planId: String, val plannedMealId: String, val fromIngredientId: String)

@Serializable
data class AiSuggestIngredientResponseDto(val toIngredient: IngredientDto, val aiMeta: AiGenerationMetaDto, val pick: String? = null)

/** What a substitution answers: the plan, what it rebalanced, and who reworded the text where a model was asked to. */
@Serializable
data class SwapIngredientResponseDto(
    val plan: MealPlanDto,
    val rebalance: RebalanceSummaryDto? = null,
    val aiMeta: AiGenerationMetaDto? = null,
    val effects: PlanChangeEffectsDto? = null,
    /** The change taken back whole, where it is one, as every change's answer names it. */
    val undo: ChangeUndoDto? = null,
)

/**
 * POST `/meal-plans/:id/regenerate` and `/meal-plans/:id/days/:dayId/regenerate`: the days from
 * [from] to [to] get other meals (the whole plan where both are left out); what is otherwise left
 * alone may go as well; a lock whose recipe may no longer go in is dropped instead of refusing;
 * [allowRelaxations] are the limits that may give way this time (those of the plan where left out).
 */
@Serializable
data class RegenerateRequest(
    val from: String? = null,
    val to: String? = null,
    val includePast: Boolean = false,
    val replaceEaten: Boolean = false,
    val replaceCustom: Boolean = false,
    val dropIneligibleLocks: Boolean = false,
    val allowRelaxations: List<String>? = null,
    /** The other meals of each cooking change with the days filled again. */
    val together: Boolean = false,
    /** Whether the whole plan made again wastes less from now on; left out, as the plan has it. A part of the plan is made as the plan is. */
    val lessWaste: Boolean? = null,
    /** Whether the whole plan made again wastes nothing from now on; left out, as the plan has it. */
    val noWaste: Boolean? = null,
    /** Of a joint plan: the other plan's same days are filled again too, their shared times one dish again. */
    val forAll: Boolean = false,
)

/**
 * POST `/meal-plans/:id/regenerate/preview` and `/meal-plans/:id/days/:dayId/regenerate/preview`:
 * what the re-roll asked with the same request would do to the plan as it stands. Nothing is drawn.
 */
@Serializable
data class RerollPreviewDto(
    /** The days that get other meals. */
    val days: Int,
    /** The meals on those days that give place to others. */
    val replaced: Int,
    val kept: RerollKeptDto,
    val couldGo: RerollCouldGoDto,
    /** Why the days from today on are no choice of their own: `not_begun` | `over`; null where they are one. */
    val fromToday: String?,
    val cooking: CookingChangeDto? = null,
)

/** What a re-roll keeps as it is: days not asked for, before today or skipped, and meals eaten, of one's own or locked on the days filled again. */
@Serializable
data class RerollKeptDto(
    val outside: Int,
    val past: Int,
    val skipped: Int,
    val eaten: Int,
    val custom: Int,
    /** The leftovers not eaten on the days filled again: they always stay. */
    val leftover: Int = 0,
    val locked: Int,
)

/** What the days asked for hold that the request could let go as well. */
@Serializable
data class RerollCouldGoDto(val past: Boolean, val eaten: Boolean, val custom: Boolean)

/** Whether a model is asked to put the engine's proposals in order and say a sentence of each. */
@Serializable
data class WeighRequest(val weigh: Boolean = false)

/** What a menu buys in packs that do not keep against what it uses of them, and how many it leaves more than a fifth of. */
@Serializable
data class PackTallyDto(val bought: Double, val used: Double, val wasted: Int)

/** A meal of a day as another way to fill the day has it. */
@Serializable
data class DayVariationMealDto(
    val mealType: String,
    /** The name of its recipe, or of a meal of the user's own. */
    val title: String,
    val recipeId: String? = null,
    val servings: Double,
    val nutrition: NutritionDto,
    /** On the day already, and stays: eaten, or the user's own. */
    val stays: Boolean,
)

/** Another way to fill a day of a plan, with the note that takes it. */
@Serializable
data class DayVariationDto(
    val meals: List<DayVariationMealDto>,
    val dayNutrition: NutritionDto,
    /** Its carbohydrate as its diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val countedCarbs: Double? = null,
    val packs: PackTallyDto,
    /** A model's sentence on this way, where one was asked and said one. */
    val reason: String? = null,
    val offer: String,
)

@Serializable
data class DayAsItIsDto(val dayNutrition: NutritionDto, val packs: PackTallyDto)

/** POST `/meal-plans/:id/days/:dayId/variations`: up to three other ways to fill a day; nothing is written. */
@Serializable
data class DayVariationsDto(
    val date: String,
    val calorieTarget: Double,
    val current: DayAsItIsDto,
    val variations: List<DayVariationDto>,
    /** Who put them in order, or why the engine's order stands; null when no model was asked. */
    val aiMeta: AiGenerationMetaDto? = null,
    /** What the diary holds for the day, counted as eaten in the figures of each way; null where it holds nothing. */
    val diary: NutritionDto? = null,
    val cooking: CookingChangeDto? = null,
)

/** A recipe named by its id and title. */
@Serializable
data class RecipeRefDto(val id: String, val title: String)

/**
 * What a swap that uses up packs takes more of a food, and what would be left of it in its packs, all of them together,
 * to the gram or millilitre; and in how many of them, which an older instance does not say.
 */
@Serializable
data class UseUpTakeDto(val ingredientId: String, val name: String, val unit: String, val amount: Int, val left: Int, val packs: Int = 1)

@Serializable
data class PacksBeforeAfterDto(val before: PackTallyDto, val after: PackTallyDto)

/** A recipe in the place of a meal that would use up what the plan opens. */
@Serializable
data class UseUpSuggestionDto(
    val plannedMealId: String,
    val date: String,
    val mealType: String,
    val from: RecipeRefDto,
    val to: RecipeRefDto,
    val servings: Double,
    val before: NutritionDto,
    val after: NutritionDto,
    val takes: List<UseUpTakeDto>,
    val packs: PacksBeforeAfterDto,
    /** The other meals the dish is cooked for, which the figures count; an older instance does not say. */
    val cooking: CookingChangeDto? = null,
    /** A model's sentence on the swap, where one was asked and said one. */
    val reason: String? = null,
    /** The note of a model's pick, for the swap a model put first. */
    val pick: String? = null,
)

/** POST `/meal-plans/:id/use-up`: swaps that would use up what a plan opens; nothing is written. */
@Serializable
data class UseUpSuggestionsDto(val revision: Int, val suggestions: List<UseUpSuggestionDto>, val aiMeta: AiGenerationMetaDto? = null)

/** POST `/meal-plans/:id/days/:dayId/variations/take`. */
@Serializable
data class TakeDayVariationRequest(val offer: String, val together: Boolean = false)

/** PATCH `/meal-plans/:id/meals/:mealId/eaten`. */
@Serializable
data class SetMealEatenRequest(
    val eaten: Boolean,
    /** Of a shared meal: the other person's meal is marked as well, their day balanced as this one is. */
    val forAll: Boolean = false,
)

/**
 * PATCH `/meal-plans/:id/cook-apart`: the dishes both people of a joint plan eat cooked [apart] or in one pot, in both
 * plans: those from today that neither portion of is eaten, and the plan's own setting; with [date] that day's alone.
 */
@Serializable
data class SetCookApartRequest(val apart: Boolean, val date: String? = null)

/** PATCH `/meal-plans/:id/shared-meals/:sharedMealId`: a shared meal cooked [apart], each portion on its own, or in one pot. */
@Serializable
data class SetSharedMealRequest(val apart: Boolean)

/** A portion of a meal: its servings as eaten and its kcal. */
@Serializable
data class LeftoverPortionDto(val servings: Double, val calories: Double)

/**
 * A meal of the next day a leftover may take the place of: what it holds now, the other person of a
 * joint plan it is shared with ([sharedWith]), and its cooking ahead.
 */
@Serializable
data class LeftoverPlaceDto(
    val mealType: String,
    val name: String,
    val calories: Double,
    val sharedWith: String? = null,
    val cookAhead: String? = null,
    val cookedWith: List<CookedPlaceDto>,
)

/** Of a shared meal, the other person's side of a leftover for both. */
@Serializable
data class LeftoverOtherDto(
    val profileName: String,
    val eaten: Boolean,
    val portion: LeftoverPortionDto,
    val places: List<String>,
)

/** GET `/meal-plans/:id/meals/:mealId/leftover`: where what is left of a meal can go. Nothing is written. */
@Serializable
data class LeftoverOfferDto(
    val planId: String,
    val date: String,
    val portion: LeftoverPortionDto,
    val places: List<LeftoverPlaceDto>,
    val other: LeftoverOtherDto? = null,
)

/**
 * POST `/meal-plans/:id/meals/:mealId/leftover`: what is left of a meal, the part [left] of its portion
 * (1 where nothing was eaten), to the meal of the next day at [mealType]; [forAll] the other person's too,
 * of which [theirLeft] is left.
 */
@Serializable
data class PutLeftoverRequest(
    val mealType: String,
    val left: Double,
    val forAll: Boolean? = null,
    val theirLeft: Double? = null,
    /** The rest of the meal's pot cooked already goes, beside its portion: [left] is 1, and nobody else's. */
    val fromPot: Boolean? = null,
)

/** POST `/meal-plans/:id/days/:date/custom-meal`: a meal of the user's own, what one serving holds, and how many servings it is. */
@Serializable
data class AddCustomMealRequest(
    /** Its name; none for a meal [of] something, which names it. */
    val name: String? = null,
    val mealType: String,
    /** What one serving holds; none for a meal [of] something, whose figures the server works out. */
    val nutrition: EnteredNutritionDto? = null,
    val servings: Double = 1.0,
    /** A meal of the same day this one is eaten in the place of: it leaves the day. */
    val replaces: String? = null,
    /** What the meal is of, chosen as an entry of the diary is; none for one typed by its figures. */
    val of: CustomMealOfDto? = null,
)

/** What a meal of one's own is of, as an entry of the diary is: `recipe` in [servings], `ingredient` in [amount], `product` in [quantity]. */
@Serializable
data class CustomMealOfDto(
    val kind: String,
    val recipeId: String? = null,
    val servings: Double? = null,
    val ingredientId: String? = null,
    val amount: DiaryAmountRequest? = null,
    val productId: String? = null,
    val quantity: Double? = null,
)

/** What one serving of a meal of one's own holds: a macronutrient left out is estimated, and the meal says so. */
@Serializable
data class EnteredNutritionDto(val calories: Double, val protein: Double? = null, val fat: Double? = null, val carbs: Double? = null)

/** A meal's scale put back as it was. */
@Serializable
data class RestoreScaleDto(val mealId: String, val scale: Double)

/**
 * POST `/meal-plans/:id/rebalance`: `day` balances [date], or puts back the scales of [restore];
 * `plan` balances the days from [date], today where it is left out, to the end of the plan.
 */
@Serializable
data class RebalanceRequest(val scope: String, val date: String? = null, val restore: List<RestoreScaleDto>? = null)

// ── Shopping lists (packages/shared/src/shopping-list.ts) ───────────────────

@Serializable
data class ShoppingListItemDto(
    val id: String,
    val ingredientId: String,
    /** The ingredient's name in the language the request asked for. */
    val name: String,
    /** Platform `ProductCategory` value, e.g. `vegetables` | `dairy` | `pantry` … */
    val category: String,
    /** Total needed, canonical unit, duplicates merged. */
    val totalQuantity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    /** What to call [unit] when showing the row: `slice` for bread, `clove` for garlic. */
    val displayUnit: String,
    /** Pantry coverage snapshot at generation time (the "from pantry" chip). */
    val alreadyHaveQuantity: Double = 0.0,
    /** totalQuantity - alreadyHaveQuantity, floored at 0. */
    val toBuyQuantity: Double,
    /** What the user has obtained, the pantry's share included; null until the row is first edited. */
    val purchasedQuantity: Double? = null,
    /** The day what was bought for the row was bought by weight ("Kupione na wagę"); null where in packs or not yet. */
    val boughtLooseOn: String? = null,
    /** Fresh meat or fish sold in packs, which may be bought by weight instead. */
    val byWeight: Boolean = false,
    /** Earliest best-before among contributing pantry rows, or null. */
    val pantryBestBefore: String? = null,
    /**
     * Part of what the row counts at home is fresh stock past its day that nobody said is still good: a list made
     * now would not count it. None from an API that does not say it.
     */
    val pastInPantry: Boolean = false,
    /**
     * What the freezer holds of the food that the row does not count as at home, in the row's unit: packages the plan
     * leaves frozen; none from an API that does not say it.
     */
    val frozenKept: Double = 0.0,
    /** Estimated calories contributed by this line (informational). */
    val estimatedCalories: Double,
    /** What a piece weighs, for a row counted in pieces of some kind; null for one weighed. */
    val gramsPerPiece: Double? = null,
    /** How the row is bought in packs; null for an ingredient not sold in packs, or nothing left to buy. */
    val packs: ShoppingPacksDto? = null,
    /** Of a row of fresh meat or fish, which of its packs to buy later than the list's first day, and from which day. */
    val buyLater: List<BuyLaterDto> = emptyList(),
    val checked: Boolean = false,
    /** What each profile's plan needs of the row, on a household list; none on a plan's own. */
    val shares: List<ItemShareDto> = emptyList(),
    /**
     * Whose pantry holds what is at home, where more than the row's own counts: every pantry of a household list's
     * row, and the others a part counts on; none otherwise, and from an API that does not say it.
     */
    val pantries: List<RowPantryDto> = emptyList(),
)

/** [count] packs of [size] [sizeUnit], which come to [quantity] in the row's unit. */
@Serializable
data class ShoppingPacksDto(val count: Int, val size: Double, val sizeUnit: String, val quantity: Double)

/** [packs] of a row's packs, bought from the day [from] (yyyy-MM-dd) on at the earliest. */
@Serializable
data class BuyLaterDto(val packs: Int, val from: String)

@Serializable
data class ShoppingListGroupDto(
    val category: String,
    val items: List<ShoppingListItemDto>,
    /** What the entries of the group come to in kilocalories, an estimate as each of theirs is. */
    val estimatedCalories: Double,
)

@Serializable
data class ShoppingListDto(
    val id: String,
    val planId: String,
    val fromDate: String,
    val toDate: String,
    val groups: List<ShoppingListGroupDto>,
    val totalEstimatedCalories: Double,
    /**
     * The plan's menu for these dates no longer needs what the list says: a meal was swapped or
     * resized after the list was made. Generating a list for the same dates again replaces it.
     */
    val stale: Boolean,
    /** The household list the list is a part of, with the profiles it is for; null for a list of its own. */
    val household: ShoppingListHouseholdDto? = null,
    val createdAt: String,
)

/** What a profile's plan needs of a row of a household list, in the row's unit. */
@Serializable
data class ItemShareDto(val profileId: String, val profile: String, val totalQuantity: Double)

/** What the pantry of a profile holds of what is at home for a row, in the row's unit. */
@Serializable
data class RowPantryDto(val profileId: String, val profile: String, val quantity: Double)

/** The household list a plan's own list is a part of: its id, and the names of the profiles it is for. */
@Serializable
data class ShoppingListHouseholdDto(val id: String, val profiles: List<String>)

/**
 * A household list: one list from the plans of several profiles for the same days, each plan's own
 * list of the days a part of it, its rows summed by ingredient with what each profile needs of them.
 */
@Serializable
data class HouseholdListDto(
    val id: String,
    val fromDate: String,
    val toDate: String,
    val parts: List<HouseholdPartDto>,
    val groups: List<ShoppingListGroupDto>,
    val totalEstimatedCalories: Double,
    /** A plan's menu of the days changed after the list was made. */
    val stale: Boolean,
    val createdAt: String,
)

/** A plan's own list as a part of a household list: whose plan it is, its days, and whether it is out of date. */
@Serializable
data class HouseholdPartDto(
    val listId: String,
    val planId: String,
    val profileId: String,
    val profile: String,
    val fromDate: String,
    val toDate: String,
    val stale: Boolean,
)

/** POST `/household-lists`: a household list of the plans [planIds], one of each profile, for the days from [fromDate] to [toDate]. */
@Serializable
data class GenerateHouseholdListRequest(val planIds: List<String>, val fromDate: String, val toDate: String)

/** An ingredient named by its id and its name. */
@Serializable
data class IngredientRefDto(val ingredientId: String, val name: String)

/** A meal of a list's days, as a proposal of the list names it. */
@Serializable
data class ProposalMealDto(val plannedMealId: String, val date: String, val mealType: String, val title: String)

/**
 * Something a shopping list could do without, by its [kind]: `merge`, two rows one ingredient could
 * stand for ([from], [to], the [meals] that use [from], [packsSaved]); or `leftover`, a row whose
 * packs leave more than a fifth of one ([ingredientId], [name], [left] of [packSize] in [unit]).
 * The fields of the other kind are absent.
 */
@Serializable
data class ListProposalDto(
    val kind: String,
    val from: IngredientRefDto? = null,
    val to: IngredientRefDto? = null,
    val meals: List<ProposalMealDto> = emptyList(),
    val packsSaved: Int? = null,
    val ingredientId: String? = null,
    val name: String? = null,
    val unit: String? = null,
    val left: Int? = null,
    val packSize: Double? = null,
    /** A model's sentence on it, where one was asked and said one. */
    val reason: String? = null,
)

/** POST `/shopping-lists/:id/proposals`: what a list could do without; nothing is written. */
@Serializable
data class ListProposalsDto(val planId: String, val proposals: List<ListProposalDto>, val aiMeta: AiGenerationMetaDto? = null)

/** POST `/shopping-lists/generate` — dates default to the plan's full range. */
@Serializable
data class GenerateShoppingListRequest(
    val planId: String,
    val fromDate: String? = null,
    val toDate: String? = null,
)

/**
 * PATCH `/shopping-lists/:id/items/:itemId`: what changed of a row, nothing else. A
 * `purchasedQuantity` that reaches the row's need ticks it; [JsonNull] clears it, which the
 * encoder writes where a Kotlin null is left out.
 */
@Serializable
data class UpdateShoppingItemRequest(
    /** Everything the user has for the row, the part at home included: a number, or [JsonNull]. */
    val purchasedQuantity: JsonElement? = null,
    val checked: Boolean? = null,
    /** What is at home of the row, in the place of what the list took from the pantry. */
    val alreadyHaveQuantity: Double? = null,
    /** Whether what was bought beyond what was at home was bought by weight, on the client's day. */
    val boughtLoose: Boolean? = null,
)

// ── Diary (packages/shared/src/diary.ts) ─────────────────────────────────────

/** What a serving of a meal of one's own holds: its energy, and of the macronutrients those that are known. */
@Serializable
data class DiaryMealNutritionDto(
    val calories: Double,
    val protein: Double? = null,
    val fat: Double? = null,
    val carbs: Double? = null,
)

/** An amount of an ingredient as an entry is written with it. */
@Serializable
data class DiaryAmountRequest(val quantity: Double, val unit: String)

/**
 * POST `/diary/entries`: an entry for a day of a profile's diary, under [mealType]. Of [kind]
 * `recipe`, with [recipeId] and [servings]; of `ingredient`, with [ingredientId] and [amount]; of
 * `product`, with [productId] and [quantity]; of `meal`, with [name], [servings] and [nutrition].
 */
@Serializable
data class CreateDiaryEntryRequest(
    val profileId: String,
    val date: String,
    val mealType: String,
    val kind: String,
    val recipeId: String? = null,
    val servings: Double? = null,
    val ingredientId: String? = null,
    val amount: DiaryAmountRequest? = null,
    val productId: String? = null,
    val quantity: Double? = null,
    val name: String? = null,
    val nutrition: DiaryMealNutritionDto? = null,
)

/**
 * PATCH `/diary/entries/:id`: what changes of an entry, nothing else: its meal, how much of it there
 * was, for an entry of a product a product of the reader's own it is of from now on, and for a meal
 * of one's own its name and the figures of a serving.
 */
@Serializable
data class UpdateDiaryEntryRequest(
    val mealType: String? = null,
    val servings: Double? = null,
    val quantity: Double? = null,
    val productId: String? = null,
    val name: String? = null,
    val nutrition: DiaryMealNutritionChangeDto? = null,
)

/**
 * The figures of a serving of a meal of one's own, changed: its energy and each macronutrient, the one
 * not known sent as null so that the server estimates it, as when the meal was written.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class DiaryMealNutritionChangeDto(
    val calories: Double,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val protein: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val fat: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val carbs: Double? = null,
)

/** PUT `/recipes/:id/text`: new words for a recipe of one's own made by swapping an ingredient, in the reader's language. */
@Serializable
data class RecipeTextRequest(val title: String, val description: String, val steps: List<String>)

/** POST `/diary/copy`: what was eaten on [from] written into [to]. */
@Serializable
data class CopyDiaryDayRequest(val profileId: String, val from: String, val to: String)

/** What a product's label says in 100 of its unit: kcal and grams, null where it says nothing that can be right. */
@Serializable
data class ProductPer100Dto(
    val calories: Double? = null,
    val protein: Double? = null,
    val fat: Double? = null,
    val carbs: Double? = null,
    val fiber: Double? = null,
    val sugars: Double? = null,
    val salt: Double? = null,
    val saturatedFat: Double? = null,
)

/**
 * A product with a barcode the instance knows: its pack in the words of its label, what a pack holds
 * and a serving is in its [unit] (`g` | `ml`) where the label says, and whether its figures do not add
 * up ([doubtful]) or its energy is worked out from its macronutrients ([energyWorkedOut]).
 */
@Serializable
data class ProductDto(
    val id: String,
    /** Null only for a product of the reader's own written without one. */
    val code: String? = null,
    /** `open_food_facts`, `instance` (a person's, accepted) or `own` (the reader's). */
    val source: String = "open_food_facts",
    val name: String,
    val brand: String? = null,
    val pack: String? = null,
    val unit: String,
    val packAmount: Double? = null,
    val servingAmount: Double? = null,
    val per100: ProductPer100Dto,
    /** Its alcohol as the label says it, in % vol; null where it says nothing of it, and from an API that does not say. */
    val alcoholByVolume: Double? = null,
    val energyWorkedOut: Boolean,
    val doubtful: Boolean,
    /** A product of the reader's own for a code the base holds: their figures in place of the base's, never sent. */
    val correction: Boolean = false,
)

/** A product of the account's own: `own`, `sent` to the reviewers or `rejected`, with the reason. */
@Serializable
data class OwnProductDto(
    val id: String,
    val code: String? = null,
    val name: String,
    val brand: String? = null,
    val pack: String? = null,
    val unit: String,
    val packAmount: Double? = null,
    val servingAmount: Double? = null,
    val per100: ProductPer100Dto,
    val alcoholByVolume: Double? = null,
    val energyWorkedOut: Boolean,
    val doubtful: Boolean,
    val correction: Boolean = false,
    val state: String,
    val reason: String? = null,
)

@Serializable
data class OwnProductsDto(val items: List<OwnProductDto>)

/** A product of one's own as it is written: what is left out is not known, and a changed product says that as well. */
@Serializable
data class OwnProductPer100Dto(
    val calories: Double,
    val protein: Double? = null,
    val fat: Double? = null,
    val saturatedFat: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fiber: Double? = null,
    val salt: Double? = null,
)

@Serializable
data class OwnProductBodyDto(
    val code: String? = null,
    val name: String,
    val brand: String? = null,
    val pack: String? = null,
    val unit: String,
    val packAmount: Double? = null,
    val servingAmount: Double? = null,
    val per100: OwnProductPer100Dto,
    /** Its alcohol as the pack says it, in % vol; sent only to an instance that takes it ([ProductsConfigDto.alcohol]). */
    val alcoholByVolume: Double? = null,
)

/** What a search of the products the instance holds found, those people scan most first. */
@Serializable
data class ProductSearchResultDto(val items: List<ProductDto>)

/**
 * The amount of an ingredient or a product an entry holds: as it was given, and as it is shown; [gramsPerPiece] what a
 * piece of its ingredient weighs, where it is counted in pieces that have a weight.
 */
@Serializable
data class DiaryAmountDto(val quantity: Double, val unit: String, val shown: DisplayAmountDto, val gramsPerPiece: Double? = null)

/** An entry of a diary: its figures were worked out when it was written, and are kept. */
@Serializable
data class DiaryEntryDto(
    val id: String,
    val mealType: String,
    /** `recipe` | `ingredient` | `product` | `meal`. */
    val kind: String,
    val name: String,
    /** The recipe or the ingredient it is of, while they are there. */
    val recipeId: String? = null,
    val ingredientId: String? = null,
    /** Where the figures of a product came from when it was written: `open_food_facts`, `instance` or `own`. */
    val productSource: String? = null,
    /** The code of the product it is of, where it has one: what a correction of it is written for. */
    val productCode: String? = null,
    /** Servings of a recipe or of a meal of one's own; null for an ingredient or a product. */
    val servings: Double? = null,
    val amount: DiaryAmountDto? = null,
    val nutrition: NutritionDto,
    /** Its macronutrients were estimated: a meal of one's own written by its energy. */
    val estimated: Boolean,
    /** Of a meal of one's own, which macronutrients (`protein`, `fat`, `carbs`) were estimated. */
    val estimatedMacros: List<String> = emptyList(),
    /** Something was taken off the pantry for it, as the user confirmed: its removal offers to give that back first. */
    val takenFromPantry: Boolean = false,
    /**
     * Of an entry as it is written or changed (`WrittenDiaryEntry`): where it is of today, what it did to the day of
     * the plan the diary shows, sized again with the entry counted as eaten; null otherwise, and in a day's list.
     */
    val planChange: RebalanceResultDto? = null,
)

/** What a day aims at: the target of the plan's day, or the profile's own ([from] `plan` | `profile`). */
@Serializable
data class DiaryTargetDto(
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val from: String,
    /** As [MacrosDto] has it. */
    val carbsFloor: Double? = null,
    /** How the day's macros are judged: the kinds of the profile in force on the day; null for aims alone. */
    val kinds: MacroKindsDto? = null,
)

/** A meal of the plan that holds the day, as the diary shows it. */
@Serializable
data class DiaryPlanMealDto(
    val id: String,
    val mealType: String,
    val name: String,
    /** The recipe it is of; null for a meal of one's own. */
    val recipeId: String? = null,
    /** What is drawn for its dish, as its recipe says it; null for a meal of one's own, and from an instance that does not say. */
    val dish: String? = null,
    val eaten: Boolean,
    val nutrition: NutritionDto,
    /** A meal of a joint plan cooked in one pot: its figures are the planned portion, which a split comes only near. */
    val fromPot: Boolean = false,
    /** What was put on this person's plate beside the dish, counted in [nutrition]; null where nothing was. */
    val topping: DiaryToppingDto? = null,
)

/** A topping eaten with a meal of the plan: its food and amount. */
@Serializable
data class DiaryToppingDto(val name: String, val display: DisplayAmountDto)

/** A meal eaten on the day from another plan of the profile: as a meal of the plan says it, with the plan it is of. */
@Serializable
data class EatenInOtherPlanDto(
    val id: String,
    val mealType: String,
    val name: String,
    val recipeId: String? = null,
    val eaten: Boolean,
    val nutrition: NutritionDto,
    val fromPot: Boolean = false,
    val topping: DiaryToppingDto? = null,
    val planId: String,
)

/** The plan that holds a day: its meals of the day, and where the day stands with the diary counted as eaten. */
@Serializable
data class DiaryDayPlanDto(
    val id: String,
    /** The plan's day, whose history the diary opens; null from a server older than it. */
    val dayId: String? = null,
    val skipped: Boolean,
    val meals: List<DiaryPlanMealDto>,
    val calorieDelta: Double,
    /** `over` | `under` when the day is outside a tenth either side of its target; null inside it. */
    val offTarget: String? = null,
    /** As [MealPlanDayDto.resizes] of the same day. */
    val resizes: Boolean = true,
)

/** The grams of alcohol a day's entries hold, and the energy in them. */
@Serializable
data class EatenAlcoholDto(val grams: Double, val calories: Double)

/** GET `/diary/day`: a day of a profile's diary. */
@Serializable
data class DiaryDayDto(
    val profileId: String,
    val date: String,
    val target: DiaryTargetDto,
    /** The plan that holds the day; null on a day no plan holds. */
    val plan: DiaryDayPlanDto? = null,
    val entries: List<DiaryEntryDto>,
    /** What was eaten: the plan's meals marked as eaten, and every entry. */
    val eaten: NutritionDto,
    /** Its carbohydrate as the day's diet counts it: less its fibre on keto and low-carb, else none; none from an API that does not say. */
    val eatenCountedCarbs: Double? = null,
    /** A figure of what was eaten is estimated. */
    val estimated: Boolean,
    /** Fibre, sugars, salt and saturated fat of what was eaten. */
    val eatenLabel: LabelTotalsDto? = null,
    /** The alcohol of the entries that say it, a part of [eaten]'s energy; null on a day none holds any, and from an API that does not say. */
    val eatenAlcohol: EatenAlcoholDto? = null,
    /** The limits of the profile the day crosses. */
    val labelNotes: List<LabelLimitNoteDto> = emptyList(),
    /** What was eaten on the day from the profile's other plans, counted in [eaten]; none from an API that does not say it. */
    val otherPlans: List<EatenInOtherPlanDto> = emptyList(),
    /**
     * The kind of the day's weekday in the profile's week, as the profile had it on the day (`normal`, `rest`,
     * `training`); null where a plan holds the day, and from an API that does not say.
     */
    val weekKind: String? = null,
    /** The day's own setting ("Ustawienia dnia"); null where it has none, where a plan holds the day, and from an API that does not say. */
    val setting: DiaryDaySettingDto? = null,
    /**
     * The meals a day the profile's target rules shows even with nothing in them, each with its share of the day's target
     * in kcal where the profile shows the shares; null where a plan holds the day, or the instance does not say.
     */
    val meals: List<DayMealDto>? = null,
)

/** A meal of the profile a day shows, and its share of the day's target where the profile shows the shares. */
@Serializable
data class DayMealDto(val mealType: String, val target: Int? = null)

/** A day's own kind (`normal`, `rest`, `training`) or calorie target, one of the two. */
@Serializable
data class DiaryDaySettingDto(val dayType: String? = null, val calorieTarget: Int? = null)

/** PUT `/diary/day-setting`: a day of the diary no plan holds takes a kind or a calorie target of its own. */
@Serializable
data class DiaryDaySettingRequest(
    val profileId: String,
    val date: String,
    val dayType: String? = null,
    val calorieTarget: Int? = null,
)

/** What a copy of a day did: how many entries it wrote, and the day as it is now. */
@Serializable
data class DiaryCopyResultDto(
    val copied: Int,
    val day: DiaryDayDto,
    /** Where the copy is into today, what it did to the day of the plan the diary shows (`WrittenDiaryCopy`). */
    val planChange: RebalanceResultDto? = null,
)

/** Energy and the three macros of a day of the diary's files, in kcal and grams. */
@Serializable
data class ExportFiguresDto(val calories: Double, val protein: Double, val fat: Double, val carbs: Double)

/** A day of the diary's files: what it aimed at and ate, the water drunk and the last weight noted (null where none). */
@Serializable
data class ExportDayDto(
    val date: String,
    val target: ExportFiguresDto,
    val eaten: ExportFiguresDto,
    val waterMl: Int? = null,
    val weightKg: Double? = null,
)

/** A thing eaten of the diary's files: an entry, or a meal of a plan marked eaten. */
@Serializable
data class ExportEntryDto(
    val date: String,
    val mealType: String,
    val name: String,
    val servings: Double? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    /** Grams of alcohol, where what was eaten says it. */
    val alcohol: Double? = null,
    val estimated: Boolean = false,
    val fromPlan: Boolean = false,
)

/** The diary of a span as its two files take it (`GET /diary/export`). */
@Serializable
data class DiaryExportDto(val from: String, val to: String, val days: List<ExportDayDto>, val entries: List<ExportEntryDto>)
