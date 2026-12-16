// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit binding for the authenticated Diet App API surface. Every call is
 * held to the copy of the API's contract in contract/ (docs/contracts/api-contract.md).
 * Auth endpoints live on [AuthApiService], and the routes a model may take part in on
 * [ModelApiService].
 */
interface DietApiService {

    // ── Account (users/me) ──────────────────────────────────────────────────

    @GET("users/me")
    suspend fun me(): SessionUserDto

    /** Chooses what AI the account has. */
    @PATCH("users/me")
    suspend fun updateSettings(@Body body: UpdateUserSettingsRequest): SessionUserDto

    /** Chooses the unit the account's weights are shown and typed in; null gives the choice back to where the phone is. */
    @PATCH("users/me")
    suspend fun chooseWeightUnit(@Body body: WeightUnitRequest): SessionUserDto

    /** Saves the phone's time zone as the account's, whose hours the account's reminders keep. */
    @PATCH("users/me")
    suspend fun saveTimeZone(@Body body: TimeZoneRequest): SessionUserDto

    /** Sends the mail that confirms the account's address again; answered 202. */
    @POST("users/me/email/resend-verification")
    suspend fun resendVerification()

    /** Deletes the account and everything it holds, for its password; answered 204. */
    @HTTP(method = "DELETE", path = "users/me", hasBody = true)
    suspend fun deleteAccount(@Body body: DeleteAccountRequest)

    /** Whether the account signs in with a second step, since when, and how many recovery codes it has left. */
    @GET("users/me/second-factor")
    suspend fun secondFactor(): SecondFactorStateDto

    /** A secret to set an authenticator app up with, for the password; it counts from its first code on. */
    @POST("users/me/second-factor/setup")
    suspend fun proposeSecondFactor(@Body body: SecondFactorSetupRequest): SecondFactorSetupDto

    /** The first code: signing in takes one from now on; answered with the recovery codes, this once. */
    @POST("users/me/second-factor")
    suspend fun beginSecondFactor(@Body body: SecondFactorConfirmRequest): RecoveryCodesDto

    /** New recovery codes in the place of the ones the account had, for the password and a code. */
    @POST("users/me/second-factor/recovery-codes")
    suspend fun newRecoveryCodes(@Body body: SecondFactorProofRequest): RecoveryCodesDto

    /** Switches the second step off, for the password and a code; answered 204. */
    @HTTP(method = "DELETE", path = "users/me/second-factor", hasBody = true)
    suspend fun endSecondFactor(@Body body: SecondFactorProofRequest)

    /** The open sessions of the account, the one used last first. */
    @GET("users/me/sessions")
    suspend fun sessions(): List<AccountSessionDto>

    /** Ends one session of the account; answered 204, or 404 `SESSION_NOT_FOUND`. */
    @DELETE("users/me/sessions/{id}")
    suspend fun endSession(@Path("id") id: String)

    /** Ends every session of the account, the one asking included; answered 204. */
    @DELETE("users/me/sessions")
    suspend fun endAllSessions()

    // ── AI ──────────────────────────────────────────────────────────────────

    /** What AI the account has now: the mode it chose, and what is left of the instance's allowance. */
    @GET("ai/quota")
    suspend fun aiQuota(): AiQuotaStatusDto

    /** The providers the account set up, without their keys, the one asked first first. */
    @GET("ai/providers")
    suspend fun aiProviders(): List<AiProviderConfigDto>

    /** Saves the account's configuration of a provider: made the first time, replaced afterwards. */
    @PUT("ai/providers")
    suspend fun saveAiProvider(@Body body: AiProviderConfigRequest): AiProviderConfigDto

    /** Removes a provider of the account, with its key; answered 204, or 404 `AI_CONFIG_NOT_FOUND`. */
    @DELETE("ai/providers/{id}")
    suspend fun removeAiProvider(@Path("id") id: String)

    // ── Favourites ──────────────────────────────────────────────────────────

    /**
     * The recipes a profile marked, each with its recipe: narrowed to those whose title holds
     * [search], those for [mealType], those marked as [sentiment] and those under [tag], in the
     * order [sort] names (`newest`, `title`, `calories`; the mark made last first where it is left out).
     */
    @GET("favorites")
    suspend fun favorites(
        @Query("profileId") profileId: String,
        @Query("search") search: String? = null,
        @Query("mealType") mealType: String? = null,
        @Query("sentiment") sentiment: String? = null,
        @Query("tag") tag: String? = null,
        @Query("sort") sort: String? = null,
    ): List<MarkedRecipeDto>

