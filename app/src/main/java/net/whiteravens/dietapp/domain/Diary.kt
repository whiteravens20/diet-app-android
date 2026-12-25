// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

import java.time.LocalDate
import java.time.LocalTime

/** The first and the last day a request may name, as the API has them. */
val FIRST_DIARY_DAY: LocalDate = LocalDate.of(2000, 1, 1)
val LAST_DIARY_DAY: LocalDate = LocalDate.of(2100, 12, 31)

/** The most entries a day of a profile's diary holds, as the API has it. */
const val MOST_DIARY_ENTRIES = 40

/** How many days back a day of the diary still takes a new entry, as the API has it. */
const val DIARY_DAYS_BACK = 366L

/** The hours of the evening a profile may be reminded at to write its day down, by its account's time zone, as the API takes them. */
val DIARY_REMINDER_HOURS = (18..23).toList()

/** The hour of that reminder where none was chosen, as the API gives it. */
const val DIARY_REMINDER_DEFAULT_HOUR = 20

/**
 * What the API takes of an entry, so that one written without a network is not refused only once it
 * is sent. A unit test holds them to the contract, but for the most pieces, which it does not name.
 */
object DiaryLimits {
    const val name = 120
    const val leastServings = 0.25
    const val mostServings = 20.0
    const val mostWeighed = 5000.0
    const val mostPieces = 50.0
    const val calories = 5000.0
    const val protein = 500.0
    const val fat = 500.0
    const val carbs = 1000.0
}

/**
 * The meal something eaten at [time] goes under, as the window that adds it opens: by the phone's
 * clock, and changed there where it is another.
 */
fun mealAt(time: LocalTime): String = when {
    time.hour < 10 -> "breakfast"
    time.hour < 12 -> "second_breakfast"
    time.hour < 15 -> "lunch"
    time.hour < 18 -> "snack"
    else -> "dinner"
}

/**
 * A day of a profile's diary: what it aims at ([target], that of the plan's day where [targetFromPlan],
 * else the profile's own), the plan that holds it, what was written for it, and what was eaten, the
 * plan's meals marked as eaten and every entry, as the server worked it out.
 */
data class DiaryDay(
    val profileId: String,
    /** ISO date (yyyy-MM-dd). */
    val date: String,
    val target: Nutrition,
    val targetFromPlan: Boolean,
    val plan: DiaryDayPlan?,
    val entries: List<DiaryEntry>,
    val eaten: Nutrition,
    /** A figure of [eaten] is estimated. */
    val estimated: Boolean,
    /** Epoch millis of the copy this came from; null when fresh off the network. */
    val syncedAt: Long? = null,
    /** Fibre, sugars, salt and saturated fat of what was eaten; none from an instance that does not give them. */
    val eatenLabel: LabelTotals? = null,
    /** The alcohol of what was eaten, a part of [eaten]'s energy; null on a day nothing holds any, and from an older instance. */
    val eatenAlcohol: EatenAlcohol? = null,
    /** The limits of the profile the day crosses. */
    val labelNotes: List<LabelLimitNote> = emptyList(),
    /** What was eaten on the day from the profile's other plans, counted in [eaten]. */
    val otherPlans: List<EatenElsewhere> = emptyList(),
    /** The carbohydrate of [eaten] as the day's diet counts it. Less its fibre on keto and low-carb, as the diet counts it against its band; null on any other diet, or from an instance that does not say. */
    val eatenCountedCarbs: Double? = null,
    /** How the day's macros are judged: the kinds of the profile in force on the day; null for aims alone. */
    val kinds: MacroKinds? = null,
    /** The kind of the day's weekday in the profile's week ([DayKind]); null where a plan holds the day. */
    val weekKind: String? = null,
    /** The day's own setting ("Ustawienia dnia"); null where it has none, and where a plan holds the day. */
    val setting: DaySetting? = null,
    /** The meals of the profile a day no plan holds shows, each with its share of the day's target where it shows them; null on a plan's day. */
    val meals: List<DayMeal>? = null,
)

/** A meal of the profile a day shows, and its share of the day's target in kcal where the profile shows the shares. */
data class DayMeal(val mealType: String, val target: Int?)

/** The grams of alcohol a day's entries hold, and the energy in them. */
data class EatenAlcohol(val grams: Double, val calories: Double)

