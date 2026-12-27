// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.profiles

import net.whiteravens.dietapp.domain.CalorieQuestion
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.DEFAULT_WATER_TARGET_ML
import net.whiteravens.dietapp.domain.DIARY_REMINDER_DEFAULT_HOUR
import net.whiteravens.dietapp.domain.DayKind
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.GoalAdvice
import net.whiteravens.dietapp.domain.KindLimit
import net.whiteravens.dietapp.domain.LabelLimit
import net.whiteravens.dietapp.domain.LabelLimits
import net.whiteravens.dietapp.domain.MacroGrams
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.MacroSplit
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.PACES_OF_LOSS
import net.whiteravens.dietapp.domain.PlanLimits
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.ProfileFigures
import net.whiteravens.dietapp.domain.goalAdvice
import net.whiteravens.dietapp.ui.common.Bound
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The unit a body weight is typed and shown in; the API keeps kilograms. */
enum class WeightUnit(val code: String) {
    KG("kg"),
    LB("lb"),
    ;

    /** [kg] in this unit. */
    fun shown(kg: Double): Double = if (this == LB) kg / KG_PER_LB else kg

    /** [kg] in this unit to one decimal: what a field for it starts with. */
    fun shownToOne(kg: Double): Double = (shown(kg) * 10).roundToInt() / 10.0

    /** A weight typed in this unit, in kilograms to the hundredth, as the API takes it. */
    fun toKilograms(typed: Double): Double = ((if (this == LB) typed * KG_PER_LB else typed) * 100).roundToInt() / 100.0

    /** A weight typed in this unit, with a decimal comma as well as a point, in kilograms; null for what is no number. The API says what it takes. */
    fun typedKg(typed: String): Double? =
        typed.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.let(::toKilograms)

    /** How a refusal of a weight says its bound: in this unit, to one decimal. */
    val refusalBound: Bound get() = Bound.Number(decimals = 1, unit = code, inUnit = ::shown)

    companion object {
        /** One pound in kilograms, as the pound is defined. */
        private const val KG_PER_LB = 0.45359237

        /** The countries that weigh people in pounds. */
        private val POUND_REGIONS = setOf("US", "LR", "MM")

        /** The account's unit, or where the phone is when the account names none. */
        fun of(account: String?, locale: Locale): WeightUnit = when (account) {
            "kg" -> KG
            "lb" -> LB
            else -> if (locale.country in POUND_REGIONS) LB else KG
        }
    }
}

/** What a profile's form offers to choose from, and what a new profile starts with. */
object ProfileChoices {
    val MEAL_COUNT = 2..5

    /** The least a target typed by hand may be until the API has said this body's own (`leastTypedTarget`). */
    const val LEAST_TYPED_TARGET = 1200.0

    /** The paces of loss, slowest first: none at all, then the four in kilograms a week. */
    val PACES: List<String?> = PACES_OF_LOSS
    val ACTIVITY_LEVELS = listOf("sedentary", "light", "moderate", "active", "very_active")

    /** The diets with a split of their own, and the custom one whose split the profile says. */
    val DIETS = listOf("balanced", "high_protein", "low_carb", "vegetarian", "vegan", "keto", "mediterranean", "custom")
    val REMINDER_CADENCES = listOf("off", "daily", "weekly")

    /** The split a profile that goes to the custom diet begins with: the balanced diet's. */
    val FIRST_SPLIT = MacroSplit(protein = 25, fat = 30, carbs = 45)

    /** The kinds of protein a limit can be set for, in the order the API lists them. */
    val PROTEIN_KINDS = listOf("chicken", "turkey", "beef", "pork", "fish", "seafood", "eggs", "dairy", "legumes")

    /** The limits a new profile starts with, as the API sets them: none on a kind of protein. */
    val FIRST_LIMITS = PlanLimits(
        maxConsecutiveDaysSameMeal = 2,
        maxTimesPerWeekSameMeal = 3,
        maxMealsPerDaySameKind = null,
        maxMealsPerWeekSameKind = null,
        kindLimits = emptyList(),
        inventoryBiasResetEvery = 5,
    )
}

/** A field of the form, by the path the API names it by when it refuses what it holds: [SPLIT] is the split as a whole. */
enum class ProfileField(val path: String) {
    NAME("name"),
    AGE("age"),
    HEIGHT("heightCm"),
    WEIGHT("weightKg"),
    TARGET_WEIGHT("targetWeightKg"),
    WATER_TARGET("waterTargetMl"),
    OWN_TARGET("manualCalorieTarget"),
    SPLIT("customMacroSplit"),
    SPLIT_PROTEIN("customMacroSplit.protein"),
    SPLIT_FAT("customMacroSplit.fat"),
    SPLIT_CARBS("customMacroSplit.carbs"),
    PER_KG("customProteinPerKg"),

    /** The grams a split is typed in: the form's own, which the API never sees. */
    GRAMS_PROTEIN("grams.protein"),
    GRAMS_FAT("grams.fat"),
    GRAMS_CARBS("grams.carbs"),

    /** Grams that stand as the targets: the three as a whole (the energy they come to), and each of them. */
    STANDING("macroGrams"),
    STANDING_PROTEIN("macroGrams.protein"),
    STANDING_FAT("macroGrams.fat"),
    STANDING_CARBS("macroGrams.carbs"),
    CONSECUTIVE_DAYS("preferences.maxConsecutiveDaysSameMeal"),
    TIMES_PER_WEEK("preferences.maxTimesPerWeekSameMeal"),
    KIND_PER_DAY("preferences.maxMealsPerDaySameKind"),
    KIND_PER_WEEK("preferences.maxMealsPerWeekSameKind"),
    PANTRY_COOL_DOWN("preferences.inventoryBiasResetEvery"),
    LABEL_SALT("preferences.labelLimits.saltAtMost"),
    LABEL_FIBER("preferences.labelLimits.fiberAtLeast"),
    LABEL_SATURATED_FAT("preferences.labelLimits.saturatedFatAtMost"),
    LABEL_SUGARS("preferences.labelLimits.sugarsAtMost"),
    ;

