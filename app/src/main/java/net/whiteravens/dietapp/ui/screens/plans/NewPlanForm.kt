// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.DayAsk
import net.whiteravens.dietapp.domain.FavoriteSet
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.PlanAsk
import net.whiteravens.dietapp.domain.WasteLevel
import net.whiteravens.dietapp.ui.screens.profiles.OwnTargetsTyped
import java.time.LocalDate

/** What the form offers and begins with. */
object PlanChoices {
    val MEAL_COUNTS = 2..5
    const val FIRST_DURATION = 7

    /** The kinds of a day: a rest day aims at fewer calories, a training day at more, a skipped day is left empty. */
    val DAY_KINDS = listOf("normal", "rest", "training", "skip")

    /** The least and the most daily calorie target a plan may be made to, as the API takes it. */
    val CALORIE_TARGETS = 800..6000

    /**
     * The most days the form draws a day's options for. It holds no plan to a length, which is the
     * API's to say; it keeps a number typed by mistake from drawing that many days.
     */
    const val MOST_DAYS_DRAWN = 60
}

/** A field of the form, by the path the API names it by when it refuses what it holds. */
enum class PlanField(val path: String) {
    DURATION("durationDays"),
    CALORIE_TARGET("calorieTargetOverride"),
    MAX_REPEATS("maxRepeatsPerRecipe"),
}

/** A field of a day, by the name the API gives it under the day's place among the days sent (`dayOverrides.0.calorieTarget`). */
enum class DayField(val key: String) {
    CALORIE_TARGET("calorieTarget"),
    COOK_TIME("cookTimeBudgetMinutes"),
}

/** One day of the form as it is chosen; a day nobody touched follows the plan. */
data class DayDraft(
    val mealCount: Int? = null,
    val calorieTarget: String = "",
    val kind: String = "normal",
    /** The kind was chosen in the form: sent, a usual one too, so that neither the profile's week nor the diary gives the day another. */
    val kindChosen: Boolean = false,
    val cookTime: String = "",
    val useUpBy: Boolean = false,
    /** The favourite set whose recipes fill the meals of the day that it has a recipe for. */
    val setId: String? = null,
    val lockSlot: String? = null,
    val lockRecipeId: String? = null,
) {
    val skipped: Boolean get() = kind == "skip"

    /** The meal locked by hand on a day that has [meals]: none while the plan was given fewer since, and the same again once it has it back. */
    fun lockAmong(meals: List<String>): String? = lockSlot?.takeIf { it in meals }

    /** The fields that hold what is no whole number; a skipped day shows no field, and none of its fields counts. */
    fun problems(): Set<DayField> = if (skipped) emptySet() else buildSet {
        if (!calorieTarget.emptyOrWhole()) add(DayField.CALORIE_TARGET)
        if (!cookTime.emptyOrWhole()) add(DayField.COOK_TIME)
    }

    /**
     * The recipes the day is given before the plan is made: those of its favourite set for the
     * meals the day has, and the meal locked by hand, which goes before the set's recipe for the
     * same meal. A skipped day has none. [mealSlots] are the meals of a day at each number of
     * meals, as the instance says them.
     */
    fun locks(sets: List<FavoriteSet>, planMealCount: Int, mealSlots: Map<Int, List<String>>): Map<String, String> {
        if (skipped) return emptyMap()
        val meals = mealSlots[mealCount ?: planMealCount].orEmpty()
        val set = sets.find { it.id == setId }
        val locked = LinkedHashMap<String, String>()
        for (meal in meals) set?.slots?.get(meal)?.let { locked[meal] = it }
        val lock = lockAmong(meals)
        if (lock != null && lockRecipeId != null) locked[lock] = lockRecipeId
        return locked
    }
}

/**
 * A new plan's form as it is chosen: its days, what it is made for where that differs from the
 * profile (empty: as the profile has it), the preferences it applies, and each day's own options.
 * Its numbers are whole numbers; what the API takes of them is the API's to say.
 */