/** A day's own kind ([DayKind]) or calorie target, one of the two. */
data class DaySetting(val dayType: String? = null, val calorieTarget: Int? = null)

/** The plan that holds a day: its meals of the day, and where the day stands with the diary counted as eaten. */
data class DiaryDayPlan(
    val id: String,
    val skipped: Boolean,
    val meals: List<DiaryPlanMeal>,
    val calorieDelta: Double,
    /** `over` | `under` when the day is outside a tenth either side of its target; null inside it. */
    val offTarget: String?,
    /** Sizing the day again would give a meal another portion, as the server works it out. */
    val resizes: Boolean = true,
    /** The plan's day, whose history the diary opens; null from a server older than it. */
    val dayId: String? = null,
)

/** A meal of the plan that holds a day, as the diary shows it. [calories] is null for one of one's own still on its way. */
data class DiaryPlanMeal(
    val id: String,
    val slot: String,
    val name: String,
    /** The recipe it is of; null for a meal of one's own. */
    val recipeId: String?,
    val eaten: Boolean,
    val calories: Double?,
    /** A meal of a joint plan cooked in one pot: [calories] are the planned portion, which a split comes only near. */
    val fromPot: Boolean = false,
    /** What was put on this person's plate beside the dish, counted in [calories]: its food and amount. */
    val topping: DiaryTopping? = null,
    /** Its protein in grams, as [calories]; null where they are, and from what the phone kept before it was read. */
    val protein: Double? = null,
    /** What is drawn for its dish, as its recipe says it; null for a meal of one's own, and from an older instance. */
    val dish: String? = null,
)

/** A meal eaten on the day from another plan of the profile ([planId]), as that plan has it, with its [macros]. */
data class EatenElsewhere(val meal: DiaryPlanMeal, val planId: String, val macros: Macros)

/** A topping eaten with a meal of the plan: its food's name and its amount, as shown. */
data class DiaryTopping(val name: String, val quantity: Double, val unit: String, val grams: Double?)

/**
 * An amount of an ingredient an entry holds: as it was given ([quantity] of [unit]), and as it is shown; what a piece of
 * its ingredient weighs ([gramsPerPiece]) where it is counted in pieces that have a weight.
 */
data class DiaryAmount(val quantity: Double, val unit: String, val shown: Double, val shownUnit: String, val gramsPerPiece: Double? = null)

/**
 * An entry of a diary, under the meal [slot]. Its figures are those the server worked out when it was
 * written; a change of it that waits to be sent leaves them unknown ([calories], [macros]) until the
 * server has it, and so does an entry on its way, but for what is known of it there.
 */
data class DiaryEntry(
    val id: String,
    val slot: String,
    /** `recipe` | `ingredient` | `meal`. */
    val kind: String,
    val name: String,
    /** Servings of a recipe or of a meal of one's own; null for an ingredient. */
    val servings: Double?,
    val amount: DiaryAmount?,
    val calories: Double?,
    val macros: Macros?,
    /** Its macronutrients were estimated: a meal of one's own written by its energy. */
    val estimated: Boolean,
    /** Where the figures of a product came from when it was written. */
    val productSource: ProductSource? = null,
    /** The code of the product it is of, where it has one. */
    val productCode: String? = null,
    /** Of a meal of one's own, which macronutrients (`protein`, `fat`, `carbs`) were estimated. */
    val estimatedMacros: List<String> = emptyList(),
    /** Something was taken off the pantry for it, as the user confirmed: its removal offers to give that back first. */
    val takenFromPantry: Boolean = false,
)

/** What is written for a day of the diary, under the meal [slot]. */
sealed interface NewDiaryEntry {
    val slot: String

    /** A recipe in [servings]; [name] and the [calories] of a serving are what is shown until the server has it. */
    data class OfRecipe(override val slot: String, val recipeId: String, val name: String, val calories: Double, val servings: Double) : NewDiaryEntry

    /** An ingredient in [quantity] of [unit]; [name] and [pieceName], what a piece of it is called, are shown until the server has it. */
    data class OfIngredient(override val slot: String, val ingredientId: String, val name: String, val pieceName: String, val quantity: Double, val unit: String) : NewDiaryEntry

    /** A product in [quantity] of [unit]; [name] and the [calories] the amount comes to are shown until the server has it. */
    data class OfProduct(override val slot: String, val productId: String, val name: String, val unit: String, val quantity: Double, val calories: Double) : NewDiaryEntry