    companion object {
        /** The fields of grams that stand. */
        val STANDING_FIELDS = setOf(STANDING, STANDING_PROTEIN, STANDING_FAT, STANDING_CARBS)

        /** The fields a calorie target is worked out from, which the calorie preview is asked with. */
        val QUESTION = setOf(AGE, HEIGHT, WEIGHT, OWN_TARGET, SPLIT, SPLIT_PROTEIN, SPLIT_FAT, SPLIT_CARBS, PER_KG) + STANDING_FIELDS

        /** The fields of the custom diet's targets, whichever way they are typed in. */
        val OWN = setOf(SPLIT, SPLIT_PROTEIN, SPLIT_FAT, SPLIT_CARBS, PER_KG, GRAMS_PROTEIN, GRAMS_FAT, GRAMS_CARBS)

        /** The planner's fields, out of sight in a profile that keeps the diary alone. */
        val PLANNERS = setOf(CONSECUTIVE_DAYS, TIMES_PER_WEEK, KIND_PER_DAY, KIND_PER_WEEK, PANTRY_COOL_DOWN)
    }
}

/** The field a limit from labels is typed into. */
val LabelLimit.field: ProfileField
    get() = when (this) {
        LabelLimit.SALT_AT_MOST -> ProfileField.LABEL_SALT
        LabelLimit.FIBER_AT_LEAST -> ProfileField.LABEL_FIBER
        LabelLimit.SATURATED_FAT_AT_MOST -> ProfileField.LABEL_SATURATED_FAT
        LabelLimit.SUGARS_AT_MOST -> ProfileField.LABEL_SUGARS
    }

/**
 * A limit from labels as its field holds it: turned on or not, and the grams a day typed; [touched] once it was turned
 * or typed in this form, until then it follows the profile as it is kept (`ProfileForm.keptFrom`).
 */
data class LabelLimitTyped(val on: Boolean, val grams: String, val touched: Boolean = false) {
    /**
     * The limit turned on or off: one turned on that holds no grams yet starts at [start], where the line under the
     * limits says (`LabelLimit.startFor`); what was typed stays.
     */
    fun turned(on: Boolean, start: Double): LabelLimitTyped =
        copy(on = on, grams = if (on && grams.isBlank()) start.plain() else grams, touched = true)

    /** The grams typed in its field. */
    fun typed(grams: String): LabelLimitTyped = copy(grams = grams, touched = true)

    companion object {
        /** The limit a profile sets, or one turned off with no grams, which start where it is turned on ([turned]). */
        fun of(limit: LabelLimit, grams: Double?) = LabelLimitTyped(on = grams != null, grams = grams?.plain() ?: "")

        /** Every limit turned off, as a new profile has them. */
        val NONE: Map<LabelLimit, LabelLimitTyped> = LabelLimit.entries.associateWith { of(it, null) }
    }
}

/** How a profile's macro targets are set: as its diet splits a day (on the custom diet, its own split), or as grams that stand. */
enum class TargetsWay { DIET, GRAMS }

/** Grams that stand, as their fields hold them: whole grams a day; empty until the way is first chosen. */
data class StandingTyped(val protein: String = "", val fat: String = "", val carbs: String = "") {
    /** The grams, when each is a whole number; what the API takes of them is the API's to say. */
    fun grams(): MacroGrams? = MacroGrams(
        protein = protein.trim().toIntOrNull() ?: return null,
        fat = fat.trim().toIntOrNull() ?: return null,
        carbs = carbs.trim().toIntOrNull() ?: return null,
    )

    /** The fields that hold no whole number. */
    val notWhole: Set<ProfileField>
        get() = buildSet {
            if (protein.trim().toIntOrNull() == null) add(ProfileField.STANDING_PROTEIN)
            if (fat.trim().toIntOrNull() == null) add(ProfileField.STANDING_FAT)
            if (carbs.trim().toIntOrNull() == null) add(ProfileField.STANDING_CARBS)
        }

    val empty: Boolean get() = protein.isBlank() && fat.isBlank() && carbs.isBlank()

    companion object {
        /** The grams a profile keeps, or empty fields where it keeps none. */
        fun of(grams: MacroGrams?) = grams?.let { StandingTyped(it.protein.toString(), it.fat.toString(), it.carbs.toString()) } ?: StandingTyped()

        /** The most whole grams come to under what they were rounded from, in kcal: half a gram of each of the three. */
        private const val ROUNDED_AWAY = 9

        /**
         * What the targets come to [at] the figures as they are, in whole grams, and no less than its energy for their
         * rounding: carbohydrate takes what that took away. At the least target a body may be given, grams a few kcal
         * under it would be refused.
         */
        fun proposed(at: Nutrition): StandingTyped {
            val protein = at.protein.roundToInt()
            val fat = at.fat.roundToInt()
            val carbs = at.carbs.roundToInt()
            val short = at.calories - (protein * 4 + fat * 9 + carbs * 4)
            val taken = if (short > 0 && short < ROUNDED_AWAY) ceil(short / 4).toInt() else 0
            return StandingTyped(protein.toString(), fat.toString(), (carbs + taken).toString())
        }
    }
}