data class NewPlanForm(
    val startDate: LocalDate,
    val durationDays: String = PlanChoices.FIRST_DURATION.toString(),
    val mealPrepFriendly: Boolean = false,
    val dietType: String? = null,
    val mealCount: Int? = null,
    val calorieTarget: String = "",
    val respectExclusions: Boolean = true,
    val respectFavorites: Boolean = true,
    val respectInventory: Boolean = true,
    /** How much the plan does to waste less; while it does, the pantry counts whatever [respectInventory] says. */
    val wasteLevel: WasteLevel = WasteLevel.USUAL,
    val maxRepeats: String = "",
    /** The limits that may give way when no recipe is left inside them, in the order they do. */
    val mayGiveWay: List<String> = emptyList(),
    val days: Map<LocalDate, DayDraft> = emptyMap(),
    /** The kinds of the days of the profile's week, Monday first: a day nobody touched starts from its weekday's; null for a week of usual days. */
    val week: List<String>? = null,
    /** Another profile of the account the plan is made together with; such a plan is made without settings of its days. */
    val withProfileId: String? = null,
    /** Of a plan made together: the dishes both eat cooked each portion apart, unless unticked. */
    val cookApart: Boolean = true,
    /** The custom diet's targets, asked for where the plan is made to the custom diet and the profile has none. */
    val own: OwnTargetsTyped = OwnTargetsTyped(),
    /** Breakfasts without meat or fish, and sweet ones, as chosen in the form; null while each follows the profile's preference. */
    val meatless: Boolean? = null,
    val sweet: Boolean? = null,
) {
    /** The plan's days, as many as the duration says, while that is a number of days the form draws. */
    val dates: List<LocalDate>
        get() {
            val count = durationDays.trim().toIntOrNull()?.takeIf { it in 1..PlanChoices.MOST_DAYS_DRAWN } ?: return emptyList()
            return (0 until count).map { startDate.plusDays(it.toLong()) }
        }

    /** A day as the form shows it: as chosen, or where nobody touched it, the kind of its weekday in the profile's week. */
    fun day(date: LocalDate): DayDraft = days[date] ?: DayDraft(kind = week?.getOrNull(date.dayOfWeek.value - 1) ?: "normal")

    /** Cooking ahead is asked for where no dish can come back the next day: one repeat, or no two days running. */
    val cookAheadCannotPair: Boolean
        get() {
            if (!mealPrepFriendly || dates.isEmpty()) return false
            val open = dates.filterNot { day(it).skipped }
            return maxRepeats.trim().toIntOrNull() == 1 || open.zipWithNext().none { (first, next) -> first.plusDays(1) == next }
        }

    /** The fields that hold what is no whole number: the duration is needed, the others may be empty. */
    fun problems(): Set<PlanField> = buildSet {
        if (durationDays.trim().toIntOrNull() == null) add(PlanField.DURATION)
        if (!calorieTarget.emptyOrWhole()) add(PlanField.CALORIE_TARGET)
        if (!maxRepeats.emptyOrWhole()) add(PlanField.MAX_REPEATS)
    }

    /** The days of the plan whose fields hold what is no whole number. */
    fun dayProblems(): Map<LocalDate, Set<DayField>> =
        dates.associateWith { day(it).problems() }.filterValues { it.isNotEmpty() }

    /**
     * The plan as the API is asked for it, or null while a field holds no whole number. Only a day that
     * differs from the plan in something is sent. [profileMealCount] is how many meals a day the
     * plan has where the form leaves it to the profile; [sets] are the profile's favourite sets;
     * [mealSlots] the meals of a day at each number of meals, as the instance says them.
     */
    fun ask(
        profileId: String,
        profileMealCount: Int,
        sets: List<FavoriteSet>,
        mealSlots: Map<Int, List<String>>,
        /** What the breakfasts are held to, as the form holds it and the diet's catalogue allows (`UiState.breakfastsSent`). */
        breakfasts: BreakfastChoice = BreakfastChoice(),
    ): PlanAsk? {
        // The settings of days are not asked for a joint plan: what is wrong in them stands in nobody's way.
        if (problems().isNotEmpty() || (withProfileId == null && dayProblems().isNotEmpty())) return null
        val planMealCount = mealCount ?: profileMealCount
        val asked = dates.mapNotNull { date ->
            // A day nobody touched is not sent: the API gives it the date's setting in the diary, else its weekday's kind.
            val draft = days[date] ?: DayDraft()
            val day = DayAsk(
                date = date,
                mealCount = draft.mealCount.takeUnless { draft.skipped },
                skip = draft.skipped,
                calorieTarget = draft.calorieTarget.trim().toIntOrNull().takeUnless { draft.skipped },
                dayType = draft.kind.takeIf { it == "rest" || it == "training" || (draft.kindChosen && it == "normal") },
                // An empty field and a nought both leave the day's cooking time to the plan, as the web's form does.
                cookTimeMinutes = draft.cookTime.trim().toIntOrNull()?.takeIf { it > 0 && !draft.skipped },
                useUpBy = draft.useUpBy && !draft.skipped,
                locks = draft.locks(sets, planMealCount, mealSlots),
            )
            day.takeIf { it != DayAsk(date) }
        }
        return PlanAsk(
            profileId = profileId,
            startDate = startDate,
            durationDays = durationDays.trim().toInt(),
            dietType = dietType,
            mealCount = mealCount,
            calorieTarget = calorieTarget.trim().toIntOrNull(),
            mealPrepFriendly = mealPrepFriendly,
            respectExclusions = respectExclusions,
            respectFavorites = respectFavorites,
            respectInventory = respectInventory || wasteLevel.lessWaste,
            lessWaste = wasteLevel.lessWaste,
            noWaste = wasteLevel.noWaste,
            maxRepeatsPerRecipe = maxRepeats.trim().toIntOrNull(),
            allowRelaxations = mayGiveWay,
            meatlessBreakfasts = breakfasts.meatless,
            sweetBreakfasts = breakfasts.sweet,
            days = asked.takeIf { withProfileId == null }.orEmpty(),
            withProfileId = withProfileId,
            cookApart = cookApart,
        )
    }
}

