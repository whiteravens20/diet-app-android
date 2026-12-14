// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import net.whiteravens.dietapp.domain.FrozenRest
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.PlanThawDay
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel

/** A day's note of what comes out of the freezer: [day]'s, said on the day before it ([tomorrow]) or on itself. */
data class ThawNoteOf(val day: PlanThawDay, val tomorrow: Boolean)

/**
 * The days whose note of what comes out of the freezer the card of [date] shows, from [today] on: the next day's, the
 * day before it; and its own, where the day before is gone or not of the plan (taken out on the day, as early as can
 * be). The server says what is taken out and when ([MealPlan.packs]); this says on which card, as the web's page does.
 */
fun thawNotesOf(plan: MealPlan, date: String, today: String): List<ThawNoteOf> {
    if (date < today) return emptyList()
    val dates = plan.days.map { it.date }
    val at = dates.indexOf(date)
    val notes = mutableListOf<ThawNoteOf>()
    plan.packs.thaw.firstOrNull { it.date == date }
        ?.takeIf { at <= 0 || dates[at - 1] < today }
        ?.let { notes += ThawNoteOf(it, tomorrow = false) }
    if (at >= 0) {
        dates.getOrNull(at + 1)?.let { next -> plan.packs.thaw.firstOrNull { it.date == next } }
            ?.let { notes += ThawNoteOf(it, tomorrow = true) }
    }
    return notes
}

/** Whether [notes] still ask to take something out of the freezer: what the day's head marks. */
fun thawing(notes: List<ThawNoteOf>): Boolean =
    notes.any { note -> !note.day.quiet && note.day.foods.any { food -> food.parcels.any { !it.out } } }

/**
 * [food] said with [parcels] alone: what they hold, what its day eats of them, what the next day eats and what neither
 * does. What is taken out already is eaten first, so the rest of the day, and what is kept for the next, is said with
 * what is still to take out; the part taken out and the part still to take out add up to the food, as the server and
 * the web's page say it.
 */
fun thawPartOf(food: ThawFood, parcels: List<ThawParcel>): ThawFood {
    if (parcels.size == food.parcels.size) return food
    val amount = parcels.sumOf { it.amount }
    // What the days eat of the food before these packages: the packages taken out already, where these are not.
    val before = food.parcels.filter { it.out && it !in parcels }.sumOf { it.amount }
    val kept = food.later?.amount ?: 0
    val eaten = food.amount - kept - food.left
    // What of these packages falls between [from] and [to] of the food, counted in the order it is eaten.
    fun within(from: Int, to: Int): Int = maxOf(0, minOf(before + amount, to) - maxOf(before, from))
    val today = within(0, eaten)
    val next = within(eaten, eaten + kept)
    val day = food.parcels.minOfOrNull { it.date }
    val forDay = food.mealTypes.filter { type -> parcels.any { it.date == day && it.mealType == type } }
    return food.copy(
        parcels = parcels,
        amount = amount,
        // The meals of the day these packages are for, in the order of the day: the day's meals that eat the food where
        // the day eats of them and none is for one of its meals, and none where the day eats nothing of them.
        mealTypes = when {
            today < 1 -> emptyList()
            forDay.isNotEmpty() -> forDay
            else -> food.mealTypes
        },
        later = food.later?.takeIf { next >= 1 }?.copy(amount = next),
        left = amount - today - next,
    )
}

/** Of the rests [plan] freezes on [day], those said with a meal of the day, by its id, and those of a meal of the other plan of the kitchen. */
fun frozenOfDay(plan: MealPlan, day: PlanDay): Pair<Map<String, List<FrozenRest>>, List<FrozenRest>> {
    val meals = day.meals.map { it.id }.toSet()
    val ofDay = plan.packs.frozen.filter { it.date == day.date }
    val (withMeal, without) = ofDay.partition { it.mealId != null && it.mealId in meals }
    return withMeal.groupBy { it.mealId!! } to without
}