/** A part of a kind of protein's limit, by the name the API gives it under the limit's place among those sent. */
enum class KindPart(val key: String) { DAY("perDay"), WEEK("perWeek") }

/** The three shares of the custom diet's split, in per cent, as their fields hold them. */
data class SplitTyped(val protein: String, val fat: String, val carbs: String) {
    /** What the three add up to; a field still empty counts as nothing. */
    val sum: Int
        get() = listOf(protein, fat, carbs).sumOf { it.trim().toIntOrNull() ?: 0 }

    /** The split, when each share is a whole number; what the API takes of it is the API's to say. */
    fun split(): MacroSplit? = MacroSplit(
        protein = protein.trim().toIntOrNull() ?: return null,
        fat = fat.trim().toIntOrNull() ?: return null,
        carbs = carbs.trim().toIntOrNull() ?: return null,
    )

    /** The shares that hold no whole number. */
    val notWhole: Set<ProfileField>
        get() = buildSet {
            if (protein.trim().toIntOrNull() == null) add(ProfileField.SPLIT_PROTEIN)
            if (fat.trim().toIntOrNull() == null) add(ProfileField.SPLIT_FAT)
            if (carbs.trim().toIntOrNull() == null) add(ProfileField.SPLIT_CARBS)
        }

    companion object {
        fun of(split: MacroSplit) = SplitTyped(split.protein.toString(), split.fat.toString(), split.carbs.toString())
    }
}

/**
 * The limits on how often a plan repeats itself, as their fields hold them: those on a kind of
 * protein empty for none.
 */
data class LimitsTyped(
    val consecutiveDays: String,
    val timesPerWeek: String,
    val kindPerDay: String,
    val kindPerWeek: String,
    val kindLimits: List<KindLimitTyped>,
    val pantryCoolDown: String,
) {
    companion object {
        fun of(limits: PlanLimits) = LimitsTyped(
            consecutiveDays = limits.maxConsecutiveDaysSameMeal.toString(),
            timesPerWeek = limits.maxTimesPerWeekSameMeal.toString(),
            kindPerDay = limits.maxMealsPerDaySameKind?.toString().orEmpty(),
            kindPerWeek = limits.maxMealsPerWeekSameKind?.toString().orEmpty(),
            kindLimits = limits.kindLimits.map(KindLimitTyped::of),
            pantryCoolDown = limits.inventoryBiasResetEvery.toString(),
        )
    }
}

/** A kind of protein held to numbers of its own, as the fields of its row hold them: an empty one is the profile's. */
data class KindLimitTyped(val kind: String, val perDay: String = "", val perWeek: String = "") {
    /** The parts whose field holds what is no whole number. */
    val notWhole: Set<KindPart>
        get() = buildSet {
            if (!perDay.emptyOrWhole()) add(KindPart.DAY)
            if (!perWeek.emptyOrWhole()) add(KindPart.WEEK)
        }

    fun valueOf(part: KindPart): String = if (part == KindPart.DAY) perDay else perWeek

    /** The limit the row holds, or null for one with neither number, which says nothing. */
    fun limit(): KindLimit? {
        val day = perDay.trim().toIntOrNull()
        val week = perWeek.trim().toIntOrNull()
        return if (day == null && week == null) null else KindLimit(kind, day, week)
    }

    companion object {
        fun of(limit: KindLimit) = KindLimitTyped(limit.kind, limit.perDay?.toString().orEmpty(), limit.perWeek?.toString().orEmpty())
    }
}

/**
 * A profile's form as it is typed: the numbers as their fields hold them, the weights in the unit
 * of the account. It begins with nobody's figures, so that no target is worked out from numbers
 * that were only standing there.
 *
 * A kept profile's form remembers what the profile had where the form shows it rounded or not at
 * all: its weights, which a field shows to one decimal in the account's unit and gives back
 * exactly while it still shows that, so that a weight that went through pounds and back does not
 * move by a hair with every save; and its custom diet's targets, which a profile on another diet keeps for
 * when it goes back.
 *
 * Its numbers are numbers; what the API takes of them, and of the name, is the API's to say.
 */
