// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DiaryDay
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.Macros
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.ui.common.CarbsStanding
import net.whiteravens.dietapp.ui.common.KindStanding
import net.whiteravens.dietapp.ui.common.NO_BREAK
import net.whiteravens.dietapp.ui.common.aimOf
import net.whiteravens.dietapp.ui.common.carbsAim
import net.whiteravens.dietapp.ui.common.carbsName
import net.whiteravens.dietapp.ui.common.carbsStanding
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.kindStanding
import net.whiteravens.dietapp.ui.common.ofDay
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.unsaid
import net.whiteravens.dietapp.ui.theme.LocalEatenColors
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * A macronutrient of a day as its figures say it: its name, and [short] without how it is counted, the [grams] the day holds
 * of it, what the day aims at in words ([aim]) and in grams ([target]), the least of a diet's band where it has one
 * ([floor]), and whether it stands [outside] what it is held to. [plain] where it is held to its target alone, "z 128 g",
 * and to no bound.
 */
internal data class DayMacro(
    val name: String,
    val short: String,
    /** The grams the day holds, whole, as the language writes them. */
    val figure: String,
    val grams: Double,
    val target: Double,
    val floor: Double?,
    val aim: String,
    val plain: Boolean,
    val outside: Boolean,
)

/**
 * What a day holds of each macronutrient ([held]) against what it aims at ([aims]), each by its kind as the profile kept it
 * on the day; carbohydrate by the diet's band where there is one, and as the diet counts it ([counted]): less its fibre on
 * keto and low-carb, named so. Which of them is [outside] what it is held to is for the caller to say.
 */
@Composable
internal fun dayMacros(
    held: Nutrition,
    counted: Double?,
    aims: Macros,
    kinds: MacroKinds?,
    outside: (grams: Double, target: Double, kind: String, floor: Double?) -> Boolean = { _, _, _, _ -> false },
): List<DayMacro> {
    val kept = kinds.ofDay(aims.carbsFloor)
    val carbs = counted ?: held.carbs
    val floor = aims.carbsFloor
    @Composable
    fun plainly(@StringRes named: Int, grams: Double, target: Double, kind: String) = DayMacro(
        stringResource(named), stringResource(named), formatNumber(grams.roundToInt()), grams, target, null,
        aimOf(grams, target, kind), plain = kind == MacroKinds.AIM, outside = outside(grams, target, kind, null),
    )
    return listOf(
        plainly(R.string.diary_protein, held.protein, aims.protein, kept.protein),
        plainly(R.string.diary_fat, held.fat, aims.fat, kept.fat),
        DayMacro(
            carbsName(R.string.diary_carbs, lessFibre = counted != null), stringResource(R.string.diary_carbs),
            formatNumber(carbs.roundToInt()), carbs, aims.carbs, floor,
            carbsAim(held.carbs, counted, aims.carbs, floor, kept.carbs),
            plain = floor == null && kept.carbs == MacroKinds.AIM,
            outside = outside(carbs, aims.carbs, kept.carbs, floor),
        ),
    )
}

/**
 * What was eaten of each macronutrient on [day]. Over its band, or over a most, one stays over; under a least it warns once
 * the day is over, since until then it may still be eaten.
 */
@Composable
internal fun macrosEaten(day: DiaryDay): List<DayMacro> {
    val past = LocalDate.parse(day.date) < LocalDate.now()
    val aims = Macros(day.target.protein, day.target.fat, day.target.carbs, day.target.carbsFloor)
    return dayMacros(day.eaten, day.eatenCountedCarbs, aims, day.kinds) { grams, target, kind, floor ->
        val standing = kindStanding(grams, target, kind)
        standing == KindStanding.OVER || (standing == KindStanding.UNDER && past) ||
            (floor != null && carbsStanding(grams, target, floor) == CarbsStanding.OVER)
    }
}

/**
 * A day's [macros] in small print, side by side: each name with what the day holds of it under it, "52 z 128 g", its
 * figure in the colour [figure]. One held to a bound or a band has its grams alone there, and under them all a line that
 * says where it stands, in the colour of a warning where it is outside. Where the font leaves a word or a figure no room
 * in its third, each is on a line of its own, its figure at the end.
 */
@Composable
internal fun MacrosInSmall(macros: List<DayMacro>, modifier: Modifier = Modifier, figure: Color = LocalEatenColors.current.color) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val names = MaterialTheme.typography.labelSmall
    val figures = MaterialTheme.typography.bodySmall
    val gram = stringResource(R.string.unit_g)
    val amounts = macros.map { macro ->
        buildAnnotatedString {
            withStyle(SpanStyle(color = figure, fontWeight = FontWeight.SemiBold)) { append(macro.figure) }
            append(NO_BREAK)
            append(if (macro.plain) macro.aim.replace(' ', NO_BREAK) else gram)
        }
    }
    val measurer = rememberTextMeasurer()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val third = with(LocalDensity.current) { ((maxWidth - GAP * (macros.size - 1)) / macros.size).roundToPx() }
            fun fits(words: AnnotatedString, style: TextStyle) = measurer.measure(words, style, softWrap = false, maxLines = 1).size.width <= third
            val abreast = macros.all { macro -> macro.shown.split(' ').all { fits(AnnotatedString(it), names) } } && amounts.all { fits(it, figures) }
            if (abreast) {
                Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    macros.forEachIndexed { at, macro ->
                        Column(Modifier.weight(1f).saidInFull(macro, gram)) {
                            Text(macro.shown, style = names, color = muted)
                            Text(amounts[at], style = figures, color = muted)
                        }
                    }
                }
            } else {
                Column {
                    macros.forEachIndexed { at, macro ->
                        Row(Modifier.saidInFull(macro, gram), horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                            Text(macro.shown, style = names, color = muted, modifier = Modifier.weight(1f))
                            Text(amounts[at], style = figures, color = muted)
                        }
                    }
                }
            }
        }
        macros.filterNot { it.plain }.forEach { macro ->
            Text(
                stringResource(R.string.diary_macro_stands, macro.name, macro.aim),
                style = names,
                color = if (macro.outside) MaterialTheme.colorScheme.tertiary else muted,
                modifier = Modifier.unsaid(),
            )
        }
    }
}

/** The name over a macronutrient's figure: the whole of it, where no line under them says the rest. */
private val DayMacro.shown get() = if (plain) name else short

/** Has a screen reader say a macronutrient in one go: its name, what the day holds of it and what it aims at. */
private fun Modifier.saidInFull(macro: DayMacro, gram: String) =
    clearAndSetSemantics { contentDescription = "${macro.name}, ${macro.figure}\u00A0$gram, ${macro.aim}" }

private val GAP = 8.dp
