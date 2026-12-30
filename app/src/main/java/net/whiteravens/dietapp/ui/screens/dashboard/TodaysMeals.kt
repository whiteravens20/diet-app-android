// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DiaryPlanMeal
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.mealAt
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.mealSaid
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.DishSketch
import net.whiteravens.dietapp.ui.components.ErrorLine
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.calledWhereCut
import net.whiteravens.dietapp.ui.components.confirmed
import net.whiteravens.dietapp.ui.components.dishOf
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.screens.diary.Note
import net.whiteravens.dietapp.ui.theme.LocalDayColors
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A day's meals as the dashboard shows them: the one to eat [next], null once every one is eaten, whether its time has
 * gone by ([late]), and the [others] in the order of the day.
 */
internal data class TodaysMeals(val next: DiaryPlanMeal?, val late: Boolean, val others: List<DiaryPlanMeal>)

/**
 * The [meals] of a day as they stand at [time]: next is the first not eaten of this time of the day and those after it,
 * and where none is left there, the last not eaten of those before.
 */
internal fun todaysMeals(meals: List<DiaryPlanMeal>, time: LocalTime): TodaysMeals {
    fun placeOf(slot: String) = MEAL_TYPES.indexOf(slot)
    val inOrder = meals.sortedBy { placeOf(it.slot) }
    val now = placeOf(mealAt(time))
    val left = inOrder.filterNot { it.eaten }
    val next = left.firstOrNull { placeOf(it.slot) >= now } ?: left.lastOrNull()
    return TodaysMeals(next, late = next != null && placeOf(next.slot) < now, others = inOrder.filterNot { it.id == next?.id })
}

/** The phone's time, read again with each minute while the screen is there: which meal is eaten now changes with it. */
@Composable
internal fun timeNow(): LocalTime {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LifecycleResumeEffect(Unit) {
        now = LocalTime.now()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE - System.currentTimeMillis() % MINUTE)
            now = LocalTime.now()
        }
    }
    return now
}

private const val MINUTE = 60_000L

/**
 * The day's meals: the one the plan gives next on a card of its time of day, with the way to mark it eaten ([onEaten]) and
 * to open it ([onOpen]), and the others small under it. Once all are eaten a line says so in the first one's place.
 */
@Composable
internal fun TodaysMealsCards(
    meals: TodaysMeals,
    /** A mark is on its way: no other is taken meanwhile. */
    marking: Boolean,
    waiting: Set<String>,
    failed: Throwable?,
    /** The last mark had the day's other portions sized again: said here in a word, the plan shows how. */
    resized: Boolean,
    onEaten: (DiaryPlanMeal) -> Unit,
    onOpen: (DiaryPlanMeal) -> Unit,
) {
    val next = meals.next
    // The line is said by itself where a meal's card stood before it: a day opened with all of it eaten is read as the rest of the screen is.
    val stoodHere = remember { next != null }
    if (next != null) {
        NextMealCard(next, meals.late, enabled = !marking, waits = next.id in waiting, failed = failed, onEaten = { onEaten(next) }, onOpen = { onOpen(next) })
    } else {
        AppCard {
            val said = stringResource(R.string.today_all_eaten)
            Text(said, style = MaterialTheme.typography.titleMedium, modifier = (if (stoodHere) Modifier.saidByItself(said) else Modifier).title())
        }
    }
    if (resized) stringResource(R.string.plans_rebalance_title).let { Note(it, Modifier.saidByItself(it)) }
    OtherMeals(meals.others, waiting, onOpen)
}

/** What the two buttons of the first card ask of its width at the phone's usual size of text. */
private val HERO_BUTTONS = 200.dp

/** The drawing of the first card: at most so wide, not worth showing under the other. */
private val HERO_DRAWN = 140.dp
private val HERO_DRAWN_LEAST = 80.dp

/**
 * The meal to eat next: which meal of the day it is, the dish and what it comes to on the colours of its time of
 * day, its drawing beside the buttons where the font leaves it room. A press on the card opens the meal.
 */