data class ProfileForm(
    val name: String = "",
    val age: String = "",
    val sex: String? = null,
    val height: String = "",
    val weight: String = "",
    val targetWeight: String = "",
    /** The day the profile wants to weigh its target weight by, chosen in a calendar; none where it names none. */
    val targetWeightBy: LocalDate? = null,
    /** Whether the diary shows each meal's share of the day on a day no plan holds. */
    val mealShares: Boolean = false,
    val activityLevel: String = "moderate",
    val weeklyLossTarget: String? = "0.5",
    val ownTarget: String = "",
    val dietType: String = "balanced",
    val mealCount: Int = 3,
    /** The custom diet's targets, shown while the diet is the custom one and its targets are set the diet's way. */
    val own: OwnTargetsTyped = OwnTargetsTyped(),
    /** How the macro targets are set: the diet's way, or grams that stand, on any diet. */
    val targetsWay: TargetsWay = TargetsWay.DIET,
    /** Grams that stand, shown while they set the targets. */
    val standing: StandingTyped = StandingTyped(),
    /** How each macro target is judged: an aim, or a limit; aims to begin with. */
    val kinds: MacroKinds = MacroKinds(),
    /** The kind of each day of the week, Monday first ([DayKind]): usual days to begin with. */
    val week: List<String> = USUAL_WEEK,
    val allergens: Set<String> = emptySet(),
    /** Breakfasts without meat or fish, as the first profile's steps set them; a profile's own are changed with its preferences. */
    val meatless: Boolean = false,
    /** Sweet breakfasts, the same way. */
    val sweet: Boolean = false,
    val weightReminderCadence: String = "weekly",
    /** The water a day in ml as typed; a new profile starts at the API's 2 l, and an empty one has no target. */
    val waterTarget: String = DEFAULT_WATER_TARGET_ML.toString(),
    /** Whether the profile tracks water; off, its target and its reminder to drink are kept as they are, out of sight. */
    val waterTracking: Boolean = true,
    val cookingReminders: Boolean = true,
    val waterReminders: Boolean = false,
    /** The reminder to write the day down, and its hour of the evening, where the instance names it. */
    val diaryReminders: Boolean = false,
    val diaryReminderHour: Int = DIARY_REMINDER_DEFAULT_HOUR,
    /** The profile keeps the diary alone: the planner's fields are out of sight, and keep what they hold. */
    val diaryOnly: Boolean = false,
    val limits: LimitsTyped = LimitsTyped.of(ProfileChoices.FIRST_LIMITS),
    /** The limits from labels, each turned on or off. */
    val labels: Map<LabelLimit, LabelLimitTyped> = LabelLimitTyped.NONE,
    val keptWeightKg: Double? = null,
    val keptTargetWeightKg: Double? = null,
    val keptSplit: MacroSplit? = null,
    val keptPerKg: Double? = null,
    /** The target and the reminder to drink the profile had, which it keeps while water is not tracked; a new one's as it starts. */
    val keptWaterTargetMl: Int? = DEFAULT_WATER_TARGET_ML,
    val keptWaterReminders: Boolean = false,
) {
    /**
     * Whether the form shows [field] as it is set now. What is out of sight keeps what the profile has and holds nothing
     * back: there is no field to correct.
     */
    fun shows(field: ProfileField): Boolean = when (field) {
        ProfileField.WATER_TARGET -> waterTracking
        in ProfileField.STANDING_FIELDS -> targetsWay == TargetsWay.GRAMS
        in ProfileField.OWN -> targetsWay == TargetsWay.DIET && dietType == "custom" && field in own.fields
        in ProfileField.PLANNERS -> !diaryOnly
        else -> true
    }

    /** The fields shown that hold no number where one is needed, or what is no whole number; an empty one that may be empty is none. */
    fun problems(unit: WeightUnit): Set<ProfileField> = buildSet {
        addAll(questionProblems(unit))
        if (targetWeight.isNotBlank() && weightKg(targetWeight, keptTargetWeightKg, unit) == null) add(ProfileField.TARGET_WEIGHT)
        if (!waterTarget.emptyOrWhole()) add(ProfileField.WATER_TARGET)
        if (limits.consecutiveDays.trim().toIntOrNull() == null) add(ProfileField.CONSECUTIVE_DAYS)
        if (limits.timesPerWeek.trim().toIntOrNull() == null) add(ProfileField.TIMES_PER_WEEK)
        if (!limits.kindPerDay.emptyOrWhole()) add(ProfileField.KIND_PER_DAY)
        if (!limits.kindPerWeek.emptyOrWhole()) add(ProfileField.KIND_PER_WEEK)
        if (limits.pantryCoolDown.trim().toIntOrNull() == null) add(ProfileField.PANTRY_COOL_DOWN)
        LabelLimit.entries.forEach { limit -> labels.getValue(limit).let { if (it.on && it.grams.number() == null) add(limit.field) } }
    }.filterTo(mutableSetOf(), ::shows)

    /** The body's weight the form holds, in kilograms; null while it holds no number. */
    fun bodyWeightKg(unit: WeightUnit): Double? = weightKg(weight, keptWeightKg, unit)

    /** The kinds of protein whose row holds what is no whole number, with the parts that do; none while the rows are out of sight. */
    fun kindProblems(): Map<String, Set<KindPart>> =
        if (diaryOnly) emptyMap() else limits.kindLimits.associate { it.kind to it.notWhole }.filterValues { it.isNotEmpty() }

    /** Those among the fields a calorie target is worked out from that hold no number, or no whole number. */
    private fun questionProblems(unit: WeightUnit): Set<ProfileField> = buildSet {
        if (age.trim().toIntOrNull() == null) add(ProfileField.AGE)
        if (height.number() == null) add(ProfileField.HEIGHT)
        if (weightKg(weight, keptWeightKg, unit) == null) add(ProfileField.WEIGHT)
        if (!ownTarget.emptyOrWhole()) add(ProfileField.OWN_TARGET)
        when {
            targetsWay == TargetsWay.GRAMS -> addAll(standing.notWhole)
            dietType == "custom" -> addAll(own.notNumbers)
        }
    }

    /**
     * What a calorie target is worked out from, as the form holds it at this moment: null while one
     * of those fields holds no number, so that the form asks with the figures it would save, and
     * the API refuses what it does not take.
     */
    fun question(unit: WeightUnit): CalorieQuestion? {
        if (questionProblems(unit).isNotEmpty()) return null
        // Grams that stand set the targets in place of the custom diet's split, which stays as it is kept.
        val grams = targetsWay == TargetsWay.GRAMS
        return CalorieQuestion(
            age = age.trim().toInt(),
            sex = sex,
            heightCm = height.number()!!,
            weightKg = weightKg(weight, keptWeightKg, unit)!!,
            activityLevel = activityLevel,
            dietType = dietType,
            customMacroSplit = if (!grams && dietType == "custom") own.split() else null,
            weeklyLossTarget = weeklyLossTarget,
            manualCalorieTarget = ownTarget.trim().toIntOrNull(),
            customProteinPerKg = if (!grams && dietType == "custom") own.perKgValue() else null,
            macroGrams = if (grams) standing.grams() else null,
        )
    }

    /**
     * What the day of the target weight asks of the pace, as the form holds them ([goalAdvice]): [paces] the preview's,
     * [paceSets] whether the pace sets the calorie target.
     */
    fun goal(unit: WeightUnit, today: LocalDate, paces: List<CalorieTarget>?, paceSets: Boolean): GoalAdvice? = goalAdvice(
        weightKg = weightKg(weight, keptWeightKg, unit),
        targetKg = weightKg(targetWeight, keptTargetWeightKg, unit),
        by = targetWeightBy,
        today = today,
        paces = paces,
        paceSets = paceSets,
        chosen = weeklyLossTarget,
    )

    /** The figures the form holds, as a profile keeps them, or null while a field holds no number where one is needed. */
    fun figures(unit: WeightUnit): ProfileFigures? {
        val asked = question(unit) ?: return null
        if (problems(unit).isNotEmpty()) return null
        return ProfileFigures(
            name = name.trim(),
            age = asked.age,
            sex = sex,
            heightCm = asked.heightCm,
            weightKg = asked.weightKg,
            targetWeightKg = weightKg(targetWeight, keptTargetWeightKg, unit),
            activityLevel = activityLevel,
            dietType = dietType,
            weeklyLossTarget = weeklyLossTarget,
            manualCalorieTarget = asked.manualCalorieTarget,
            mealCount = mealCount,
            weightReminderCadence = weightReminderCadence,
            // While water is not tracked, the target and the reminder to drink are out of sight and stay as the profile had them.
            waterTargetMl = if (waterTracking) waterTarget.trim().toIntOrNull() else keptWaterTargetMl,
            waterTracking = waterTracking,
            cookingReminders = cookingReminders,
            waterReminders = if (waterTracking) waterReminders else keptWaterReminders,
            diaryReminders = diaryReminders,
            diaryReminderHour = diaryReminderHour,
            // The custom diet's targets as the form shows them; on another diet, and under grams that stand, the profile
            // keeps the ones it has.
            customMacroSplit = if (targetsWay == TargetsWay.DIET && dietType == "custom") asked.customMacroSplit else keptSplit,
            allergens = allergens.toList(),
            customProteinPerKg = if (targetsWay == TargetsWay.DIET && dietType == "custom") asked.customProteinPerKg else keptPerKg,
            diaryOnly = diaryOnly,
            macroGrams = asked.macroGrams,
            macroKinds = kinds.takeUnless { it.aims },
            weekKinds = weekKinds(),
        )
    }

    /**
     * The limits the form holds, or null while a field of them holds no whole number; one out of sight is then a new
     * profile's own. An exception with neither number is left out.
     */
    fun planLimits(): PlanLimits? {
        if (diaryOnly) return keepableLimits(ProfileChoices.FIRST_LIMITS)
        val typed = limits
        if (!typed.kindPerDay.emptyOrWhole() || !typed.kindPerWeek.emptyOrWhole() || typed.kindLimits.any { it.notWhole.isNotEmpty() }) return null
        return PlanLimits(
            maxConsecutiveDaysSameMeal = typed.consecutiveDays.trim().toIntOrNull() ?: return null,
            maxTimesPerWeekSameMeal = typed.timesPerWeek.trim().toIntOrNull() ?: return null,
            maxMealsPerDaySameKind = typed.kindPerDay.trim().toIntOrNull(),
            maxMealsPerWeekSameKind = typed.kindPerWeek.trim().toIntOrNull(),
            kindLimits = typed.kindLimits.mapNotNull { it.limit() },
            inventoryBiasResetEvery = typed.pantryCoolDown.trim().toIntOrNull() ?: return null,
        )
    }

    /** The limits from labels the form holds, or null while one turned on holds no number. */
    fun labelLimits(): LabelLimits? = LabelLimit.entries.fold(LabelLimits()) { held, limit ->
        val typed = labels.getValue(limit)
        if (!typed.on) held else held.with(limit, typed.grams.number() ?: return null)
    }

    /**
     * The figures of [kept] with every field of the form put in where it holds what may be kept, for a form that keeps
     * each change as it is made: what differs is what is sent. A field that holds no number where one is needed, one
     * the API refused as it is ([refused]), and custom diet's targets that are wrong at [target] kcal (`OwnFault`) stay
     * as [kept] has them; [notKept] names them.
     */
    fun keepable(kept: ProfileFigures, unit: WeightUnit, refused: Set<ProfileField> = emptySet(), target: Int? = null): ProfileFigures {
        fun <T> held(field: ProfileField, typed: T?, keptValue: T): T = if (field in refused || typed == null) keptValue else typed
        val gramsWay = targetsWay == TargetsWay.GRAMS
        val ownTyped = !gramsWay && dietType == "custom" && own.notNumbers.isEmpty() && refused.none { it in ProfileField.OWN } &&
            own.fault(target, weightKg(weight, keptWeightKg, unit)) == null
        // Grams that stand as typed, unless the API refused them as they are: then the ones the profile keeps.
        val grams = when {
            !gramsWay -> null
            refused.any { it in ProfileField.STANDING_FIELDS } -> kept.macroGrams
            else -> standing.grams() ?: kept.macroGrams
        }
        val perKg = own.perKgValue()
        // Protein per kilogram with the fat the profile has is what it keeps, whatever its split comes to at today's weight.
        val split = when {
            !ownTyped -> null
            perKg != null && perKg == kept.customProteinPerKg && own.split()?.fat == kept.customMacroSplit?.fat -> kept.customMacroSplit
            else -> own.split()
        }
        // The custom diet comes with a split, or grams that stand in for one: the one it holds, or the one the profile
        // keeps; with none of them, the diet the profile has.
        val diet = if (dietType == "custom" && split == null && kept.customMacroSplit == null && grams == null) kept.dietType else dietType
        return kept.copy(
            name = held(ProfileField.NAME, name.trim().ifEmpty { null }, kept.name),
            age = held(ProfileField.AGE, age.trim().toIntOrNull(), kept.age),
            sex = sex,
            heightCm = held(ProfileField.HEIGHT, height.number(), kept.heightCm),
            weightKg = held(ProfileField.WEIGHT, weightKg(weight, keptWeightKg, unit), kept.weightKg),
            targetWeightKg = if (targetWeight.isBlank() && ProfileField.TARGET_WEIGHT !in refused) {
                null
            } else {
                held(ProfileField.TARGET_WEIGHT, weightKg(targetWeight, keptTargetWeightKg, unit), kept.targetWeightKg)
            },
            targetWeightBy = targetWeightBy,
            mealShares = mealShares,
            activityLevel = activityLevel,
            dietType = diet,
            weeklyLossTarget = weeklyLossTarget,
            manualCalorieTarget = if (ownTarget.isBlank() && ProfileField.OWN_TARGET !in refused) {
                null
            } else {
                held(ProfileField.OWN_TARGET, ownTarget.trim().toIntOrNull(), kept.manualCalorieTarget)
            },
            mealCount = mealCount,
            weightReminderCadence = weightReminderCadence,
            waterTracking = waterTracking,
            // Out of sight while water is not tracked, the target and the reminder to drink stay as the profile has them.
            waterTargetMl = when {
                !waterTracking -> kept.waterTargetMl
                waterTarget.isBlank() && ProfileField.WATER_TARGET !in refused -> null
                else -> held(ProfileField.WATER_TARGET, waterTarget.trim().toIntOrNull(), kept.waterTargetMl)
            },
            cookingReminders = cookingReminders,
            waterReminders = if (waterTracking) waterReminders else kept.waterReminders,
            diaryReminders = diaryReminders,
            diaryReminderHour = diaryReminderHour,
            customMacroSplit = if (diet == "custom") split ?: kept.customMacroSplit else kept.customMacroSplit,
            customProteinPerKg = if (diet == "custom" && split != null) perKg else kept.customProteinPerKg,
            diaryOnly = diaryOnly,
            macroGrams = grams,
            // Aims alone are kept as none, as a profile without kinds has them.
            macroKinds = kinds.takeUnless { it.aims },
            weekKinds = weekKinds(),
        )
    }

    /** The limits of [kept] with every field of the form put in where it holds what may be kept, as [keepable] does with the figures. */
    fun keepableLimits(kept: PlanLimits, refused: Set<ProfileField> = emptySet()): PlanLimits {
        fun whole(field: ProfileField, typed: String, keptValue: Int): Int =
            if (field in refused) keptValue else typed.trim().toIntOrNull() ?: keptValue
        fun emptyOrWhole(field: ProfileField, typed: String, keptValue: Int?): Int? = when {
            field in refused -> keptValue
            typed.isBlank() -> null
            else -> typed.trim().toIntOrNull() ?: keptValue
        }
        val typed = limits
        return kept.copy(
            maxConsecutiveDaysSameMeal = whole(ProfileField.CONSECUTIVE_DAYS, typed.consecutiveDays, kept.maxConsecutiveDaysSameMeal),
            maxTimesPerWeekSameMeal = whole(ProfileField.TIMES_PER_WEEK, typed.timesPerWeek, kept.maxTimesPerWeekSameMeal),
            maxMealsPerDaySameKind = emptyOrWhole(ProfileField.KIND_PER_DAY, typed.kindPerDay, kept.maxMealsPerDaySameKind),
            maxMealsPerWeekSameKind = emptyOrWhole(ProfileField.KIND_PER_WEEK, typed.kindPerWeek, kept.maxMealsPerWeekSameKind),
            // The exceptions go together: while one of them holds what is no whole number, they stay as kept.
            kindLimits = if (typed.kindLimits.any { it.notWhole.isNotEmpty() }) kept.kindLimits else typed.kindLimits.mapNotNull { it.limit() },
            inventoryBiasResetEvery = whole(ProfileField.PANTRY_COOL_DOWN, typed.pantryCoolDown, kept.inventoryBiasResetEvery),
        )
    }

    /** The limits from labels of [kept] with every one of the form put in where it may be kept: one turned on with no number stays as kept. */
    fun keepableLabels(kept: LabelLimits, refused: Set<ProfileField> = emptySet()): LabelLimits =
        LabelLimit.entries.fold(LabelLimits()) { held, limit ->
            val typed = labels.getValue(limit)
            val grams = when {
                limit.field in refused -> kept[limit]
                !typed.on -> null
                else -> typed.grams.number() ?: kept[limit]
            }
            if (grams == null) held else held.with(limit, grams)
        }

    /**
     * The fields that hold what cannot be kept as it is: no number where one is needed, no name, custom diet's targets
     * that are wrong at [target] kcal: a split that does not add up or goes past a limit, protein held at one.
     */
    fun notKept(unit: WeightUnit, target: Int? = null): Set<ProfileField> = buildSet {
        addAll(problems(unit))
        if (name.isBlank()) add(ProfileField.NAME)
        if (dietType == "custom" && targetsWay == TargetsWay.DIET) {
            when (own.fault(target, weightKg(weight, keptWeightKg, unit))) {
                OwnFault.SUM, OwnFault.LIMITS -> add(ProfileField.SPLIT)
                OwnFault.PER_KG -> add(ProfileField.PER_KG)
                null -> Unit
            }
        }
    }

    /**
     * Whether [after] chose otherwise than this form in one of the choices a form keeps the moment it is made: a list,
     * a switch, a box, a pace, a meal count, an exception of a kind of protein added, taken away or given another kind.
     */
    fun choseOtherwise(after: ProfileForm): Boolean =
        sex != after.sex ||
            activityLevel != after.activityLevel ||
            weeklyLossTarget != after.weeklyLossTarget ||
            targetWeightBy != after.targetWeightBy ||
            mealShares != after.mealShares ||
            dietType != after.dietType ||
            own.way != after.own.way ||
            targetsWay != after.targetsWay ||
            kinds != after.kinds ||
            week != after.week ||
            mealCount != after.mealCount ||
            weightReminderCadence != after.weightReminderCadence ||
            waterTracking != after.waterTracking ||
            cookingReminders != after.cookingReminders ||
            waterReminders != after.waterReminders ||
            diaryReminders != after.diaryReminders ||
            diaryReminderHour != after.diaryReminderHour ||
            diaryOnly != after.diaryOnly ||
            labels.mapValues { it.value.on } != after.labels.mapValues { it.value.on } ||
            limits.kindLimits.map { it.kind } != after.limits.kindLimits.map { it.kind }

    /**
     * The form with what the profile keeps where the form shows it rounded or not at all, as [kept] has it after a
     * change was kept: what is typed stays as it is.
     */
    fun keptFrom(kept: ProfileDetails): ProfileForm = copy(
        keptWeightKg = kept.figures.weightKg,
        keptTargetWeightKg = kept.figures.targetWeightKg,
        keptSplit = kept.figures.customMacroSplit,
        keptPerKg = kept.figures.customProteinPerKg,
        keptWaterTargetMl = kept.figures.waterTargetMl,
        keptWaterReminders = kept.figures.waterReminders,
        // A limit not turned or typed here shows what the profile keeps: one a move into keto or low-carb switched on.
        labels = labels.mapValues { (limit, typed) ->
            if (typed.touched) typed else LabelLimitTyped.of(limit, kept.preferences.labelLimits[limit])
        },
    )

    /**
     * The targets set [now]: grams that stand begin with those typed before, or else with what the targets come to [at]
     * the figures as they are (`StandingTyped.proposed`).
     */
    fun inTargetsWay(now: TargetsWay, at: Nutrition?): ProfileForm = when {
        now == targetsWay -> this
        now == TargetsWay.GRAMS && standing.empty && at != null -> copy(targetsWay = now, standing = StandingTyped.proposed(at))
        else -> copy(targetsWay = now)
    }

    /** What the field holds as typed: the split as a whole, or a part of it, or another field. */
    fun valueOf(field: ProfileField): Any = when (field) {
        ProfileField.NAME -> name
        ProfileField.AGE -> age
        ProfileField.HEIGHT -> height
        ProfileField.WEIGHT -> weight
        ProfileField.TARGET_WEIGHT -> targetWeight
        ProfileField.WATER_TARGET -> waterTarget
        ProfileField.OWN_TARGET -> ownTarget
        ProfileField.SPLIT -> dietType to own
        ProfileField.SPLIT_PROTEIN -> own.percent.protein
        // Fat is typed in the way the targets are set in: with the other two shares, or with protein per kilogram.
        ProfileField.SPLIT_FAT -> own.way to if (own.way == OwnWay.PER_KG) own.perKgFat else own.percent.fat
        ProfileField.SPLIT_CARBS -> own.percent.carbs
        ProfileField.PER_KG -> own.perKg
        ProfileField.GRAMS_PROTEIN -> own.grams.protein
        ProfileField.GRAMS_FAT -> own.grams.fat
        ProfileField.GRAMS_CARBS -> own.grams.carbs
        ProfileField.STANDING -> standing
        ProfileField.STANDING_PROTEIN -> standing.protein
        ProfileField.STANDING_FAT -> standing.fat
        ProfileField.STANDING_CARBS -> standing.carbs
        ProfileField.CONSECUTIVE_DAYS -> limits.consecutiveDays
        ProfileField.TIMES_PER_WEEK -> limits.timesPerWeek
        ProfileField.KIND_PER_DAY -> limits.kindPerDay
        ProfileField.KIND_PER_WEEK -> limits.kindPerWeek
        ProfileField.PANTRY_COOL_DOWN -> limits.pantryCoolDown
        ProfileField.LABEL_SALT, ProfileField.LABEL_FIBER, ProfileField.LABEL_SATURATED_FAT, ProfileField.LABEL_SUGARS ->
            labels.getValue(LabelLimit.entries.first { it.field == field })
    }

    /** The week as a profile keeps it: none for a week of usual days, as a profile without one has it. */
    private fun weekKinds(): List<String>? = week.takeIf { days -> days.any { it != DayKind.NORMAL } }

    companion object {
        /** A week of usual days, Monday first. */
        val USUAL_WEEK: List<String> = List(7) { DayKind.NORMAL }

        /** The form of a kept profile, its weights in [unit] to one decimal. */
        fun of(kept: ProfileDetails, unit: WeightUnit): ProfileForm {
            val figures = kept.figures
            return ProfileForm(
                name = figures.name,
                age = figures.age.toString(),
                sex = figures.sex,
                height = figures.heightCm.plain(),
                weight = unit.shownToOne(figures.weightKg).plain(),
                targetWeight = figures.targetWeightKg?.let { unit.shownToOne(it).plain() }.orEmpty(),
                targetWeightBy = figures.targetWeightBy,
                mealShares = figures.mealShares,
                activityLevel = figures.activityLevel,
                weeklyLossTarget = figures.weeklyLossTarget,
                ownTarget = figures.manualCalorieTarget?.toString().orEmpty(),
                dietType = figures.dietType,
                mealCount = figures.mealCount,
                own = OwnTargetsTyped.of(figures.customMacroSplit, figures.customProteinPerKg),
                targetsWay = if (figures.macroGrams != null) TargetsWay.GRAMS else TargetsWay.DIET,
                standing = StandingTyped.of(figures.macroGrams),
                kinds = figures.macroKinds ?: MacroKinds(),
                week = figures.weekKinds?.takeIf { it.size == 7 } ?: USUAL_WEEK,
                allergens = figures.allergens.toSet(),
                weightReminderCadence = figures.weightReminderCadence,
                waterTarget = figures.waterTargetMl?.toString().orEmpty(),
                waterTracking = figures.waterTracking,
                cookingReminders = figures.cookingReminders,
                waterReminders = figures.waterReminders,
                diaryReminders = figures.diaryReminders,
                diaryReminderHour = figures.diaryReminderHour,
                diaryOnly = figures.diaryOnly,
                limits = LimitsTyped.of(kept.preferences.limits),
                labels = LabelLimit.entries.associateWith { LabelLimitTyped.of(it, kept.preferences.labelLimits[it]) },
                keptWeightKg = figures.weightKg,
                keptTargetWeightKg = figures.targetWeightKg,
                keptSplit = figures.customMacroSplit,
                keptPerKg = figures.customProteinPerKg,
                keptWaterTargetMl = figures.waterTargetMl,
                keptWaterReminders = figures.waterReminders,
            )
        }
    }
}

