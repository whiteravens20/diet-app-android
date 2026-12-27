// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.domain

/**
 * What the instance allows an account and what its catalogue holds, as `GET /config` says it: how
 * many profiles an account may have, whether it sends mail, how well the catalogue serves each
 * diet at each number of meals a day, how a plan's days are laid out; and whom to ask.
 */
data class InstanceRules(
    val maxProfiles: Int,
    /** How well the catalogue serves each diet, by number of meals a day, as the API says it. */
    val catalogueSupply: Map<String, Map<Int, Supply>>,
    /** Whether the instance sends mail: a confirmation or a link to set a new password needs it. */
    val mailsSent: Boolean = false,
    /** Confirming an address lets its account use the instance's AI: all a confirmation unlocks, where it unlocks anything. */
    val confirmationUnlocksAi: Boolean = false,
    /** The most a recipe repeats in a plan that names no number, where the instance sets one. */
    val maxRepeatsPerRecipe: Int? = null,
    /** How to reach whoever runs the instance, where they published it: to ask for the use of its AI. */
    val operatorContact: String? = null,
    /** Where the instance's users find help, where its operator published a page for it. */
    val supportUrl: String? = null,
    /** The meals of a day at each number of meals a day, in the order of the day. */
    val mealSlots: Map<Int, List<String>> = emptyMap(),
    /** The limits of a plan that can give way when no recipe is left inside them, in the order in which they do. */
    val relaxations: List<String> = emptyList(),
    /** Whether the instance offers products with a barcode, and whether a code it does not hold is asked of Open Food Facts. */
    val productsOffered: Boolean = false,
    val productLookups: Boolean = false,
    /** A product of one's own may say its alcohol: the instance takes it, and older ones do not. */
    val productAlcohol: Boolean = false,
    /** What a plan that wastes less does on each diet with a split of its own, as the instance measured it. */
    val lessWaste: Map<String, LessWasteEffect> = emptyMap(),
    /** What a plan that wastes nothing does on each diet with a split of its own, as the instance measured it. */
    val noWaste: Map<String, LessWasteEffect> = emptyMap(),
    /** How the two levels of a plan that wastes less plan; null until the instance says. */
    val waste: WasteRules? = null,
    /** The terms of the instance's own AI; null where it offers none, or does not say. */
    val operatorAi: OperatorAiTerms? = null,
    /** What a day of each named diet aims at, in whole per cent, as the API's engine has it; none where it does not say. */
    val dietSplits: Map<String, MacroSplit> = emptyMap(),
    /** The named diets whose carbohydrate the instance counts less its fibre: a target of theirs is named so. None where it does not say. */
    val carbsLessFibre: Set<String> = emptySet(),
    /** The breakfasts without meat or fish of each diet, and the fewest it is offered the setting with; null where the instance does not say. */
    val meatlessBreakfasts: BreakfastsOffer? = null,
    /** The sweet breakfasts of each diet, and the fewest it is offered the setting with; null where the instance does not say. */
    val sweetBreakfasts: BreakfastsOffer? = null,
    /** A profile may keep the diary alone; not where the instance does not say, which refuses it. */
    val diaryOnly: Boolean = false,
    /** A profile may set grams that stand as its macro targets; not where the instance does not say. */
    val macroGrams: Boolean = false,
    /** The kinds each macro target may take; null where the instance does not say, whose targets are aims alone. */
    val macroKinds: MacroKindChoices? = null,
    /** The cuisines as the instance names them; empty where it does not say. */
    val cuisines: List<String> = emptyList(),
    /** The allergens as the instance names them; empty where it does not say. */
    val allergens: List<String> = emptyList(),
    /** The pantry may be cleared at once; not where the instance does not say. */
    val pantryClear: Boolean = false,
    /**
     * A profile may keep a kind for each day of its week, and a day of the diary no plan holds a kind or a target of
     * its own; not where the instance does not say, which refuses both.
     */
    val weekKinds: Boolean = false,
    /** A profile may be reminded in the evening to write its day down, at an hour of its choice; not where the instance does not say, which refuses both. */
    val diaryReminders: Boolean = false,
    /** The diary's add window may offer what a profile ate often and lately; not where the instance does not say. */
    val diaryRecent: Boolean = false,
    /** A profile may name the day it wants to weigh its target weight by; not where the instance does not say, which keeps none. */
    val goalDate: Boolean = false,
    /** A profile may show each meal's share of the day in the diary; not where the instance does not say. */
    val mealShares: Boolean = false,
) {
    /** How well the catalogue serves [diet] at [mealCount] meals a day; null where the API does not say. */
    fun supplyOf(diet: String, mealCount: Int): Supply? = catalogueSupply[diet]?.get(mealCount)

    companion object {
        /** How many profiles an account may have where the instance does not say: the API's default. */
        const val DEFAULT_MAX_PROFILES = 2

        /** The cuisines every instance knows, in the order the API lists them: those of one that does not name its own. */
        val KNOWN_CUISINES = listOf("polish", "italian", "asian", "mediterranean", "middle_eastern", "mexican", "american", "indian")

        /** The allergens every instance knows, in the order the API lists them: those of one that does not name its own. */
        val KNOWN_ALLERGENS = listOf("gluten", "dairy", "eggs", "nuts", "peanuts", "soy", "fish", "shellfish", "sesame")
    }
}