@Composable
private fun NextMealCard(
    meal: DiaryPlanMeal,
    late: Boolean,
    enabled: Boolean,
    waits: Boolean,
    failed: Throwable?,
    onEaten: () -> Unit,
    onOpen: () -> Unit,
) {
    val colors = LocalDayColors.current.of(meal.slot)
    val haptics = LocalHapticFeedback.current
    val opens = stringResource(R.string.diary_open_meal)
    val marks = stringResource(R.string.diary_eaten_of, meal.name)
    Surface(shape = MaterialTheme.shapes.large, color = colors.ground, contentColor = MaterialTheme.colorScheme.onSurface) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = opens, onClick = onOpen)
                .calledWhereCut(meal.name, alone = false)
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        ) {
            val room = maxWidth - HERO_BUTTONS * LocalDensity.current.fontScale
            val drawn: Dp = if (room < HERO_DRAWN_LEAST) 0.dp else minOf(room, HERO_DRAWN)
            Column {
                Text(
                    stringResource(if (late) R.string.today_left else R.string.today_next, mealSaid(meal.slot)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Text(meal.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp).title())
                Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(end = drawn)) {
                        Text(comesTo(meal), style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                        meal.topping?.let {
                            Text(
                                stringResource(R.string.diary_meal_topping, it.name, amountLabel(it.quantity, it.unit, it.grams)),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.ink,
                            )
                        }
                        if (waits) WaitingMark(Modifier.padding(top = 4.dp))
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { haptics.confirmed(); onEaten() }, enabled = enabled, modifier = Modifier.semantics { contentDescription = marks }) {
                                Text(stringResource(R.string.plans_eaten))
                            }
                            // A meal of one's own has no recipe behind it.
                            if (meal.recipeId != null) {
                                TextButton(onClick = onOpen, colors = ButtonDefaults.textButtonColors(contentColor = colors.ink)) { Text(stringResource(R.string.today_recipe)) }
                            }
                        }
                    }
                    if (drawn > 0.dp) {
                        DishSketch(dishOf(meal.recipeId, meal.dish), colors.fill, colors.line, Modifier.align(Alignment.BottomEnd).size(width = drawn, height = 92.dp))
                    }
                }
                failed?.let { ErrorLine(errorMessage(it)) }
            }
        }
    }
}

/** A small card of a meal at the phone's usual size of text: under it the names would break into a word a line. */
private val SMALL_LEAST = 100.dp

/** A small card so wide at the phone's usual size of text, as a tablet has them, has its drawing beside its words. */
private val SMALL_WIDE = 240.dp

/** The space between a small card's edge and its words. */
private val SMALL_PADDING = 10.dp

/** The words of a line: a break may come at a space of either kind and after a hyphen. */
private val BREAKS = Regex("[ \\u00A0]|(?<=-)")

/** A dish's name on a small card, the letters a little nearer each other than the scale's small text has them: the names of dishes are long. */
private val smallName: TextStyle
    @Composable get() = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.1.sp, fontWeight = FontWeight.Medium)

/**
 * The day's other meals side by side, as many in a row as the font and the longest word of their names leave room for,
 * and the rows as even as they can be. A card alone in its row, as every one is where only one fits, and one as wide as
 * a tablet has them, has its drawing before its words.
 */