    /**
     * Marks a recipe for a profile; marking it again replaces what was said of it before. The mark
     * the API answers with is not read: a class nothing reads is one R8 takes out of a release build.
     */
    @POST("favorites")
    suspend fun markRecipe(@Body body: AddFavoriteRequest)

    /** Takes a profile's mark off a recipe; 404 `FAVORITE_NOT_FOUND` where there was none. */
    @DELETE("favorites/{profileId}/{recipeId}")
    suspend fun unmarkRecipe(@Path("profileId") profileId: String, @Path("recipeId") recipeId: String)

    @GET("favorite-sets")
    suspend fun favoriteSets(@Query("profileId") profileId: String): List<FavoriteSetDto>

    /** Puts the recipes of a set on days of a plan, each in the place of the day's meal of its kind; answers the plan. */
    @POST("favorite-sets/{id}/apply")
    suspend fun applyFavoriteSet(@Path("id") id: String, @Body body: ApplyFavoriteSetRequest): MealPlanDto

    // ── Profiles ────────────────────────────────────────────────────────────

    @GET("profiles")
    suspend fun profiles(): List<ProfileDto>

    @GET("profiles/{id}")
    suspend fun profile(@Path("id") id: String): ProfileDto

    /** Deterministic calorie target — engine-owned, rendered as-is. */
    @GET("profiles/{id}/calories")
    suspend fun calories(@Path("id") profileId: String): CalorieCalculationDto

    @POST("profiles")
    suspend fun createProfile(@Body body: NewProfileDto): ProfileDto

    /** The target weight reached: the pace becomes keeping the weight, so the daily target equals maintenance. */
    @POST("profiles/{id}/keep-weight")
    suspend fun keepWeight(@Path("id") id: String): ProfileDto

    /** The offer to keep the weight put off for two weeks. */
    @POST("profiles/{id}/keep-weight/later")
    suspend fun putOffKeepingWeight(@Path("id") id: String): ProfileDto

    @DELETE("profiles/{id}")
    suspend fun deleteProfile(@Path("id") id: String)

    @PATCH("profiles/{id}/preferences")
    suspend fun updatePreferences(@Path("id") id: String, @Body body: ProfilePreferencesPatchDto): ProfileDto

    /** Changes some parts of a profile, and no other: its preferences stay as they are. */
    @PATCH("profiles/{id}")
    suspend fun patchProfile(@Path("id") id: String, @Body body: ProfilePatchDto): ProfileDto

    /** What typed figures come to, and each pace of loss for the same body. Nothing is kept. */
    @POST("profiles/calories")
    suspend fun previewCalories(@Body body: CaloriePreviewRequestDto): CaloriePreviewDto

    // ── Weights ─────────────────────────────────────────────────────────────

    /** The weights logged for a profile, the newest first: those taken [since] a moment, where it is given. */
    @GET("weights")
    suspend fun weights(@Query("profileId") profileId: String, @Query("since") since: String? = null): List<WeightEntryDto>

    /**
     * The weights of a profile by day in [timeZone] (as IANA names it), the oldest day first: from the
     * day [since] falls on, where it is given.
     */
    @GET("weights/days")
    suspend fun weightDays(
        @Query("profileId") profileId: String,
        @Query("since") since: String?,
        @Query("timeZone") timeZone: String,
    ): List<WeightDayDto>

    /**
     * Logs a weight of a profile; answers it as the API keeps it. Sent again with the same [key], it
     * is answered with the weight the first request logged.
     */
    @POST("weights")
    suspend fun logWeight(@Header("Idempotency-Key") key: String?, @Body body: LogWeightRequest): WeightEntryDto

    /** Removes a logged weight; answered 204. */
    @DELETE("weights/{id}")
    suspend fun deleteWeight(@Path("id") id: String)

    // ── Water ───────────────────────────────────────────────────────────────

    /** The water of a profile's [day] (`YYYY-MM-DD`), with the seven days that end with it. */
    @GET("water")
    suspend fun water(@Query("profileId") profileId: String, @Query("day") day: String): WaterDayDto

    /**
     * Adds water drunk on a profile's day; answers the day as it then is. Sent again with the same
     * [key] within a week, it writes nothing and is answered as the first one was.
     */
    @POST("water")
    suspend fun addWater(@Header("Idempotency-Key") key: String?, @Body body: AddWaterRequest): WaterDayDto

