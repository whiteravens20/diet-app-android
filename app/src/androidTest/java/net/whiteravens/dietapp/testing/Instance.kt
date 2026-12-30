// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.testing

import net.whiteravens.dietapp.BuildConfig
import net.whiteravens.dietapp.R
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** What an account signs in with, and the session its sign-up opened (its tokens and id), for asking the API about it. */
data class Account(
    val email: String,
    val password: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String,
    val sessionId: String,
)

/**
 * The diet-app instance at the app's own address, which CI starts before the screens'
 * tests. What a test needs there before it opens a screen is made through the API, as the
 * web application would make it, and what a screen did is read back the same way. Every
 * request says the day it is on the phone, as the app's own do.
 */
object Instance {
    /**
     * Gives the instance a minute to answer: it shares its machine with the emulator, and on a busy one the ten seconds
     * OkHttp gives by itself run out.
     */
    private val client = OkHttpClient().newBuilder().readTimeout(1, TimeUnit.MINUTES).build()

    /**
     * [client] with the time the app's own client gives the routes that may wait on a model
     * (`AppModule.modelClient`, two minutes). Its own, as the minified build keeps nothing of the
     * app's module for a test to call.
     */
    private val modelClient = client.newBuilder().callTimeout(2, TimeUnit.MINUTES).readTimeout(2, TimeUnit.MINUTES).build()
    private val json = "application/json".toMediaType()

    /** A new account, opened the way somebody signing up opens one. */
    fun newAccount(): Account {
        val id = UUID.randomUUID().toString().take(8)
        val email = "screens-$id@example.test"
        val password = "Screens-Test-$id-Passw0rd"
        val displayName = "Screens $id"
        val answer = call(
            "POST",
            "auth/register",
            JSONObject().put("email", email).put("password", password).put("displayName", displayName),
            expect = 201,
        )
        val tokens = answer.getJSONObject("tokens")
        return Account(email, password, displayName, tokens.getString("accessToken"), tokens.getString("refreshToken"), answer.getString("sessionId"))
    }

    /** Signs [account] in with [password] as another app would, and answers the access token of the session that opens. */
    fun signIn(account: Account, password: String = account.password): String =
        call("POST", "auth/login", JSONObject().put("email", account.email).put("password", password))
            .getJSONObject("tokens").getString("accessToken")

    /**
     * The account at [email], signed in to with [password] as another app would, with the session
     * that opens: for an account a test did not make itself.
     */
    fun signedIn(email: String, password: String): Account {
        val answer = call("POST", "auth/login", JSONObject().put("email", email).put("password", password))
        val tokens = answer.getJSONObject("tokens")
        return Account(
            email,
            password,
            answer.getJSONObject("user").optString("displayName"),
            tokens.getString("accessToken"),
            tokens.getString("refreshToken"),
            answer.getString("sessionId"),
        )
    }

    /** The open sessions of the account [token] is of, each id with its label. */
    fun sessions(token: String): Map<String, String?> {
        val open = JSONArray(send("GET", "users/me/sessions", null, token, 200, null))
        return (0 until open.length()).map { open.getJSONObject(it) }
            .associate { session -> session.getString("id") to (if (session.isNull("label")) null else session.getString("label")) }
    }

    /** Whether [account] signs in with a second step, as its sign-up's session reads it. */
    fun secondFactorOn(account: Account): Boolean =
        call("GET", "users/me/second-factor", token = account.accessToken).getBoolean("enabled")

    /** Whether [token] is still the access token of an open session. */
    fun stillSignedIn(token: String): Boolean = exchange("GET", "users/me", null, token, null).first == 200

    /**
     * Switches two-step sign-in on for [account], as the web application's settings do, with the
     * code an authenticator app would show; answers the recovery codes the API gives once.
     */
    fun switchSecondStepOn(account: Account): List<String> {
        val setup = call(
            "POST",
            "users/me/second-factor/setup",
            JSONObject().put("currentPassword", account.password),
            token = account.accessToken,
        )
        val codes = call(
            "POST",
            "users/me/second-factor",
            JSONObject().put("enrolment", setup.getString("enrolment")).put("code", totp(setup.getString("secret"))),
            token = account.accessToken,
            expect = 201,
        ).getJSONArray("recoveryCodes")
        return (0 until codes.length()).map { codes.getString(it) }
    }

    /**
     * A profile of [account] with what the web application's form asks for, a weight to work towards where
     * [targetWeightKg], a diet, a day's activity and a number of meals where they are given, and the rest left to the API.
     */
    fun newProfile(
        account: Account,
        name: String = "Me",
        targetWeightKg: Double? = null,
        weightKg: Int = 80,
        dietType: String? = null,
        activityLevel: String? = null,
        mealCount: Int? = null,
    ): String =
        call(
            "POST",
            "profiles",
            JSONObject().put("name", name).put("age", 30).put("sex", "male").put("heightCm", 180).put("weightKg", weightKg)
                .apply {
                    targetWeightKg?.let { put("targetWeightKg", it) }
                    dietType?.let { put("dietType", it) }
                    activityLevel?.let { put("activityLevel", it) }
                    mealCount?.let { put("mealCount", it) }
                },
            token = account.accessToken,
            expect = 201,
        ).getString("id")

    /** Whether the instance sends mail, as its configuration says. */
    fun mailsSent(): Boolean = call("GET", "config").getJSONObject("email").getBoolean("enabled")

    /** The profiles of [account], as the API keeps them. */
    fun profiles(account: Account): List<JSONObject> {
        val list = JSONArray(send("GET", "profiles", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it) }
    }

    /** A profile of [account], as the API keeps it. */
    fun profile(account: Account, profileId: String): JSONObject = call("GET", "profiles/$profileId", token = account.accessToken)

    /** What the figures of a profile of [account] come to, as the API works them out (`CalorieCalculation`). */
    fun profileCalories(account: Account, profileId: String): JSONObject =
        call("GET", "profiles/$profileId/calories", token = account.accessToken)

    /** The daily target of a profile of [account], in kcal, as the API works it out. */
    fun profileTarget(account: Account, profileId: String): Double =
        call("GET", "profiles/$profileId/calories", token = account.accessToken).getDouble("dailyTarget")

    /** Changes the parts of a profile [parts] names, as the profile's form keeps a change. */
    fun changeProfile(account: Account, profileId: String, parts: JSONObject) {
        call("PATCH", "profiles/$profileId", parts, token = account.accessToken)
    }

    /** Gives a profile of [account] another diet or number of meals a day, as its form keeps a change. */
    fun moveProfile(account: Account, profileId: String, dietType: String? = null, mealCount: Int? = null) =
        changeProfile(account, profileId, JSONObject().apply { dietType?.let { put("dietType", it) }; mealCount?.let { put("mealCount", it) } })

    /** Whether the API says of a plan of [account] that its profile moved away from it since: [what] `dietMoved`, `mealCountMoved`. */
    fun moved(account: Account, planId: String, what: String): Boolean =
        call("GET", "meal-plans/$planId", token = account.accessToken).optJSONObject(what) != null