/**
 * The fields of a plan the API refused, by its answer to [ask]: the plan's own, and a day's by the
 * day's place among the days [ask] sent. A path the form has no field for is in [elsewhere].
 */
data class PlanRefusals(
    val plan: Map<PlanField, FieldRefusal> = emptyMap(),
    val days: Map<LocalDate, Map<DayField, FieldRefusal>> = emptyMap(),
    val elsewhere: Set<String> = emptySet(),
) {
    /** What is left of them once the form is [now] as it was [before]: a field changed since is no longer refused. */
    fun after(before: NewPlanForm, now: NewPlanForm): PlanRefusals = copy(
        plan = plan.filterKeys { field -> before.valueOf(field) == now.valueOf(field) },
        days = days.mapValues { (date, fields) -> fields.filterKeys { field -> before.day(date).valueOf(field) == now.day(date).valueOf(field) } }
            .filterValues { it.isNotEmpty() },
    )

    companion object {
        private val DAY_PATH = Regex("""dayOverrides\.(\d+)\.(\w+)""")

        fun of(refused: Map<String, FieldRefusal>, ask: PlanAsk): PlanRefusals {
            val plan = PlanField.entries.mapNotNull { field -> refused[field.path]?.let { field to it } }.toMap()
            val days = mutableMapOf<LocalDate, MutableMap<DayField, FieldRefusal>>()
            val elsewhere = mutableSetOf<String>()
            for ((path, refusal) in refused) {
                if (PlanField.entries.any { it.path == path }) continue
                val match = DAY_PATH.matchEntire(path)
                val date = match?.groupValues?.get(1)?.toInt()?.let { ask.days.getOrNull(it)?.date }
                val field = match?.groupValues?.get(2)?.let { name -> DayField.entries.firstOrNull { it.key == name } }
                if (date != null && field != null) days.getOrPut(date) { mutableMapOf() }[field] = refusal else elsewhere += path
            }
            return PlanRefusals(plan, days, elsewhere)
        }
    }
}

private fun NewPlanForm.valueOf(field: PlanField): String = when (field) {
    PlanField.DURATION -> durationDays
    PlanField.CALORIE_TARGET -> calorieTarget
    PlanField.MAX_REPEATS -> maxRepeats
}

private fun DayDraft.valueOf(field: DayField): String = when (field) {
    DayField.CALORIE_TARGET -> calorieTarget
    DayField.COOK_TIME -> cookTime
}

/** Whether the field is empty or holds a whole number. */
private fun String.emptyOrWhole(): Boolean = isBlank() || trim().toIntOrNull() != null