    /** Removes an entry of water written by mistake; answers its day as it then is. */
    @DELETE("water/{id}")
    suspend fun deleteWater(@Path("id") id: String): WaterDayDto

    // ── What a day takes out of the freezer ───────────────────────────────────

    /**
     * Answers what [body]'s day takes out of the freezer: the packages taken out ("Wyjęte", "Wybierz paczki") or
     * nothing ("Nic nie wyjmuję"); answers the day's answer.
     */
    @POST("profiles/{profileId}/thaw")
    suspend fun answerThaw(@Path("profileId") profileId: String, @Body body: ThawAnswerRequestDto)

    /** "Cofnij": the answer of [date] taken back, before the day. */
    @DELETE("profiles/{profileId}/thaw/{date}")
    suspend fun undoThaw(@Path("profileId") profileId: String, @Path("date") date: String)

    // ── Notifications ───────────────────────────────────────────────────────

    /** The notifications of the account's profiles that are not read yet. */
    @GET("notifications/unread")
    suspend fun unreadNotifications(): List<NotificationDto>

    /** Marks a notification read; answered 204. */
    @POST("notifications/{id}/read")
    suspend fun readNotification(@Path("id") id: String)

    /** Marks every notification of the account read, and says how many there were. */
    @POST("notifications/read-all")
    suspend fun readAllNotifications(): UpdatedDto

    // ── Pantry ──────────────────────────────────────────────────────────────

    // ── Diary ───────────────────────────────────────────────────────────────

    /** What the diary and the weights of the three weeks before today say a profile really uses, and the correction proposed. */
    @GET("diary/expenditure")
    suspend fun expenditure(@Query("profileId") profileId: String): ExpenditureDto

    /** Takes the correction proposed; refused where none is. */
    @POST("diary/expenditure/accept")
    suspend fun acceptExpenditure(@Body body: ExpenditureRequest): ExpenditureDto

    /** Puts the proposal off for two weeks. */
    @POST("diary/expenditure/later")
    suspend fun putOffExpenditure(@Body body: ExpenditureRequest): ExpenditureDto

    /** Takes a kept correction away: the formula's target again, and no proposal for two weeks. */
    @POST("diary/expenditure/drop")
    suspend fun dropExpenditure(@Body body: ExpenditureRequest): ExpenditureDto

    /** A profile's week in sum: the seven days that end with [to] (`YYYY-MM-DD`), yesterday where it is not given. */
    @GET("diary/week")
    suspend fun weekSummary(@Query("profileId") profileId: String, @Query("to") to: String? = null): WeekSummaryDto

    /** The diary of a profile from [from] to [to] (`YYYY-MM-DD`) as its two files take it: its days and everything eaten. */
    @GET("diary/export")
    suspend fun diaryExport(@Query("profileId") profileId: String, @Query("from") from: String, @Query("to") to: String): DiaryExportDto

    /** A day of a profile's diary: the entries written for it, the plan's meals, and what was eaten against its target. */
    @GET("diary/day")
    suspend fun diaryDay(@Query("profileId") profileId: String, @Query("date") date: String): DiaryDayDto

    /** What the add window of the meal [mealType] offers before anything is chosen: what was eaten often there, then lately. */
    @GET("diary/recent")
    suspend fun diaryRecent(@Query("profileId") profileId: String, @Query("mealType") mealType: String): DiaryRecentDto

    /** Gives a day no plan holds a kind or a calorie target of its own ("Ustawienia dnia"); answered with the day. */
    @PUT("diary/day-setting")
    suspend fun setDiaryDay(@Body body: DiaryDaySettingRequest): DiaryDayDto

    /** Gives a day back to the kind of its weekday in the profile's week; answered with the day. */
    @DELETE("diary/day-setting")
    suspend fun clearDiaryDay(@Query("profileId") profileId: String, @Query("date") date: String): DiaryDayDto

    /** Writes an entry; sent again with the same [key], it is answered with the entry the first request wrote. */
    @POST("diary/entries")
    suspend fun addDiaryEntry(@Header("Idempotency-Key") key: String?, @Body body: CreateDiaryEntryRequest): DiaryEntryDto

    /**
     * Changes an entry: its meal, or how much of it there was, which changes its figures in proportion;
     * or the product of the reader's own an entry of a product is of, whose label then gives its figures.
     */
    @PATCH("diary/entries/{id}")
    suspend fun changeDiaryEntry(@Path("id") id: String, @Body body: UpdateDiaryEntryRequest): DiaryEntryDto