@Composable
private fun OtherMeals(meals: List<DiaryPlanMeal>, waiting: Set<String>, onOpen: (DiaryPlanMeal) -> Unit) {
    if (meals.isEmpty()) return
    val style = smallName
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val longest = remember(meals, style, density) {
        with(density) { meals.flatMap { it.name.split(BREAKS) }.maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }.toDp() }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val least = maxOf(SMALL_LEAST * density.fontScale, longest + SMALL_PADDING * 2)
        val fit = ((maxWidth + gap) / (least + gap)).toInt().coerceAtLeast(1)
        val lines = ceil(meals.size / fit.toFloat()).toInt()
        val columns = ceil(meals.size / lines.toFloat()).toInt()
        val wide = (maxWidth - gap * (columns - 1)) / columns >= SMALL_WIDE * density.fontScale
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            meals.chunked(columns).forEach { line ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEach { meal ->
                        SmallMealCard(meal, waits = meal.id in waiting, beside = wide || line.size == 1, onOpen = { onOpen(meal) }, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

/**
 * One of the day's other meals: its time, its drawing, the dish and its energy, the drawing [beside] the words in a wide
 * card; one eaten has a tick by its time and stands back.
 */
@Composable
private fun SmallMealCard(meal: DiaryPlanMeal, waits: Boolean, beside: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDayColors.current.of(meal.slot)
    val opens = stringResource(R.string.diary_open_meal)
    val eaten = stringResource(R.string.plans_eaten)
    val back = if (meal.eaten) 0.55f else 1f
    Surface(shape = MaterialTheme.shapes.large, color = colors.ground, contentColor = MaterialTheme.colorScheme.onSurface, modifier = modifier) {
        val time: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mealTypeLabel(meal.slot), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.ink, modifier = Modifier.weight(1f, fill = false))
                if (meal.eaten) Icon(AppIcons.Check, contentDescription = eaten, tint = colors.ink, modifier = Modifier.padding(start = 4.dp).size(16.dp))
            }
        }
        val words: @Composable () -> Unit = {
            Text(meal.name, style = smallName, modifier = Modifier.alpha(if (meal.eaten) 0.75f else 1f))
            meal.calories?.let { Text(stringResource(R.string.diary_meal_kcal, formatNumber(it.roundToInt())), style = MaterialTheme.typography.labelMedium, color = colors.ink) }
            if (waits) WaitingMark(Modifier.padding(top = 2.dp))
        }
        val press = Modifier.clickable(role = Role.Button, onClickLabel = opens, onClick = onOpen).calledWhereCut(meal.name, alone = false)
        if (beside) {
            Row(press.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DishSketch(dishOf(meal.recipeId, meal.dish), colors.fill, colors.line, Modifier.size(width = 60.dp, height = 44.dp).alpha(back))
                Column(Modifier.weight(1f)) {
                    time()
                    words()
                }
            }
        } else {
            Column(press.fillMaxWidth().padding(SMALL_PADDING)) {
                time()
                DishSketch(dishOf(meal.recipeId, meal.dish), colors.fill, colors.line, Modifier.fillMaxWidth().padding(vertical = 8.dp).height(46.dp).alpha(back))
                Spacer(Modifier.weight(1f))
                words()
            }
        }
    }
}

/** A day no plan holds: the way to make one, or when the next begins; its drawing waits for the first dish. */
@Composable
internal fun NoPlanToday(nextPlan: String?, onNewPlan: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.today_no_plan), style = MaterialTheme.typography.titleLarge, modifier = Modifier.title())
                Text(
                    nextPlan ?: stringResource(R.string.today_no_plan_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (nextPlan == null) Button(onClick = onNewPlan) { Text(stringResource(R.string.overview_none_cta)) }
                else FilledTonalButton(onClick = onNewPlan) { Text(stringResource(R.string.overview_new_plan)) }
            }
            if (LocalDensity.current.fontScale < 1.5f) {
                DishSketch(dishOf(null), primary.copy(alpha = 0.15f), primary.copy(alpha = 0.7f), Modifier.size(width = 104.dp, height = 72.dp))
            }
        }
    }
}

/** A day its plan leaves out: said so, with the way to the plan. */
@Composable
internal fun SkippedToday(onOpenPlan: () -> Unit) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.today_skipped), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            OutlinedButton(onClick = onOpenPlan) { Text(stringResource(R.string.overview_open)) }
        }
    }
}

/** What a meal comes to: its energy, and its protein where it is known. */
@Composable
private fun comesTo(meal: DiaryPlanMeal): String {
    val kcal = meal.calories?.let {
        stringResource(if (meal.fromPot) R.string.diary_meal_kcal_from_pot else R.string.diary_meal_kcal, formatNumber(it.roundToInt()))
    }
    val protein = meal.protein?.let { stringResource(R.string.today_protein, formatNumber(it.roundToInt())) }
    return listOfNotNull(kcal, protein).joinToString("\u00A0· ")
}