    /** A meal of one's own: what a serving holds, the macronutrients left out estimated by the API, and how many servings it is. */
    data class OwnMeal(
        override val slot: String,
        val name: String,
        val servings: Double,
        val calories: Double,
        val protein: Double?,
        val fat: Double?,
        val carbs: Double?,
    ) : NewDiaryEntry
}

/**
 * An ingredient of the catalogue as an entry takes it: the units the API converts, what a piece of it is called and
 * weighs ([gramsPerPiece], where it has a weight), and what 100 of [canonicalUnit] hold.
 */
data class DiaryIngredient(
    val id: String,
    val name: String,
    val units: List<String>,
    val pieceName: String,
    val canonicalUnit: String,
    val caloriesPer100: Double?,
    val gramsPerPiece: Double? = null,
)

/**
 * Something eaten before, as the diary's add window offers it again: in the amount it was eaten in last at the window's
 * meal, and the energy that amount holds now ([calories], kcal).
 */
sealed interface EatenBefore {
    val calories: Int

    data class OfRecipe(val recipe: Recipe, val servings: Double, override val calories: Int) : EatenBefore

    data class OfIngredient(val ingredient: DiaryIngredient, val quantity: Double, val unit: String, override val calories: Int) : EatenBefore

    data class OfProduct(val product: Product, val quantity: Double, override val calories: Int) : EatenBefore

    /** A meal of one's own by its name, with the figures of a serving that were given; one estimated is null, to be estimated again. */
    data class OwnMeal(
        val name: String,
        val servings: Double,
        val perServing: Double,
        val protein: Double?,
        val fat: Double?,
        val carbs: Double?,
        override val calories: Int,
    ) : EatenBefore
}

/** What the add window of a meal offers before anything is chosen: what was eaten [often] at that meal, then [lately]. */
data class EatenOftenAndLately(val often: List<EatenBefore>, val lately: List<EatenBefore>) {
    val isEmpty: Boolean get() = often.isEmpty() && lately.isEmpty()
}

/** What a copy of a day did: how many entries it wrote, and the day as it is now. */
data class DiaryCopied(val copied: Int, val day: DiaryDay, val planChange: Rebalanced? = null)

/**
 * An entry as the server wrote or changed it, with what that did to the day of the plan the diary shows: where the
 * entry is of today, the day is sized again with it counted as eaten, as a meal of one's own added to the plan sizes
 * it ([planChange]); null for another day or a day without a plan.
 */
data class DiaryWritten(val entry: DiaryEntry, val planChange: Rebalanced?)

/**
 * A product with a barcode, as an entry takes it. Its figures are those of its label, in 100 of its
 * [unit]: null where it says nothing that can be right. Without energy it cannot go into a diary.
 */
data class Product(
    val id: String,
    /** Null only for a product of the reader's own written without one. */
    val code: String?,
    val name: String,
    val brand: String?,
    val pack: String?,
    val unit: String,
    val packAmount: Double?,
    val servingAmount: Double?,
    val calories: Double?,
    val protein: Double?,
    val fat: Double?,
    val carbs: Double?,
    val fiber: Double?,
    val sugars: Double?,
    val salt: Double?,
    val saturatedFat: Double?,
    /** The label gives no energy: the figure is worked out from its macronutrients. */
    val energyWorkedOut: Boolean,
    /** The label's figures do not add up, or one of them cannot be right. */
    val doubtful: Boolean,
    val source: ProductSource = ProductSource.OPEN_FOOD_FACTS,
    /** The reader's own figures for a code the base holds, for the reader alone. */
    val correction: Boolean = false,
    /** Its alcohol as the label says it, in % vol; null where it says nothing of it. */
    val alcoholByVolume: Double? = null,
) {
    /** A product of the base, whose label the reader can correct for themselves. */
    val correctable: Boolean get() = source != ProductSource.OWN && code != null

    /** What the product is called in a list and in an entry: with its brand, where it has one. */
    val fullName: String get() = brand?.let { "$name, $it" } ?: name

    /** A macronutrient is missing from a label that gives the energy: the API estimates it. */
    val lacksMacros: Boolean get() = calories != null && (protein == null || fat == null || carbs == null)
}