    /** Removes an entry; answered 204, or 404 `DIARY_ENTRY_NOT_FOUND`. */
    @DELETE("diary/entries/{id}")
    suspend fun removeDiaryEntry(@Path("id") id: String)

    /** Copies what was eaten on one day into another; sent again with the same [key], it copies nothing. */
    @POST("diary/copy")
    suspend fun copyDiaryDay(@Header("Idempotency-Key") key: String?, @Body body: CopyDiaryDayRequest): DiaryCopyResultDto

    // ── Products ────────────────────────────────────────────────────────────

    /**
     * The product of a barcode, in the form Open Food Facts keeps it. A code the instance does not hold
     * is asked of Open Food Facts, in the instance's name; 404 `PRODUCT_NOT_FOUND` where nobody knows it.
     */
    @GET("products/code/{code}")
    suspend fun productByCode(@Path("code") code: String): ProductDto

    /** What the instance holds that has every word of [search] in its name or brand and can go into a diary. */
    @GET("products")
    suspend fun searchProducts(@Query("search") search: String): ProductSearchResultDto

    /** The account's products of its own. */
    @GET("products/own")
    suspend fun ownProducts(): OwnProductsDto

    /** Writes a product of one's own; one of a code the base holds is the account's correction of it. */
    @POST("products/own")
    suspend fun writeOwnProduct(@Body body: OwnProductBodyDto): OwnProductDto

    /** Changes a product of one's own; one waiting for review leaves the queue. */
    @PATCH("products/own/{id}")
    suspend fun changeOwnProduct(@Path("id") id: String, @Body body: OwnProductBodyDto): OwnProductDto

    @DELETE("products/own/{id}")
    suspend fun removeOwnProduct(@Path("id") id: String)

    /** Sends a product to the instance's reviewers. */
    @POST("products/own/{id}/send")
    suspend fun sendOwnProduct(@Path("id") id: String): OwnProductDto

    /** Takes a product back from the queue. */
    @POST("products/own/{id}/withdraw")
    suspend fun withdrawOwnProduct(@Path("id") id: String): OwnProductDto

    /** What the people of the instance added to its base, as a file: it is kept as it comes. */
    @GET("products/additions")
    suspend fun productAdditions(): JsonObject

    /** What a profile's pantry holds, in the order of the ingredients' English names, then of their units. */
    @GET("inventory")
    suspend fun pantry(@Query("profileId") profileId: String): List<InventoryItemDto>

    /**
     * Puts some of an ingredient into a profile's pantry; answers the row it is kept in. Sent again
     * with the same [key], it is answered with that row as it is now and adds nothing.
     */
    @POST("inventory")
    suspend fun addToPantry(@Header("Idempotency-Key") key: String?, @Body body: UpsertInventoryItemRequest): InventoryItemDto

    /** Changes a row of the pantry; answers it as it is kept now. */
    @PATCH("inventory/{id}")
    suspend fun changePantryRow(@Path("id") id: String, @Body body: PatchInventoryItemRequest): InventoryItemDto

    /** Takes a row out of the pantry; answered 204. */
    @DELETE("inventory/{id}")
    suspend fun removePantryRow(@Path("id") id: String)

    /**
     * "Wyczyść spiżarnię": the profile's pantry loses what is fresh, and with [frozen] its packages in the freezer as well,
     * each row as one taken out; answered 204, a pantry with nothing to clear alike.
     */
    @DELETE("inventory")
    suspend fun clearPantry(@Query("profileId") profileId: String, @Query("frozen") frozen: Boolean)

    /**
     * "Nadal dobre": fresh stock past its day is still good, until a new day or, without one, until its day or amount
     * is changed; answers the row as it is kept now. 400 `BEST_BEFORE_PAST` for a day before the client's, 409
     * `FROZEN_KEEPS_ITS_DAY` for a package of the freezer.
     */
    @POST("inventory/{id}/still-good")
    suspend fun keepPantryRow(@Path("id") id: String, @Body body: StillGoodRequest): InventoryItemDto

    /**
     * What eating a meal of a plan takes off its profile's pantry on a day no shopping list covers, offered once it is
     * marked eaten, and what it took ("Zdejmij ze spiżarni to, co zjedzono"). Nothing changes by itself.
     */
    @GET("meal-plans/{id}/meals/{mealId}/pantry")
    suspend fun mealPantry(@Path("id") planId: String, @Path("mealId") mealId: String): EatenPantryDto