    /** Whether the API says of a plan of [account] that its profile's week now gives a day from today another kind. */
    fun weekMoved(account: Account, planId: String): Boolean =
        call("GET", "meal-plans/$planId", token = account.accessToken).optBoolean("weekMoved")

    /** A day of the diary of a profile of [account], as the API answers it. */
    fun diaryDay(account: Account, profileId: String, date: LocalDate = LocalDate.now()): JSONObject =
        call("GET", "diary/day?profileId=$profileId&date=$date", token = account.accessToken)

    /** How many meals of the day [day] of a plan of [account] are marked as outside the diet its profile has now. */
    fun outsideTheDiet(account: Account, planId: String, day: Int): Int {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(day).getJSONArray("meals")
        return (0 until meals.length()).count { m ->
            val marks = meals.getJSONObject(m).getJSONArray("restrictionConflicts")
            (0 until marks.length()).any { marks.getString(it) == "diet" }
        }
    }

    /** The account's way of using a model: `none` where it has none to ask. */
    fun aiMode(account: Account): String = call("GET", "users/me", token = account.accessToken).getString("aiMode")

    /** What AI [account] has, as the API says it: its mode and the instance's allowance. */
    fun aiQuota(account: Account): JSONObject = call("GET", "ai/quota", token = account.accessToken)

    /** The AI providers [account] set up, as the API lists them, without their keys. */
    fun aiProviders(account: Account): List<JSONObject> {
        val list = JSONArray(send("GET", "ai/providers", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it) }
    }

    /** What the API answers a test of a provider's connection asked with [body], as the app asks it. */
    fun testProvider(account: Account, body: JSONObject): JSONObject =
        call("POST", "ai/test", body, token = account.accessToken, expect = 201, model = true)

    /** The unit [account] chose for weights, `kg` or `lb`, or null while it goes by where the phone is. */
    fun weightUnit(account: Account): String? =
        call("GET", "users/me", token = account.accessToken).let { if (it.isNull("weightUnit")) null else it.getString("weightUnit") }

    /** Chooses the unit [account]'s weights are shown in, as the web application's settings do. */
    fun chooseWeightUnit(account: Account, unit: String) {
        call("PATCH", "users/me", JSONObject().put("weightUnit", unit), token = account.accessToken)
    }

    /** Chooses [account]'s colour scheme, as the web application's settings do. */
    fun choosePalette(account: Account, palette: String) {
        call("PATCH", "users/me", JSONObject().put("palette", palette), token = account.accessToken)
    }

    /** Logs [kg] for a profile of [account], taken at noon of [day] (UTC). */
    fun logWeight(account: Account, profileId: String, kg: Double, day: LocalDate) {
        call(
            "POST",
            "weights",
            JSONObject().put("profileId", profileId).put("kg", kg).put("recordedAt", "${day}T12:00:00.000Z"),
            token = account.accessToken,
            expect = 201,
        )
    }

    /** The week in sum of a profile of [account], up to yesterday, as the API says it. */
    fun weekSummary(account: Account, profileId: String): JSONObject =
        call("GET", "diary/week?profileId=$profileId", token = account.accessToken)

    /** The real expenditure of a profile of [account], worked out as the dashboard asks for it. */
    fun expenditure(account: Account, profileId: String): JSONObject =
        call("GET", "diary/expenditure?profileId=$profileId", token = account.accessToken)

    /** The weights a profile of [account] logged, in kilograms, the newest first. */
    fun weights(account: Account, profileId: String): List<Double> {
        val list = JSONArray(send("GET", "weights?profileId=$profileId", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it).getDouble("kg") }
    }

    /** What a profile of [account] drank on [day], in millilitres, as the API counts it. */
    fun water(account: Account, profileId: String, day: LocalDate): Int =
        JSONObject(send("GET", "water?profileId=$profileId&day=$day", null, account.accessToken, 200, null)).getInt("ml")

    /** Marks read the newest unread notification of [account] of [type], as the web application would: its profile's name. */
    fun readElsewhere(account: Account, type: String): String {
        val list = JSONArray(send("GET", "notifications/unread", null, account.accessToken, 200, null))
        val one = (0 until list.length()).map(list::getJSONObject).first { it.getString("type") == type }
        // A POST carries a body, if an empty one.
        send("POST", "notifications/${one.getString("id")}/read", JSONObject(), account.accessToken, 204, null)
        val profiles = JSONArray(send("GET", "profiles", null, account.accessToken, 200, null))
        return (0 until profiles.length()).map(profiles::getJSONObject).first { it.getString("id") == one.getString("profileId") }.getString("name")
    }

    /** How many notifications of [account] are not read yet. */
    fun unreadNotifications(account: Account): Int =
        JSONArray(send("GET", "notifications/unread", null, account.accessToken, 200, null)).length()

    /** The day the unread reminder to drink of [account] is about, in the account's time zone; null where none is unread. */
    fun remindedToDrinkOn(account: Account): LocalDate? {
        val list = JSONArray(send("GET", "notifications/unread", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it) }
            .firstOrNull { it.getString("type") == "water_reminder" }
            ?.let { LocalDate.parse(it.getJSONObject("payload").getString("day")) }
    }

    /** The unread reminder to write the day down of [account]'s profile [name], as the API lists it; null where none is unread. */
    fun remindedOfTheDiary(account: Account, name: String): DiaryReminded? {
        val profileId = profiles(account).first { it.getString("name") == name }.getString("id")
        val list = JSONArray(send("GET", "notifications/unread", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it) }
            .firstOrNull { it.getString("type") == "diary_reminder" && it.getString("profileId") == profileId }
            ?.let { DiaryReminded(it.getString("id"), profileId, LocalDate.parse(it.getJSONObject("payload").getString("day"))) }
    }

    /** The ids of a profile's plans, as the API lists them. */
    fun planIds(account: Account, profileId: String): List<String> {
        val items = call("GET", "meal-plans?profileId=$profileId", token = account.accessToken).getJSONArray("items")
        return (0 until items.length()).map { items.getJSONObject(it).getString("id") }
    }

    /** How many times a plan has been changed. */
    fun planRevision(account: Account, planId: String): Int = call("GET", "meal-plans/$planId", token = account.accessToken).getInt("revision")

    /** What a plan was made with: its options as the API keeps them. */
    fun planOptions(account: Account, planId: String): JSONObject =
        call("GET", "meal-plans/$planId", token = account.accessToken).getJSONObject("options")

    /**
     * What a level of a plan that wastes less (`lessWaste`, `noWaste`) does on [diet], as the instance measured it,
     * in the order the form says it: the pantry with the level and without, the packs with it and without, fewer recipes.
     */
    fun wasteFigures(level: String, diet: String): List<String> {
        val effect = call("GET", "config").getJSONObject("plans").getJSONObject(level).getJSONObject(diet)
        val pantry = effect.getJSONObject("pantry")
        val packs = effect.getJSONObject("packs")
        return listOf(pantry.getInt("less"), pantry.getInt("now"), packs.getInt("less"), packs.getInt("now"), effect.getInt("fewerRecipes"))
            .map { it.toString() }
    }