/**
 * The fields of a profile's form the API refused, by its answer: the form's own, and a kind of
 * protein's limits by the kind, from the limit's place among those the form sent. A path the form
 * has no field for is in [elsewhere].
 */
data class ProfileRefusals(
    val fields: Map<ProfileField, FieldRefusal> = emptyMap(),
    val kinds: Map<String, Map<KindPart, FieldRefusal>> = emptyMap(),
    val elsewhere: Set<String> = emptySet(),
) {
    /** These, with those among [of] as [answer] says them: an answer about some fields says nothing of the others. */
    fun with(answer: ProfileRefusals, of: Set<ProfileField>): ProfileRefusals =
        copy(fields = fields.filterKeys { it !in of } + answer.fields.filterKeys { it in of })

    /**
     * What is left of them once the form is [now] as it was [before]: a field changed since is no longer refused, nor
     * is one the form shows no more.
     */
    fun after(before: ProfileForm, now: ProfileForm): ProfileRefusals = copy(
        fields = fields.filterKeys { field -> before.valueOf(field) == now.valueOf(field) && (now.shows(field) || !before.shows(field)) },
        kinds = if (now.diaryOnly && !before.diaryOnly) {
            emptyMap()
        } else {
            kinds.mapValues { (kind, parts) ->
                val then = before.limits.kindLimits.find { it.kind == kind }
                val row = now.limits.kindLimits.find { it.kind == kind }
                parts.filterKeys { part -> then != null && row != null && then.valueOf(part) == row.valueOf(part) }
            }.filterValues { it.isNotEmpty() }
        },
    )

    val none: Boolean get() = fields.isEmpty() && kinds.isEmpty() && elsewhere.isEmpty()

    companion object {
        private val KIND_PATH = Regex("""(?:preferences\.)?kindLimits\.(\d+)\.(\w+)""")

        /** The fields [refused] names, of [form] as it was sent. */
        fun of(refused: Map<String, FieldRefusal>, form: ProfileForm): ProfileRefusals {
            val sent = form.limits.kindLimits.mapNotNull { it.limit() }
            val fields = mutableMapOf<ProfileField, FieldRefusal>()
            val kinds = mutableMapOf<String, MutableMap<KindPart, FieldRefusal>>()
            val elsewhere = mutableSetOf<String>()
            for ((path, refusal) in refused) {
                val field = ProfileField.entries.firstOrNull { it.path == path }
                if (field != null) {
                    fields[field] = refusal
                    continue
                }
                val match = KIND_PATH.matchEntire(path)
                val kind = match?.groupValues?.get(1)?.toInt()?.let { sent.getOrNull(it)?.kind }
                val part = match?.groupValues?.get(2)?.let { key -> KindPart.entries.firstOrNull { it.key == key } }
                if (kind != null && part != null) kinds.getOrPut(kind) { mutableMapOf() }[part] = refusal else elsewhere += path
            }
            return ProfileRefusals(fields, kinds, elsewhere)
        }
    }
}

/**
 * A weight typed in [unit], in kilograms; null for a field that holds no number. While the field
 * still shows what the profile had, [kept], it gives back exactly that.
 */
private fun weightKg(typed: String, kept: Double?, unit: WeightUnit): Double? {
    val number = typed.number() ?: return null
    return if (kept != null && number == unit.shownToOne(kept)) kept else unit.toKilograms(number)
}

/** A number as it is typed, with a decimal comma as well as a point. */
internal fun String.number(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** Whether the field is empty or holds a whole number. */
private fun String.emptyOrWhole(): Boolean = isBlank() || trim().toIntOrNull() != null

internal fun Double.plain(): String = if (this % 1.0 == 0.0) roundToInt().toString() else toString()