    /** Takes what eating the meal ate off the pantry, as offered: once, until it is given back. */
    @POST("meal-plans/{id}/meals/{mealId}/pantry-take")
    suspend fun takeMealPantry(@Path("id") planId: String, @Path("mealId") mealId: String)

    /** Gives back to the pantry what eating the meal took off it ("Oddaj do spiżarni"). */
    @POST("meal-plans/{id}/meals/{mealId}/pantry-return")
    suspend fun returnMealPantry(@Path("id") planId: String, @Path("mealId") mealId: String)

    /**
     * Of a meal of a joint plan marked eaten by both: what eating it takes off the pantries, both portions worked out
     * together, this plan's first, each from its own person's pantry first and what that lacks from the other's.
     */
    @GET("meal-plans/{id}/meals/{mealId}/pantry/both")
    suspend fun mealPantries(@Path("id") planId: String, @Path("mealId") mealId: String): List<EatenPantryDto>

    /** Takes both portions of a meal of a joint plan eaten by both off the pantries, as offered: once, until given back. */
    @POST("meal-plans/{id}/meals/{mealId}/pantry-take/both")
    suspend fun takeMealPantries(@Path("id") planId: String, @Path("mealId") mealId: String)

    /** What an entry of the diary of an ingredient or a recipe takes off the pantry, and what it took, as for a meal. */
    @GET("diary/entries/{id}/pantry")
    suspend fun entryPantry(@Path("id") id: String): EatenPantryDto

    /** Takes what the entry ate off the pantry, as offered: once, until it is given back. */
    @POST("diary/entries/{id}/pantry-take")
    suspend fun takeEntryPantry(@Path("id") id: String)

    /** Gives back to the pantry what the entry took off it ("Oddaj do spiżarni"). */
    @POST("diary/entries/{id}/pantry-return")
    suspend fun returnEntryPantry(@Path("id") id: String)

    /** The size to freeze a row of the pantry in, from the profile's plans (`InventoryPortionDto`). */
    @GET("inventory/{id}/portion")
    suspend fun pantryRowPortion(@Path("id") id: String): InventoryPortionDto

    /**
     * Puts a fresh row of the pantry into the freezer, whole or split into portions, each a package of its own dated 30
     * days from the client's day; answers the pantry of the row's profile as it is then. Sent again with the same [key],
     * it is answered with the pantry as it is now, and nothing is frozen twice.
     */
    @POST("inventory/{id}/freeze")
    suspend fun freezePantryRow(
        @Header("Idempotency-Key") key: String?,
        @Path("id") id: String,
        @Body body: FreezePantryRowRequest,
    ): List<InventoryItemDto>

    // ── Ingredients ─────────────────────────────────────────────────────────

    /**
     * The catalogue's ingredients whose name holds [search], or those [ids] names (comma-separated),
     * in the language of the request.
     */
    @GET("ingredients")
    suspend fun ingredients(@Query("search") search: String? = null, @Query("ids") ids: String? = null): List<IngredientDto>

    // ── Meal plans ──────────────────────────────────────────────────────────

    /** A page of a profile's plans, as summaries; a plan with its days is [mealPlan]. */
    @GET("meal-plans")
    suspend fun mealPlans(
        @Query("profileId") profileId: String,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): MealPlanPageDto

    /** What a profile's plan of the moment comes to: the one under way, else the next, else the last. */
    @GET("meal-plans/overview")
    suspend fun planOverview(@Query("profileId") profileId: String): PlanOverviewAnswerDto

    /** The days of a profile's plans from [from] to [to], for a calendar. */
    @GET("meal-plans/calendar")
    suspend fun planCalendar(
        @Query("profileId") profileId: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): PlanCalendarDto

    @GET("meal-plans/{id}")
    suspend fun mealPlan(@Path("id") id: String): MealPlanDto

    @POST("meal-plans/generate")
    suspend fun generatePlan(@Body body: GeneratePlanRequest): MealPlanDto

    /** A recipe offered in the place of a meal, with what the swap would do; nothing is written. */
    @POST("meal-plans/swap-meal/preview")
    suspend fun offerSwap(@Body body: SwapOfferRequest): MealSwapPreviewDto

    /** Takes an offer: the meal gets the recipe, if the plan is still at the offer's revision. */
    @POST("meal-plans/swap-meal")
    suspend fun swapMeal(@Body body: ApplyMealSwapRequest): RebalanceResultDto