    /** A plan's first day and how long the plan is: what its card in the list is titled with. */
    fun planStart(account: Account, planId: String): Pair<String, Int> {
        val plan = call("GET", "meal-plans/$planId", token = account.accessToken)
        return plan.getString("startDate") to plan.getInt("durationDays")
    }

    /** The recipe of each meal of a plan's first day, in the order the day lists them. */
    fun firstDayRecipes(account: Account, planId: String): List<String?> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken)
            .getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        return (0 until meals.length()).map { meals.getJSONObject(it).optJSONObject("recipe")?.getString("id") }
    }

    /** The title of the first meal of a plan's first day, and the names of its lines as planned. */
    fun firstMeal(account: Account, planId: String): Pair<String, List<String>> {
        val meal = call("GET", "meal-plans/$planId", token = account.accessToken)
            .getJSONArray("days").getJSONObject(0).getJSONArray("meals").getJSONObject(0)
        val lines = meal.getJSONArray("ingredients")
        return meal.getJSONObject("recipe").getString("title") to
            (0 until lines.length()).map { lines.getJSONObject(it).getString("name") }
    }

    /** The title of the meal of a plan's first day that is cooked for a later one as well. */
    fun mealToCook(account: Account, planId: String): String {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        return (0 until meals.length()).map(meals::getJSONObject).first { it.optString("cookAhead") == "cook" }.getJSONObject("recipe").getString("title")
    }

    /**
     * The meal cooked ahead on a plan's first day, as a journey reads what is sent of it: its recipe's title, servings
     * and first step, the first line of its whole cooking and the first of its recipe as written.
     */
    fun dishToSend(account: Account, planId: String): DishToSend {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        val meal = (0 until meals.length()).map(meals::getJSONObject).first { it.optString("cookAhead") == "cook" }
        val recipe = meal.getJSONObject("recipe")
        return DishToSend(
            title = recipe.getString("title"),
            servings = recipe.getInt("servings"),
            firstStep = recipe.getJSONArray("steps").getString(0),
            cookingLine = meal.getJSONObject("cooking").getJSONArray("ingredients").getJSONObject(0).getString("name"),
            recipeLine = recipe.getJSONArray("ingredients").getJSONObject(0).getString("name"),
        )
    }

    /** The recipes of a day of a plan, by its place among the days. */
    fun dayRecipes(account: Account, planId: String, day: Int): List<String?> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(day).getJSONArray("meals")
        return (0 until meals.length()).map { meals.getJSONObject(it).optJSONObject("recipe")?.getString("id") }
    }

    /** Whether the first meal of a plan's first day is marked eaten. */
    fun firstMealEaten(account: Account, planId: String): Boolean =
        !call("GET", "meal-plans/$planId", token = account.accessToken)
            .getJSONArray("days").getJSONObject(0).getJSONArray("meals").getJSONObject(0).isNull("eatenAt")

    /** A meal of a plan's first day that is the catalogue's and not eaten: its title, and the name of its first line. */
    fun uneatenMeal(account: Account, planId: String): Pair<String, String> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        val meal = (0 until meals.length()).map { meals.getJSONObject(it) }.first { it.getString("source") == "CATALOGUE" && it.isNull("eatenAt") }
        return meal.getJSONObject("recipe").getString("title") to meal.getJSONArray("ingredients").getJSONObject(0).getString("name")
    }

    /** The titles of the meals of a plan's first day whose portions the user holds ("Zablokuj porcję"). */
    fun heldMeals(account: Account, planId: String): List<String> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        return (0 until meals.length()).map { meals.getJSONObject(it) }.filter { it.optBoolean("portionHeld") }.map { it.getJSONObject("recipe").getString("title") }
    }

    /** The names of the meals of the user's own on a plan's first day. */
    fun ownMeals(account: Account, planId: String): List<String> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        return (0 until meals.length()).map { meals.getJSONObject(it) }.filter { it.getString("source") == "USER_CUSTOM" }.map { it.getString("customName") }
    }

    /** The titles of the recipes the meals of a plan's first day are of, in the day's order. */
    fun firstDayRecipes(account: Account, planId: String, language: String): List<String> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken, language = language).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        return (0 until meals.length()).map { meals.getJSONObject(it) }.filterNot { it.isNull("recipe") }.map { it.getJSONObject("recipe").getString("title") }
    }

    /** The title of a meal of a plan, as the plan answers it now: a substitution can reword it. */
    fun mealTitle(account: Account, planId: String, mealId: String): String {
        val days = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days")
        return (0 until days.length()).flatMap { d -> days.getJSONObject(d).getJSONArray("meals").let { meals -> (0 until meals.length()).map(meals::getJSONObject) } }
            .first { it.getString("id") == mealId }.getJSONObject("recipe").getString("title")
    }

    /** A meal both people of a joint plan eat, the first of the plan's first day: its id, its title, and the other person's meal and plan. */
    data class SharedMealOf(val mealId: String, val title: String, val theirMealId: String, val theirPlanId: String)

    fun sharedMeal(account: Account, planId: String): SharedMealOf {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        val meal = (0 until meals.length()).map { meals.getJSONObject(it) }.first { !it.isNull("shared") }
        val with = meal.getJSONObject("shared").getJSONObject("with")
        return SharedMealOf(meal.getString("id"), meal.getJSONObject("recipe").getString("title"), with.getString("mealId"), with.getString("planId"))
    }

    /** The meal of a plan at [slot] of its day [day]: its id and its title. */
    fun mealAt(account: Account, planId: String, day: Int, slot: String): Pair<String, String> {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(day).getJSONArray("meals")
        val meal = (0 until meals.length()).map(meals::getJSONObject).first { it.getString("mealType") == slot }
        return meal.getString("id") to meal.getJSONObject("recipe").getString("title")
    }

    /** Whether the meal of a plan at [slot] of its day [day] is a leftover, as the plan answers now. */
    fun isLeftover(account: Account, planId: String, day: Int, slot: String): Boolean {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(day).getJSONArray("meals")
        return (0 until meals.length()).map(meals::getJSONObject).any { it.getString("mealType") == slot && !it.isNull("leftover") }
    }

    /** Marks a meal of a plan as eaten, as another device of the account would. */
    fun eatElsewhere(account: Account, planId: String, mealId: String) {
        call("PATCH", "meal-plans/$planId/meals/$mealId/eaten", JSONObject().put("eaten", true), account.accessToken)
    }

    /** Whether a meal of a plan is marked eaten, as the plan answers now. */
    fun mealEaten(account: Account, planId: String, mealId: String): Boolean {
        val days = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days")
        return !(0 until days.length()).flatMap { d -> days.getJSONObject(d).getJSONArray("meals").let { meals -> (0 until meals.length()).map(meals::getJSONObject) } }
            .first { it.getString("id") == mealId }.isNull("eatenAt")
    }

    /** Whether a meal both people of a joint plan eat is cooked apart, as the plan answers now. */
    fun cooksApart(account: Account, planId: String, mealId: String): Boolean {
        val days = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days")
        return (0 until days.length()).flatMap { d -> days.getJSONObject(d).getJSONArray("meals").let { meals -> (0 until meals.length()).map(meals::getJSONObject) } }
            .first { it.getString("id") == mealId }.getJSONObject("shared").getBoolean("apart")
    }

    /** Deletes a plan, as its menu does. */
    fun deletePlan(account: Account, planId: String) {
        send("DELETE", "meal-plans/$planId", null, account.accessToken, 204, null)
    }

    /** A meal and a substitution the catalogue suggests for one of its lines: the line's name and the substitute's. */
    data class Substitutable(val mealId: String, val title: String, val line: String, val substitute: String)

    /**
     * A meal of a plan's first day that is the catalogue's and not eaten, with a substitute the catalogue
     * suggests for one of its lines that the recipe does not hold already; null where the plan has none.
     */
    fun substitutableMeal(account: Account, planId: String): Substitutable? {
        val meals = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0).getJSONArray("meals")
        for (meal in (0 until meals.length()).map(meals::getJSONObject)) {
            if (meal.getString("source") != "CATALOGUE" || !meal.isNull("eatenAt")) continue
            val lines = meal.getJSONArray("ingredients").let { all -> (0 until all.length()).map(all::getJSONObject) }
            val suggestions = JSONArray(send("GET", "meal-plans/$planId/meals/${meal.getString("id")}/substitutes", null, account.accessToken, 200, null))
            for (suggestion in (0 until suggestions.length()).map(suggestions::getJSONObject)) {
                // One the recipe has already shares its name with a line of it.
                if (lines.any { it.getString("ingredientId") == suggestion.getJSONObject("to").getString("id") }) continue
                val line = lines.firstOrNull { it.getString("ingredientId") == suggestion.getString("fromIngredientId") } ?: continue
                return Substitutable(meal.getString("id"), meal.getJSONObject("recipe").getString("title"), line.getString("name"), suggestion.getJSONObject("to").getString("name"))
            }
        }
        return null
    }

    /** The first day of a plan: how many meals it is set for, and the times of day of the meals it holds. */
    fun firstDay(account: Account, planId: String): Pair<Int, List<String>> {
        val day = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0)
        val meals = day.getJSONArray("meals")
        return day.getInt("mealCount") to (0 until meals.length()).map { meals.getJSONObject(it).getString("mealType") }
    }

    /** Whether a plan's menu leaves more than a fifth of a pack that does not keep once opened. */
    fun wastesAPack(account: Account, planId: String): Boolean {
        val open = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONObject("packs").getJSONArray("open")
        return (0 until open.length()).any { open.getJSONObject(it).getBoolean("wasted") }
    }

    /** How many swaps the API finds that would use up what a plan opens; nothing is written by asking. */
    fun useUpSwaps(account: Account, planId: String): Int =
        call("POST", "meal-plans/$planId/use-up", JSONObject(), token = account.accessToken, model = true)
            .getJSONArray("suggestions").length()

    /** A plan of [days] days for [profileId] from [start], made as the app makes one. */
    fun newPlan(account: Account, profileId: String, days: Int = 2, start: LocalDate = LocalDate.now(), cookAhead: Boolean = false): String =
        call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("startDate", start.toString()).put("durationDays", days).put("mealPrepFriendly", cookAhead),
            token = account.accessToken,
            expect = 201,
        ).getString("id")

    /** Day [day] of the plan [planId], counted from 0, skipped through its settings, as the day's window skips it. */
    fun skipDay(account: Account, planId: String, day: Int) {
        val plan = call("GET", "meal-plans/$planId", token = account.accessToken)
        val skipped = plan.getJSONArray("days").getJSONObject(day)
        call(
            "PUT",
            "meal-plans/$planId/days/${skipped.getString("id")}/settings",
            JSONObject().put("dayType", "normal").put("skip", true).put("mealCount", skipped.getInt("mealCount"))
                .put("calorieTarget", JSONObject.NULL).put("cookTimeBudgetMinutes", JSONObject.NULL).put("useUpBy", false)
                .put("revision", plan.getInt("revision")),
            token = account.accessToken,
        )
    }

    /** A plan of [days] days from today for [profileId] made together with [withProfileId], as the API makes it: its id. */
    fun planTogether(account: Account, profileId: String, withProfileId: String, days: Int = 2): String =
        call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("withProfileId", withProfileId).put("startDate", LocalDate.now().toString())
                .put("durationDays", days),
            token = account.accessToken,
            expect = 201,
        ).getString("id")

    /** A meal of a plan that takes the rest of a pack: its id, its title, the food of the pack and the meal's day. */
    data class Rest(val mealId: String, val title: String, val food: String, val date: String)

    /**
     * A plan of a week from today for [profileId] that wastes nothing, made again until one of its meals takes the rest
     * of a pack and is the first of the plan with its recipe, eight times at most: the plan's id and that meal, null
     * where no draw gave one.
     */
    fun planWithARest(account: Account, profileId: String): Pair<String, Rest?> {
        val planId = call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("startDate", LocalDate.now().toString()).put("durationDays", 7)
                .put("lessWaste", true).put("noWaste", true),
            token = account.accessToken,
            expect = 201,
        ).getString("id")
        repeat(8) {
            restIn(account, planId)?.let { return planId to it }
            call("POST", "meal-plans/$planId/regenerate", JSONObject(), token = account.accessToken, expect = 201)
        }
        return planId to restIn(account, planId)
    }

    private fun restIn(account: Account, planId: String): Rest? {
        val days = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days")
        val seen = mutableSetOf<String>()
        for (day in 0 until days.length()) {
            val date = days.getJSONObject(day).getString("date")
            val meals = days.getJSONObject(day).getJSONArray("meals")
            for (index in 0 until meals.length()) {
                val meal = meals.getJSONObject(index)
                val title = meal.optJSONObject("recipe")?.getString("title") ?: continue
                val lines = meal.getJSONArray("ingredients")
                val rest = (0 until lines.length()).map(lines::getJSONObject).firstOrNull { it.has("rest") && !it.isNull("rest") }
                if (rest != null && title !in seen) return Rest(meal.getString("id"), title, rest.getString("name"), date)
                seen += title
            }
        }
        return null
    }

    /** A rest of meat or fish a plan freezes: its food, the day it goes in, and what the plan leaves of it for the pantry. */
    data class FrozenOf(val ingredientId: String, val name: String, val date: String, val left: Int)

    /**
     * A plan of the week that ends today for [profileId] that wastes nothing, made again with its past days until it
     * freezes a rest it leaves something of for the pantry, eight times at most: the plan's id and that rest, null where
     * no draw gave one. Ending today, as the pantry is given a rest only from the day it is frozen: a plan freezes what it
     * does not eat fresh of a pack opened in its last days (measured on 2026-11-20: of 20 plans beginning today, none
     * froze one by today).
     */
    fun planThatFreezes(account: Account, profileId: String): Pair<String, FrozenOf?> {
        val planId = call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("startDate", LocalDate.now().minusDays(6).toString()).put("durationDays", 7)
                .put("lessWaste", true).put("noWaste", true),
            token = account.accessToken,
            expect = 201,
        ).getString("id")
        val frozenIn = {
            val frozen = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONObject("packs").getJSONArray("frozen")
            (0 until frozen.length()).map(frozen::getJSONObject).firstOrNull { it.getInt("left") > 0 }
                ?.let { FrozenOf(it.getString("ingredientId"), it.getString("name"), it.getString("date"), it.getInt("left")) }
        }
        repeat(8) {
            frozenIn()?.let { return planId to it }
            call("POST", "meal-plans/$planId/regenerate", JSONObject().put("includePast", true), token = account.accessToken, expect = 201)
        }
        return planId to frozenIn()
    }

    /** A meal of a plan with a topping on its plate: its id, its title and the topping's food. */
    data class Topped(val mealId: String, val title: String, val topping: String)

    /**
     * A plan of three days from today for [profileId] made together with [withProfileId], made again for both until
     * today has a topping on a plate of [profileId]'s, eight times at most: the plan's id and that meal, null where no
     * draw gave one.
     */
    fun toppedPlanTogether(account: Account, profileId: String, withProfileId: String): Pair<String, Topped?> {
        val today = LocalDate.now()
        val theirs = call(
            "POST",
            "meal-plans/generate",
            // Its shared dishes in one pot, as the journeys of a pot ask: a plan made together cooks them apart unless asked.
            JSONObject().put("profileId", withProfileId).put("withProfileId", profileId).put("startDate", today.toString())
                .put("durationDays", 3).put("cookApart", false),
            token = account.accessToken,
            expect = 201,
        )
        val planId = theirs.getJSONObject("joint").getString("planId")
        repeat(8) {
            toppedToday(account, planId)?.let { return planId to it }
            call(
                "POST",
                "meal-plans/${theirs.getString("id")}/regenerate",
                JSONObject().put("from", today.toString()).put("to", today.plusDays(2).toString()).put("includePast", true)
                    .put("forAll", true),
                token = account.accessToken,
                expect = 201,
            )
        }
        return planId to toppedToday(account, planId)
    }

    /**
     * A plan of three days from today for [profileId] alone, made again until today has a topping on a plate, eight times
     * at most: the plan's id and that meal, null where no draw gave one.
     */
    fun toppedPlan(account: Account, profileId: String): Pair<String, Topped?> {
        val today = LocalDate.now()
        val planId = call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("startDate", today.toString()).put("durationDays", 3),
            token = account.accessToken,
            expect = 201,
        ).getString("id")
        repeat(8) {
            toppedToday(account, planId)?.let { return planId to it }
            call(
                "POST",
                "meal-plans/$planId/regenerate",
                JSONObject().put("from", today.toString()).put("to", today.plusDays(2).toString()).put("includePast", true),
                token = account.accessToken,
                expect = 201,
            )
        }
        return planId to toppedToday(account, planId)
    }

    /** Leaves the ingredients of the catalogue called [english] in English out of [profileId]'s plans. */
    fun leaveOut(account: Account, profileId: String, english: List<String>) {
        val ids = english.map { ingredient(account, it, "en").first }
        call("PATCH", "profiles/$profileId/preferences", JSONObject().put("excludedIngredientIds", JSONArray(ids)), token = account.accessToken)
    }

    private fun toppedToday(account: Account, planId: String): Topped? {
        val day = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0)
        val meals = day.getJSONArray("meals")
        return (0 until meals.length()).map(meals::getJSONObject).firstOrNull { !it.isNull("topping") }?.let {
            Topped(
                it.getString("id"),
                it.getJSONObject("recipe").getString("title"),
                it.getJSONObject("topping").getJSONObject("ingredient").getString("name"),
            )
        }
    }

    /** A line of a meal on a person's own plate: its ingredient's name, how much of it, exactly, and its share of the recipe. */
    data class PlateLine(val name: String, val quantity: Double, val share: Double?)

    /** A meal of a plan on a plate of its person's own: its id, its title, its lines and the other person's. */
    data class Plated(val mealId: String, val title: String, val lines: List<PlateLine>, val theirs: List<PlateLine>)

    /**
     * A plan of three days from today for [profileId] made together with [withProfileId], made again for both until
     * today has a meal whose plate of [profileId]'s is not the recipe's, eight times at most: the plan's id and that
     * meal, null where no draw gave one.
     */
    fun platedPlanTogether(account: Account, profileId: String, withProfileId: String): Pair<String, Plated?> {
        val today = LocalDate.now()
        val theirs = call(
            "POST",
            "meal-plans/generate",
            // Its shared dishes in one pot, as the journeys of a pot ask: a plan made together cooks them apart unless asked.
            JSONObject().put("profileId", withProfileId).put("withProfileId", profileId).put("startDate", today.toString())
                .put("durationDays", 3).put("cookApart", false),
            token = account.accessToken,
            expect = 201,
        )
        val planId = theirs.getJSONObject("joint").getString("planId")
        repeat(8) {
            platedToday(account, planId)?.let { return planId to it }
            call(
                "POST",
                "meal-plans/${theirs.getString("id")}/regenerate",
                JSONObject().put("from", today.toString()).put("to", today.plusDays(2).toString()).put("includePast", true)
                    .put("forAll", true),
                token = account.accessToken,
                expect = 201,
            )
        }
        return planId to platedToday(account, planId)
    }

    private fun platedToday(account: Account, planId: String): Plated? {
        val day = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days").getJSONObject(0)
        val meals = day.getJSONArray("meals")
        val linesOf = { lines: org.json.JSONArray ->
            (0 until lines.length()).map(lines::getJSONObject).map {
                PlateLine(it.getString("name"), it.getDouble("quantity"), if (it.has("share")) it.getDouble("share") else null)
            }
        }
        return (0 until meals.length()).map(meals::getJSONObject).firstNotNullOfOrNull { meal ->
            val lines = linesOf(meal.getJSONArray("ingredients"))
            if (meal.isNull("shared") || lines.none { it.share != null }) return@firstNotNullOfOrNull null
            Plated(
                meal.getString("id"),
                meal.getJSONObject("recipe").getString("title"),
                lines,
                linesOf(meal.getJSONObject("shared").getJSONObject("with").getJSONArray("ingredients")),
            )
        }
    }

    /** Marks a meal of a plan eaten for its plan alone, as its box does. */
    fun markEaten(account: Account, planId: String, mealId: String) {
        call("PATCH", "meal-plans/$planId/meals/$mealId/eaten", JSONObject().put("eaten", true).put("forAll", false), token = account.accessToken)
    }

    /** What a recipe is, as the API answers it: its taste, its form and its starch base. */
    fun recipeTraits(account: Account, recipeId: String): Triple<String, String, String> =
        call("GET", "recipes/$recipeId", token = account.accessToken).getJSONObject("traits")
            .let { Triple(it.getString("taste"), it.getString("form"), it.getString("starchBase")) }

    /** The first week of a plan as the plan reads: its target, its average and whether it stands off the target. */
    fun firstWeek(account: Account, planId: String): JSONObject =
        call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("weeks").getJSONObject(0)

    /** The profile's target and the plan's, where the profile's moved by 100 kcal or more since [planId] was made; null otherwise. */
    fun targetMoved(account: Account, planId: String): Pair<Int, Int>? =
        call("GET", "meal-plans/$planId", token = account.accessToken).optJSONObject("targetMoved")
            ?.let { it.getInt("profileTarget") to it.getInt("planTarget") }

    /** A shopping list of the days of [planId] from [from] to [to], made as the app makes one. */
    fun newShoppingList(account: Account, planId: String, from: LocalDate, to: LocalDate): String =
        call(
            "POST",
            "shopping-lists/generate",
            JSONObject().put("planId", planId).put("fromDate", from.toString()).put("toDate", to.toString()),
            token = account.accessToken,
            expect = 201,
        ).getString("id")

    /** The daily calorie target the API computes for [profileId], in whole kilocalories. */
    fun dailyTarget(account: Account, profileId: String): Int =
        call("GET", "profiles/$profileId/calories", token = account.accessToken).getDouble("dailyTarget").roundToInt()

    /** The first recipe of the catalogue in [language]: its title, and the name of its first ingredient. */
    fun aRecipe(account: Account, language: String): Pair<String, String> {
        val first = call("GET", "recipes?page=1", token = account.accessToken, language = language)
            .getJSONArray("items").getJSONObject(0)
        val recipe = call("GET", "recipes/${first.getString("id")}", token = account.accessToken, language = language)
        return recipe.getString("title") to recipe.getJSONArray("ingredients").getJSONObject(0).getString("name")
    }

    /** The first [count] recipes of the catalogue in [language], of those the word [found] finds where it is given: their ids and titles. */
    fun recipes(account: Account, count: Int, language: String, found: String? = null): List<Pair<String, String>> {
        val search = found?.let { "&search=$it" }.orEmpty()
        val items = call("GET", "recipes?page=1$search", token = account.accessToken, language = language).getJSONArray("items")
        return (0 until minOf(count, items.length())).map { items.getJSONObject(it).let { recipe -> recipe.getString("id") to recipe.getString("title") } }
    }

    /** The meals of the day a recipe of the catalogue is for, as the API names them. */
    fun recipeMeals(account: Account, recipeId: String): List<String> {
        val meals = call("GET", "recipes/$recipeId", token = account.accessToken).getJSONArray("mealTypes")
        return (0 until meals.length()).map(meals::getString)
    }

    /** The first recipe of the catalogue for [mealType], in [language]: its id and title. */
    fun aRecipeFor(account: Account, mealType: String, language: String): Pair<String, String> {
        val first = call("GET", "recipes?page=1&mealType=$mealType", token = account.accessToken, language = language).getJSONArray("items").getJSONObject(0)
        return first.getString("id") to first.getString("title")
    }

    /** A favourite set of [profileId] called [label], with the recipe [slots] names for each meal, as the web application keeps one. */
    fun newFavoriteSet(account: Account, profileId: String, label: String, slots: Map<String, String>): String =
        call(
            "POST",
            "favorite-sets",
            JSONObject().put("profileId", profileId).put("label", label).put("slots", JSONObject(slots)),
            token = account.accessToken,
            expect = 201,
        ).getString("id")

    /** The recipe each day of a plan has for [mealType], in the order of the days; null for a day without one. */
    fun recipesFor(account: Account, planId: String, mealType: String): List<String?> {
        val days = call("GET", "meal-plans/$planId", token = account.accessToken).getJSONArray("days")
        return (0 until days.length()).map { d ->
            val meals = days.getJSONObject(d).getJSONArray("meals")
            (0 until meals.length()).map(meals::getJSONObject).firstOrNull { it.getString("mealType") == mealType }?.optJSONObject("recipe")?.getString("id")
        }
    }

    /** The account's own recipes: each one's id and how many servings it makes. */
    fun ownRecipes(account: Account): List<Pair<String, Int>> {
        val items = call("GET", "recipes/mine", token = account.accessToken).getJSONArray("items")
        return (0 until items.length()).map(items::getJSONObject).map { it.getString("id") to it.getInt("servings") }
    }

    /** The ingredients of a recipe's lines, in the order the recipe lists them. */
    fun recipeIngredients(account: Account, recipeId: String): List<String> {
        val lines = call("GET", "recipes/$recipeId", token = account.accessToken).getJSONArray("ingredients")
        return (0 until lines.length()).map { lines.getJSONObject(it).getString("ingredientId") }
    }

    /** The ingredients a profile's preferences hold in the list called [list] (`favoriteIngredientIds`, `excludedIngredientIds`, …). */
    fun preferredIngredients(account: Account, profileId: String, list: String): List<String> {
        val ids = profile(account, profileId).getJSONObject("preferences").getJSONArray(list)
        return (0 until ids.length()).map(ids::getString)
    }

    /** Marks [recipeId] for [profileId] as [sentiment], under [tags], as the web application marks one. */
    fun mark(account: Account, profileId: String, recipeId: String, sentiment: String, tags: List<String> = emptyList()) {
        call(
            "POST",
            "favorites",
            JSONObject().put("profileId", profileId).put("recipeId", recipeId).put("sentiment", sentiment).put("tags", JSONArray(tags)),
            token = account.accessToken,
            expect = 201,
        )
    }

    /** The recipes [profileId] marked, by the recipe's id: how each is marked, and its tags. */
    fun marks(account: Account, profileId: String): Map<String, Pair<String, List<String>>> {
        val list = JSONArray(send("GET", "favorites?profileId=$profileId", null, account.accessToken, 200, null))
        return (0 until list.length()).map { list.getJSONObject(it) }.associate { mark ->
            val tags = mark.getJSONArray("tags")
            mark.getJSONObject("recipe").getString("id") to (mark.getString("sentiment") to (0 until tags.length()).map(tags::getString))
        }
    }

    /** The ingredient of the catalogue called [english] in English: its id, and its name in [language]. */
    fun ingredient(account: Account, english: String, language: String): Pair<String, String> {
        val found = JSONArray(send("GET", "ingredients?search=${URLEncoder.encode(english, "UTF-8")}", null, account.accessToken, 200, "en"))
        val id = (0 until found.length()).map(found::getJSONObject).first { it.getString("name") == english }.getString("id")
        return id to JSONArray(send("GET", "ingredients?ids=$id", null, account.accessToken, 200, language)).getJSONObject(0).getString("name")
    }

    /** Puts [quantity] of an ingredient, in [unit], into a profile's pantry, best before [bestBefore], as the web application's form puts it in. */
    fun stock(account: Account, profileId: String, ingredientId: String, quantity: Double, unit: String, bestBefore: LocalDate) {
        call(
            "POST",
            "inventory",
            JSONObject().put("profileId", profileId).put("ingredientId", ingredientId).put("quantity", quantity).put("unit", unit)
                .put("bestBefore", bestBefore.toString()),
            token = account.accessToken,
            expect = 201,
        )
    }

    /** Puts [quantity] of an ingredient, in [unit], into a profile's freezer in [portions] packages, as the web application's form puts it in with its box ticked. */
    fun stockFrozen(account: Account, profileId: String, ingredientId: String, quantity: Double, unit: String, portions: Int) {
        call(
            "POST",
            "inventory",
            JSONObject().put("profileId", profileId).put("ingredientId", ingredientId).put("quantity", quantity).put("unit", unit)
                .put("frozen", true).put("portions", portions),
            token = account.accessToken,
            expect = 201,
        )
    }

    /** Writes [entry] (its kind and what it is of) at [mealType] of the day [date] of a profile's diary, as the web application's window writes it. */
    fun writeEntry(account: Account, profileId: String, entry: JSONObject, date: LocalDate, mealType: String) {
        call(
            "POST",
            "diary/entries",
            entry.put("profileId", profileId).put("date", date.toString()).put("mealType", mealType),
            token = account.accessToken,
            expect = 201,
        )
    }

    /** Writes a meal of one's own of [calories] for the day [date] of a profile's diary, as the web application's window writes it. */
    fun writeInTheDiary(account: Account, profileId: String, name: String, calories: Int, date: LocalDate = LocalDate.now()) {
        call(
            "POST",
            "diary/entries",
            JSONObject().put("profileId", profileId).put("date", date.toString()).put("mealType", "dinner").put("kind", "meal")
                .put("name", name).put("nutrition", JSONObject().put("calories", calories)),
            token = account.accessToken,
            expect = 201,
        )
    }

    /**
     * Today of [planId] over its target as the user chose it: a meal of one's own of [calories] written in today's
     * diary sizes the day, and that sizing taken back (its "before" portions put back, and held) leaves the day over.
     * Answers how many meals the sizing had moved.
     */
    fun todayOverAsChosen(account: Account, profileId: String, planId: String, calories: Int = 900): Int {
        val written = call(
            "POST",
            "diary/entries",
            JSONObject().put("profileId", profileId).put("date", LocalDate.now().toString()).put("mealType", "snack").put("kind", "meal")
                .put("name", "A doughnut").put("nutrition", JSONObject().put("calories", calories)),
            token = account.accessToken,
            expect = 201,
        )
        val changes = written.optJSONObject("planChange")?.optJSONObject("rebalance")?.optJSONArray("changes") ?: return 0
        if (changes.length() == 0) return 0
        val restore = JSONArray()
        for (at in 0 until changes.length()) {
            val change = changes.getJSONObject(at)
            restore.put(JSONObject().put("mealId", change.getString("mealId")).put("scale", change.getDouble("before")))
        }
        call("POST", "meal-plans/$planId/rebalance", JSONObject().put("scope", "day").put("restore", restore), token = account.accessToken, expect = 201)
        return changes.length()
    }

    /** What is written for the day [date] of a profile's diary, in the order it was written. */
    fun diaryEntries(account: Account, profileId: String, date: LocalDate = LocalDate.now()): List<String> {
        val entries = call("GET", "diary/day?profileId=$profileId&date=$date", token = account.accessToken).getJSONArray("entries")
        return (0 until entries.length()).map { entries.getJSONObject(it).getString("name") }
    }

    /** The entries of a profile's day as the API keeps them: each name with its energy, protein and the macronutrients estimated. */
    fun diaryFigures(account: Account, profileId: String, date: LocalDate = LocalDate.now()): List<Triple<String, Pair<Int, Int>, List<String>>> {
        val entries = call("GET", "diary/day?profileId=$profileId&date=$date", token = account.accessToken).getJSONArray("entries")
        return (0 until entries.length()).map { at ->
            val entry = entries.getJSONObject(at)
            val nutrition = entry.getJSONObject("nutrition")
            val estimated = entry.optJSONArray("estimatedMacros")
            Triple(
                entry.getString("name"),
                nutrition.getDouble("calories").toInt() to nutrition.getDouble("protein").toInt(),
                (0 until (estimated?.length() ?: 0)).map { estimated!!.getString(it) },
            )
        }
    }

    /** The packages of a profile's freezer, by their ingredient: each one's quantity in its row's unit, and its day or null. */
    fun frozenPackages(account: Account, profileId: String): Map<String, List<Pair<Double, String?>>> {
        val rows = JSONArray(send("GET", "inventory?profileId=$profileId", null, account.accessToken, 200, null))
        return (0 until rows.length()).map(rows::getJSONObject).filter { it.optBoolean("frozen") }.groupBy(
            { row -> row.getJSONObject("ingredient").getString("id") },
            { row -> row.getDouble("quantity") to if (row.isNull("bestBefore")) null else row.getString("bestBefore") },
        )
    }

    /** A profile's pantry, by the ingredient of each row: its quantity in the row's unit, the unit, and its day or null. */
    fun pantry(account: Account, profileId: String): Map<String, Triple<Double, String, String?>> {
        val rows = JSONArray(send("GET", "inventory?profileId=$profileId", null, account.accessToken, 200, null))
        return (0 until rows.length()).map(rows::getJSONObject).associate { row ->
            row.getJSONObject("ingredient").getString("id") to
                Triple(row.getDouble("quantity"), row.getString("unit"), if (row.isNull("bestBefore")) null else row.getString("bestBefore"))
        }
    }

    /** The ids of the shopping lists of [planId], the newest first. */
    fun shoppingListIds(account: Account, planId: String): List<String> {
        val lists = JSONArray(send("GET", "shopping-lists?planId=$planId", null, account.accessToken, 200, null))
        return (0 until lists.length()).map { lists.getJSONObject(it).getString("id") }
    }

    /** How many things the API finds that the shopping list [listId] could do without; nothing is written by asking. */
    fun listProposals(account: Account, listId: String): Int =
        call("POST", "shopping-lists/$listId/proposals", JSONObject(), token = account.accessToken, model = true)
            .getJSONArray("proposals").length()

    /** What is at home of the row called [name] on the newest shopping list of [planId] in [language]. */
    fun shoppingRowAtHome(account: Account, planId: String, name: String, language: String): Double {
        val lists = JSONArray(send("GET", "shopping-lists?planId=$planId", null, account.accessToken, 200, language))
        val groups = lists.getJSONObject(0).getJSONArray("groups")
        return (0 until groups.length()).flatMap { g -> groups.getJSONObject(g).getJSONArray("items").let { items -> (0 until items.length()).map(items::getJSONObject) } }
            .first { it.getString("name") == name }.getDouble("alreadyHaveQuantity")
    }

    /** The rows of the account's newest household list, by name, ticked or not; empty where it has none. */
    fun householdRows(account: Account, language: String): Map<String, Boolean> {
        val lists = JSONArray(send("GET", "household-lists", null, account.accessToken, 200, language))
        if (lists.length() == 0) return emptyMap()
        val groups = lists.getJSONObject(0).getJSONArray("groups")
        return (0 until groups.length()).flatMap { g ->
            val items = groups.getJSONObject(g).getJSONArray("items")
            (0 until items.length()).map { items.getJSONObject(it).let { item -> item.getString("name") to item.getBoolean("checked") } }
        }.toMap()
    }

    /**
     * A plan of a week from today for [profileId] whose lunch is a dish of chicken from the catalogue on its first two
     * days and its last two, and a shopping list of the week: the plan's id. Chicken keeps two days, so the
     * weekend's packs are bought later.
     */
    fun planWithChickenAtBothEnds(account: Account, profileId: String): String {
        val today = LocalDate.now()
        val found = call("GET", "recipes?search=chicken&mealType=lunch&dietType=balanced&pageSize=20", token = account.accessToken)
            .getJSONArray("items")
        val chicken = (0 until found.length()).map(found::getJSONObject).first().getString("id")
        val days = JSONArray()
        for (day in listOf(0L, 1L, 5L, 6L)) {
            val lunch = JSONObject().put("mealType", "lunch").put("recipeId", chicken)
            days.put(JSONObject().put("date", today.plusDays(day).toString()).put("lockedSlots", JSONArray().put(lunch)))
        }
        val planId = call(
            "POST",
            "meal-plans/generate",
            JSONObject().put("profileId", profileId).put("startDate", today.toString()).put("durationDays", 7).put("mealCount", 3)
                .put("dayOverrides", days),
            token = account.accessToken,
            expect = 201,
        ).getString("id")
        newShoppingList(account, planId, today, today.plusDays(6))
        return planId
    }

    /** The packs of a row that are bought later: how many, from which day, and whether the row has no others. */
    class Later(val packs: Int, val from: String, val all: Boolean)

    /** Of the rows of a plan's list that say to buy packs of theirs later, what each says of the first such day. */
    fun buyLater(account: Account, planId: String, language: String): Map<String, Later> {
        val lists = JSONArray(send("GET", "shopping-lists?planId=$planId", null, account.accessToken, 200, language))
        val groups = lists.getJSONObject(0).getJSONArray("groups")
        return (0 until groups.length()).flatMap { g ->
            val items = groups.getJSONObject(g).getJSONArray("items")
            (0 until items.length()).map(items::getJSONObject).mapNotNull { item ->
                val later = item.optJSONArray("buyLater")?.takeIf { it.length() > 0 }?.getJSONObject(0) ?: return@mapNotNull null
                val packs = later.getInt("packs")
                item.getString("name") to Later(packs, later.getString("from"), all = item.optJSONObject("packs")?.optInt("count") == packs)
            }
        }.toMap()
    }

    /** The rows of the shopping list of [planId] in [language], by name, and whether each is ticked. */
    fun shoppingRows(account: Account, planId: String, language: String): Map<String, Boolean> {
        val lists = JSONArray(send("GET", "shopping-lists?planId=$planId", null, account.accessToken, 200, language))
        val groups = lists.getJSONObject(0).getJSONArray("groups")
        return (0 until groups.length()).flatMap { g ->
            val items = groups.getJSONObject(g).getJSONArray("items")
            (0 until items.length()).map { items.getJSONObject(it).let { item -> item.getString("name") to item.getBoolean("checked") } }
        }.toMap()
    }

    private fun call(
        method: String,
        path: String,
        body: JSONObject? = null,
        token: String? = null,
        expect: Int = 200,
        language: String? = null,
        model: Boolean = false,
    ): JSONObject = JSONObject(send(method, path, body, token, expect, language, model))

    /**
     * Asks the instance, and waits as a person would where it says to: every test signs up from the
     * same address, which the instance lets open ten accounts a minute, and a quick run of tests
     * opens more. A refusal for that is asked again after the wait it names, a few times.
     */
    private fun send(
        method: String,
        path: String,
        body: JSONObject?,
        token: String?,
        expect: Int,
        language: String?,
        model: Boolean = false,
    ): String {
        val (code, text) = exchange(method, path, body, token, language, waitWhenHeldUp = expect != 429, model = model)
        check(code == expect) { "$method $path answered $code: $text" }
        return text
    }

    /**
     * The status and the body of an answer, a hold-up waited out unless [waitWhenHeldUp] is false;
     * on [modelClient] where [model] says the route may wait on a model.
     */
    private fun exchange(
        method: String,
        path: String,
        body: JSONObject?,
        token: String?,
        language: String?,
        waitWhenHeldUp: Boolean = true,
        model: Boolean = false,
    ): Pair<Int, String> {
        val request = Request.Builder()
            .url(BuildConfig.API_BASE_URL + path)
            .method(method, body?.toString()?.toRequestBody(json))
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            // In the language the app asks in: the journeys read what the screens show of it.
            .header("Accept-Language", language ?: text(R.string.api_language))
            .header("X-Client-Date", LocalDate.now().toString())
            .build()
        repeat(HELD_UP_TRIES) {
            answerTo(request, if (model) modelClient else client).use { response ->
                val text = response.body.string()
                if (response.code == 429 && waitWhenHeldUp) {
                    Thread.sleep(1_000L * (response.header("Retry-After")?.toLongOrNull() ?: 10L).coerceIn(1L, 90L))
                    return@repeat
                }
                return response.code to text
            }
        }
        error("$method $path was held up $HELD_UP_TRIES times")
    }

    /** How many times a request the instance holds up is asked. */
    private const val HELD_UP_TRIES = 4

    /**
     * What the instance answers to [request]. An emulator now and then makes no connection in the ten seconds one may
     * take: nothing of the request has left by then, so it is made again.
     */
    private fun answerTo(request: Request, client: OkHttpClient): Response {
        repeat(CONNECTION_TRIES - 1) {
            try {
                return client.newCall(request).execute()
            } catch (e: IOException) {
                if (e.message?.startsWith("failed to connect", ignoreCase = true) != true) throw e
            }
        }
        return client.newCall(request).execute()
    }

    /** How many times a request that finds no connection is made. */
    private const val CONNECTION_TRIES = 3
}

/** What a journey reads of a dish cooked ahead to check what is sent of it: see [Instance.dishToSend]. */
data class DishToSend(val title: String, val servings: Int, val firstStep: String, val cookingLine: String, val recipeLine: String)

/** A reminder to write the day down: its [id], the profile it is for, and the [day] it is about. */
data class DiaryReminded(val id: String, val profileId: String, val day: LocalDate)