/**
 * The cuisines a profile may like and a recipe may be of: as the instance names them, or where it does not (or is not
 * known yet), those every instance knows ([InstanceRules.KNOWN_CUISINES]), which it does not refuse.
 */
val InstanceRules?.cuisinesOffered: List<String>
    get() = this?.cuisines?.takeIf { it.isNotEmpty() } ?: InstanceRules.KNOWN_CUISINES

/**
 * The allergens a profile may rule out and recipes may be found without: as the instance names them, or where it does not
 * (or is not known yet), those every instance knows ([InstanceRules.KNOWN_ALLERGENS]), which it does not refuse.
 */
val InstanceRules?.allergensOffered: List<String>
    get() = this?.allergens?.takeIf { it.isNotEmpty() } ?: InstanceRules.KNOWN_ALLERGENS

/** The kinds each macro target may take, as the instance names them: protein an aim or a least, fat and carbohydrate an aim or a most. */
data class MacroKindChoices(val protein: List<String>, val fat: List<String>, val carbs: List<String>)

/**
 * The terms of the instance's own AI as they apply: which of OpenRouter's endpoints its requests may
 * reach ([dataPolicy], null for another provider), which accounts may use it ([access]: `everyone`,
 * `confirmed` or `approved`), and how many requests an account, and all of them together, may make
 * in a month.
 */
data class OperatorAiTerms(val dataPolicy: String?, val access: String, val monthlyLimit: Int, val instanceMonthlyLimit: Int)

/**
 * How well the catalogue serves a diet at a number of meals a day: [recipes] for the meal it has the
 * fewest for, and the largest smaller number of meals a day it can make a plan for ([fewerMeals]).
 */
data class Supply(val level: SupplyLevel, val recipes: Int, val fewerMeals: Int?)

/**
 * What a plan that wastes less does on a diet, in hundredths: the share of the pantry's stock a week
 * uses and of the opened packs that keep badly, without the option and with it, and how many in a
 * hundred fewer different recipes the week has.
 */
data class LessWasteEffect(val pantryNow: Int, val pantryLess: Int, val packsNow: Int, val packsLess: Int, val fewerRecipes: Int)

/**
 * How the two levels of a plan that wastes less plan: how many hundredths of a day's calorie target
 * all the rests of packs its meals finish may add to it ([restsLess], [restsNone]); and of a plan that
 * wastes nothing, the repeats it allows whatever the profile says, looser ones of the profile staying,
 * and the days an opened pack of meat or fish, and of anything else, is eaten within at most.
 */
data class WasteRules(
    val restsLess: Int,
    val restsNone: Int,
    val daysInARow: Int,
    val timesAWeek: Int,
    val twiceADay: Boolean,
    val meatAndFishDays: Int,
    val otherDays: Int,
)

/** `NONE`: a meal has no recipe, so no plan can be made from the catalogue. `THIN`: too few for a week. */
enum class SupplyLevel { NONE, THIN, ENOUGH }

/**
 * Where a rule of breakfasts is offered, without meat or fish or sweet: a diet with at least [least] breakfasts that
 * keep to it in its catalogue ([byDiet]).
 */
data class BreakfastsOffer(val least: Int, val byDiet: Map<String, Int>) {
    /** The diet's breakfasts that keep to the rule, where it has too few of them to be offered it; null where it has enough. */
    fun tooFew(diet: String): Int? = byDiet[diet]?.takeIf { it < least }
}

/** The diets that hold neither meat nor fish at any meal: their breakfasts are without them already. */
fun meatFreeDiet(diet: String): Boolean = diet == "vegetarian" || diet == "vegan"

/** What breakfasts are held to: dishes without meat or fish, or sweet ones, which have neither. */
data class BreakfastChoice(val meatless: Boolean = false, val sweet: Boolean = false)