    /** The ingredients the catalogue's own rules name in the place of those of a planned meal. */
    @GET("meal-plans/{id}/meals/{mealId}/substitutes")
    suspend fun substitutes(@Path("id") id: String, @Path("mealId") mealId: String): List<SubstituteSuggestionDto>

    /** Takes back the last swap of a plan, on the plan as that swap left it. */
    @POST("meal-plans/swap-meal/undo")
    suspend fun undoSwap(@Body body: UndoSwapRequest): RebalanceResultDto

    /** What a substitution would do to its meal; nothing is written. */
    @POST("meal-plans/swap-ingredient/preview")
    suspend fun previewSubstitution(@Body body: SwapIngredientRequest): SwapPreviewDto

    /** Makes a plan again, or the days of it the request names. */
    @POST("meal-plans/{id}/regenerate")
    suspend fun regeneratePlan(@Path("id") id: String, @Body body: RegenerateRequest): MealPlanDto

    /** Makes one day of a plan again. */
    @POST("meal-plans/{id}/days/{dayId}/regenerate")
    suspend fun regenerateDay(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: RegenerateRequest): MealPlanDto

    /** What making a plan again, or the days of it the request names, would do. Nothing is drawn or written. */
    @POST("meal-plans/{id}/regenerate/preview")
    suspend fun previewRegeneratePlan(@Path("id") id: String, @Body body: RegenerateRequest): RerollPreviewDto

    /** What making one day of a plan again would do. Nothing is drawn or written. */
    @POST("meal-plans/{id}/days/{dayId}/regenerate/preview")
    suspend fun previewRegenerateDay(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: RegenerateRequest): RerollPreviewDto

    /** What a change of the settings of a day would do. Nothing is written. */
    @POST("meal-plans/{id}/days/{dayId}/settings/preview")
    suspend fun previewDaySettings(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: DaySettingsDto): DaySettingsPreviewDto

    /** Changes the settings of a day, on the plan at the preview's revision. */
    @PUT("meal-plans/{id}/days/{dayId}/settings")
    suspend fun applyDaySettings(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: DaySettingsDto): MealPlanDto

    /** Evens out the week of a plan a day is in, on the plan at the revision it was read at. */
    @POST("meal-plans/{id}/weeks/even")
    suspend fun evenWeek(@Path("id") id: String, @Body body: EvenWeekRequestDto): MealPlanDto

    /**
     * Takes the profile's target into a running plan from today: its days from today get targets from
     * it, the same dishes in other portions; refused with `PLAN_CHANGED` from an older revision.
     */
    @POST("meal-plans/{id}/retarget")
    suspend fun retarget(@Path("id") id: String, @Body body: RetargetRequestDto): MealPlanDto

    /**
     * Takes the profile's number of meals a day into a running plan from today ("Uzupełnij lub odejmij"): its dishes
     * stay, the times of day it moves are added or taken away; refused with `PLAN_CHANGED` from an older revision.
     */
    @POST("meal-plans/{id}/meal-count")
    suspend fun takeMealCount(@Path("id") id: String, @Body body: TakeMealCountRequest): MealPlanDto

    /** "Dodaj do spiżarni": what is left of a rest the plan freezes goes into the pantry as frozen, once. */
    @POST("meal-plans/{id}/frozen")
    suspend fun keepFrozen(@Path("id") id: String, @Body body: KeepFrozenRequest): MealPlanDto

    @POST("meal-plans/{id}/left")
    suspend fun keepLeft(@Path("id") id: String, @Body body: KeepLeftRequest): MealPlanDto

    /** Takes a meal off its day; the day is balanced again without it. [forAll], of a shared meal, off the other person's day too. */
    @DELETE("meal-plans/{id}/meals/{mealId}")
    suspend fun removeMeal(
        @Path("id") id: String,
        @Path("mealId") mealId: String,
        @Query("forAll") forAll: Boolean? = null,
    ): RebalanceResultDto

    /**
     * Where what is left of a meal of today or yesterday can go: the next day and the meals of it a leftover may
     * replace; [fromPot], where the rest of the meal's pot cooked already can go instead.
     */
    @GET("meal-plans/{id}/meals/{mealId}/leftover")
    suspend fun leftoverOffer(
        @Path("id") id: String,
        @Path("mealId") mealId: String,
        @Query("fromPot") fromPot: Boolean? = null,
    ): LeftoverOfferDto

    /** Puts what is left of a meal in as a meal of the next day, in the place of the dish at a time of day. */
    @POST("meal-plans/{id}/meals/{mealId}/leftover")
    suspend fun putLeftover(
        @Path("id") id: String,
        @Path("mealId") mealId: String,
        @Body body: PutLeftoverRequest,
    ): RebalanceResultDto

    /** Undoes a leftover not eaten: the dish it replaced and the meal it was left of come back. [forAll], of one made for both, both. */
    @DELETE("meal-plans/{id}/meals/{mealId}/leftover")
    suspend fun undoLeftover(
        @Path("id") id: String,
        @Path("mealId") mealId: String,
        @Query("forAll") forAll: Boolean? = null,
    ): RebalanceResultDto

    /**
     * Says how the dishes both people of a joint plan eat are cooked, in both plans: from today, the meals neither ate,
     * and the plan's own setting; or on one day alone.
     */
    @PATCH("meal-plans/{id}/cook-apart")
    suspend fun setCookApart(@Path("id") id: String, @Body body: SetCookApartRequest): MealPlanDto

    /** Says how a shared meal is cooked, in both plans: each portion apart, or in one pot. */
    @PATCH("meal-plans/{id}/shared-meals/{sharedMealId}")
    suspend fun setSharedMeal(
        @Path("id") id: String,
        @Path("sharedMealId") sharedMealId: String,
        @Body body: SetSharedMealRequest,
    ): MealPlanDto

    /** Takes one of the ways a day was offered. */
    @POST("meal-plans/{id}/days/{dayId}/variations/take")
    suspend fun takeDayVariation(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: TakeDayVariationRequest): MealPlanDto

    /** Marks a meal eaten or not; the day is balanced again around it. */
    @PATCH("meal-plans/{id}/meals/{mealId}/eaten")
    suspend fun setMealEaten(@Path("id") id: String, @Path("mealId") mealId: String, @Body body: SetMealEatenRequest): RebalanceResultDto

    /** "Zablokuj porcję" or "Odblokuj porcję"; taking a hold off sizes the day. */
    @PATCH("meal-plans/{id}/meals/{mealId}/hold")
    suspend fun holdPortion(@Path("id") id: String, @Path("mealId") mealId: String, @Body body: HoldPortionRequest): RebalanceResultDto

    /**
     * Adds a meal of the user's own to the day of [date]; a day the plan skipped is skipped no longer.
     * Sent again with the same [key], it is answered with the plan as it is now, without a rebalance.
     */
    @POST("meal-plans/{id}/days/{date}/custom-meal")
    suspend fun addCustomMeal(
        @Path("id") id: String,
        @Path("date") date: String,
        @Header("Idempotency-Key") key: String?,
        @Body body: AddCustomMealRequest,
    ): RebalanceResultDto

    @POST("meal-plans/{id}/rebalance")
    suspend fun rebalancePlan(@Path("id") id: String, @Body body: RebalanceRequest): RebalanceResultDto

    /** A day of a plan and its changes ("Historia dnia"). */
    @GET("meal-plans/{id}/days/{dayId}/history")
    suspend fun dayHistory(@Path("id") id: String, @Path("dayId") dayId: String): DayHistoryDto

    /** "Zostaw porcje jak są": every meal of the day a sizing could move gets the user's hold on its portion. */
    @POST("meal-plans/{id}/days/{dayId}/keep")
    suspend fun keepDay(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: KeepDayRequest): DayHistoryDto

    /** "Odblokuj porcje dnia": every hold of the day's portions off, and the day sized. */
    @POST("meal-plans/{id}/days/{dayId}/release")
    suspend fun releaseDay(@Path("id") id: String, @Path("dayId") dayId: String): RebalanceResultDto

    /** "Cofnij zmianę": the change of the event named taken back whole, the day as it found it. */
    @POST("meal-plans/{id}/days/{dayId}/undo")
    suspend fun undoChange(@Path("id") id: String, @Path("dayId") dayId: String, @Body body: UndoChangeRequest): RebalanceResultDto

    /** Deletes a plan, and its shopping lists with it. */
    @DELETE("meal-plans/{id}")
    suspend fun deletePlan(@Path("id") id: String)

    // ── Recipes ─────────────────────────────────────────────────────────────

    /**
     * The recipe library, the shared recipes and the account's own, narrowed as asked, a page at a
     * time. [ingredientIds] and [withoutAllergens] are lists parted by commas; [marked] and
     * [favoriteIngredients] are about the profile [profileId].
     */
    @GET("recipes")
    suspend fun recipes(
        @Query("search") search: String? = null,
        @Query("dietType") dietType: String? = null,
        @Query("mealType") mealType: String? = null,
        @Query("difficulty") difficulty: String? = null,
        @Query("maxCalories") maxCalories: Int? = null,
        @Query("maxPrepMinutes") maxPrepMinutes: Int? = null,
        @Query("cuisine") cuisine: String? = null,
        @Query("minProtein") minProtein: Double? = null,
        @Query("maxFat") maxFat: Double? = null,
        @Query("maxCarbs") maxCarbs: Double? = null,
        @Query("ingredientIds") ingredientIds: String? = null,
        @Query("withoutAllergens") withoutAllergens: String? = null,
        @Query("profileId") profileId: String? = null,
        @Query("marked") marked: String? = null,
        @Query("favoriteIngredients") favoriteIngredients: Boolean? = null,
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): RecipeSearchPageDto

    /** The account's own recipes, a page at a time: those a model wrote for it and those a substitution left. */
    @GET("recipes/mine")
    suspend fun myRecipes(@Query("page") page: Int? = null, @Query("pageSize") pageSize: Int? = null): RecipeSearchPageDto

    /** What a serving of a recipe being written would hold, with its allergens and diets; nothing is kept. */
    @POST("recipes/preview")
    suspend fun previewOwnRecipe(@Body body: OwnRecipePreviewRequest): OwnRecipePreviewDto

    /** Writes a recipe of the account's own by hand, in the language of the request. */
    @POST("recipes")
    suspend fun writeRecipe(@Body body: OwnRecipeRequest): RecipeDto

    /** Writes a new version of a recipe of the account's own, by hand; the answer is the new version, under an id of its own. */
    @PUT("recipes/{id}")
    suspend fun editRecipe(@Path("id") id: String, @Body body: OwnRecipeRequest): RecipeDto

    /**
     * Writes new words into a recipe of one's own made by swapping an ingredient, in the language of the
     * request: it stays the recipe the plans hold, so they read them at once. Any other recipe is refused
     * (409 `RECIPE_WORDS_ONLY_OF_A_SWAP`).
     */
    @PUT("recipes/{id}/text")
    suspend fun rewordRecipe(@Path("id") id: String, @Body body: RecipeTextRequest): RecipeDto

    /** Puts a recipe of one's own before the curators, for the library everyone shares. */
    @POST("recipes/{id}/submit")
    suspend fun submitRecipe(@Path("id") id: String)

    /** Deletes a recipe of one's own; the plans that hold it keep it. */
    @DELETE("recipes/{id}")
    suspend fun deleteRecipe(@Path("id") id: String)

    @GET("recipes/{id}")
    suspend fun recipe(@Path("id") id: String): RecipeDto

    // ── Shopping lists ──────────────────────────────────────────────────────

    @GET("shopping-lists")
    suspend fun shoppingLists(@Query("planId") planId: String): List<ShoppingListDto>

    @POST("shopping-lists/generate")
    suspend fun generateShoppingList(@Body body: GenerateShoppingListRequest): ShoppingListDto

    @GET("shopping-lists/{id}")
    suspend fun shoppingList(@Path("id") id: String): ShoppingListDto

    /** Deletes a shopping list; what was obtained for days still ahead goes into the pantry. */
    @DELETE("shopping-lists/{id}")
    suspend fun deleteShoppingList(@Path("id") id: String)

    /** Returns the full updated list, which we mirror straight into the cache. */
    @PATCH("shopping-lists/{id}/items/{itemId}")
    suspend fun updateShoppingItem(
        @Path("id") listId: String,
        @Path("itemId") itemId: String,
        @Body body: UpdateShoppingItemRequest,
    ): ShoppingListDto

    /** The account's household lists, the newest first. */
    @GET("household-lists")
    suspend fun householdLists(): List<HouseholdListDto>

    /** Makes a household list of plans of several profiles for some days; the plans' own lists of the days give way to their parts. */
    @POST("household-lists")
    suspend fun makeHouseholdList(@Body body: GenerateHouseholdListRequest): HouseholdListDto

    /** Deletes a household list and its parts in the plans' lists. */
    @DELETE("household-lists/{id}")
    suspend fun deleteHouseholdList(@Path("id") id: String)

    /** Changes a row of a household list, as a row of a plan's list is changed; the list as it then is. */
    @PATCH("household-lists/{id}/items/{itemId}")
    suspend fun updateHouseholdItem(@Path("id") id: String, @Path("itemId") itemId: String, @Body body: UpdateShoppingItemRequest): HouseholdListDto
}
