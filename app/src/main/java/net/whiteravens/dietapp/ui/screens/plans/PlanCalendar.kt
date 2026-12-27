// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.PlanCalendarDay
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.ErrorBanner
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.components.unsaid

private val GAP = 3.dp
private val CELL = RoundedCornerShape(6.dp)

/**
 * The plans of a profile as a calendar: a month at a time, Monday first. A day that a plan holds
 * says what it holds, and choosing it opens its plan at that day; a day that none holds is where a
 * new plan can begin, once the month is read: until then it says its date alone and begins nothing.
 * Each day says in words what its cell shows, to somebody who does not see it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanCalendar(
    calendar: MealPlansViewModel.Calendar,
    today: LocalDate,
    onLeaf: (months: Long) -> Unit,
    onThisMonth: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (planId: String, date: LocalDate) -> Unit,
    onStart: (date: LocalDate) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    AppCard {
        Text(stringResource(R.string.plans_calendar_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
        Text(
            stringResource(R.string.plans_calendar_lead),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The month's name keeps its line where the buttons beside it leave it too little, as with a large font.
        NameAndTrail(
            Modifier.padding(top = 8.dp),
            gap = 0.dp,
            name = {
                Text(
                    calendar.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.title().saidAsItChanges(calendar.month),
                )
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onLeaf(-1) }) {
                    Icon(AppIcons.KeyboardArrowLeft, contentDescription = stringResource(R.string.plans_calendar_previous))
                }
                TextButton(onClick = onThisMonth, enabled = calendar.month != YearMonth.from(today)) {
                    Text(stringResource(R.string.plans_calendar_this_month))
                }
                IconButton(onClick = { onLeaf(1) }) {
                    Icon(AppIcons.KeyboardArrowRight, contentDescription = stringResource(R.string.plans_calendar_next))
                }
            }
        }
        // The month before stays drawn while the next is on its way, with a line that says it is coming.
        Box(Modifier.fillMaxWidth().heightIn(min = 2.dp).padding(bottom = 6.dp)) {
            if (calendar.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        val error = calendar.error
        if (error != null) {
            ErrorBanner(errorMessage(error))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
        } else {
            WeekHead(calendar.weeks.first(), locale)
            calendar.weeks.forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(GAP), modifier = Modifier.padding(top = GAP)) {
                    week.forEach { date ->
                        val day = calendar.days[date]
                        DayCell(
                            date = date,
                            day = day,
                            inMonth = YearMonth.from(date) == calendar.month,
                            isToday = date == today,
                            known = calendar.known,
                            onClick = { if (day != null) onOpen(day.planId, date) else onStart(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // The marks of a day in one row, each with its word; what they mean in full, in sentences, behind the question
        // mark: a mark alone says it to nobody who does not already know.
        var marksOpen by rememberSaveable { mutableStateOf(false) }
        val colors = MaterialTheme.colorScheme
        val quiet = colors.onSurfaceVariant
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Mark(stringResource(R.string.plans_calendar_mark_plan)) { Swatch(colors.primary, ground = 0.06f, frame = 0.4f) }
                Mark(stringResource(R.string.plans_calendar_mark_off)) { Swatch(colors.tertiary, ground = 0.1f, frame = 0.6f) }
                Mark(stringResource(R.string.plans_calendar_mark_eaten)) {
                    Icon(AppIcons.Check, contentDescription = null, tint = quiet, modifier = Modifier.size(12.dp))
                }
                Mark(stringResource(R.string.plans_calendar_mark_skipped)) { Text("—", Modifier.unsaid(), style = MaterialTheme.typography.labelSmall, color = quiet) }
                Mark(stringResource(R.string.plans_calendar_mark_more)) { Text("+1", Modifier.unsaid(), style = MaterialTheme.typography.labelSmall, color = quiet) }
            }
            val help = stringResource(R.string.plans_calendar_marks_help)
            IconButton(
                onClick = { marksOpen = !marksOpen },
                modifier = Modifier.semantics {
                    contentDescription = help
                    if (marksOpen) collapse { marksOpen = false; true } else expand { marksOpen = true; true }
                },
            ) {
                Box(Modifier.size(24.dp).border(1.dp, colors.outline, CircleShape), contentAlignment = Alignment.Center) {
                    Text("?", Modifier.unsaid(), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                }
            }
        }
        if (marksOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Legend(stringResource(R.string.plans_calendar_legend_day))
                Legend(stringResource(R.string.plans_calendar_legend_off))
                Legend(stringResource(R.string.plans_calendar_legend_eaten))
                Legend(stringResource(R.string.plans_calendar_legend_skipped))
                Legend(stringResource(R.string.plans_calendar_legend_more))
            }
        }
    }
}

/**
 * One day: its number, ringed when it is today; for a day of a plan, what it holds in kcal (a dash
 * where the plan skips it), the meals eaten and how many more plans hold it. A day more than a tenth
 * off its target is set apart by its frame and ground, which take no room from what it says. A day of the month before or after is told apart by a dashed frame
 * and a quieter colour that can still be read. A day without a plan is [known] to be free, or is not read yet and cannot be chosen.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    day: PlanCalendarDay?,
    inMonth: Boolean,
    isToday: Boolean,
    known: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val off = day != null && !day.skipped && day.offTarget != null
    val frame = when {
        off -> colors.tertiary.copy(alpha = 0.6f)
        day != null -> colors.primary.copy(alpha = 0.4f)
        else -> colors.outlineVariant
    }
    val spoken = spokenDay(date, day, known)
    val small = MaterialTheme.typography.labelSmall
    val quiet = colors.onSurfaceVariant
    Column(
        modifier
            .heightIn(min = 60.dp)
            .clip(CELL)
            .background(
                when {
                    off -> colors.tertiary.copy(alpha = 0.1f)
                    day != null -> colors.primary.copy(alpha = 0.06f)
                    else -> Color.Transparent
                },
            )
            .then(if (inMonth) Modifier.border(1.dp, frame, CELL) else Modifier.dashedFrame(frame))
            .clickable(enabled = day != null || known, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(GAP),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Its number's room grows with the font, so that a day of two figures is not cut to its first.
            Box(
                Modifier.defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).then(if (isToday) Modifier.background(colors.primary, CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    style = small,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        isToday -> colors.onPrimary
                        inMonth -> colors.onSurface
                        else -> quiet
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            if (day != null && day.plans > 1) Fitted("+${day.plans - 1}", quiet)
        }
        // Every cell keeps the room of all its lines, those it does not show unseen, so that every day of the month is
        // as tall as one that shows them all, at any size of the font.
        when {
            day == null -> Fitted("0", Color.Transparent)
            day.skipped -> Fitted("—", quiet)
            // Without grouping: a cell has the room for the figures and no more.
            else -> Fitted(day.calories.roundToInt().toString(), if (off) colors.tertiary else colors.onSurface, if (off) FontWeight.SemiBold else null)
        }
        val eaten = day != null && day.mealsEaten > 0
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (eaten) 1f else 0f)) {
            Icon(AppIcons.Check, contentDescription = null, tint = quiet, modifier = Modifier.size(9.dp))
            Fitted(if (eaten) "${day!!.mealsEaten}/${day.meals}" else "0/0", quiet)
        }
    }
}

/**
 * The weekdays over the calendar's columns: each one's short name, or, where a column is narrower than the longest of
 * them ("niedz." at a large font, or on a narrow phone), each one's letter, as the web does under 360 px: the letter of a
 * day standing alone, a capital in Polish, where the one inside a sentence is small. Its full name is what is read either
 * way.
 */
@Composable
internal fun WeekHead(week: List<LocalDate>, locale: Locale) {
    val style = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val room = with(LocalDensity.current) { ((maxWidth - GAP * (week.size - 1)) / week.size).roundToPx() }
        val short = week.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) }
        val fits = short.all { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= room }
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            week.forEachIndexed { at, date ->
                val long = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                Text(
                    if (fits) short[at] else date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).semantics { contentDescription = long },
                )
            }
        }
    }
}

/** A cell's figures at the size that fits its room: smaller where the font is set large, never cut. */
@Composable
private fun Fitted(text: String, color: Color, weight: FontWeight? = null) {
    BasicText(
        text,
        style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = weight),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = 10.sp),
    )
}

/** What a day says to somebody who does not see its cell. */
@Composable
private fun spokenDay(date: LocalDate, day: PlanCalendarDay?, known: Boolean): String {
    val name = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", LocalConfiguration.current.locales[0]))
    if (day == null) return if (known) stringResource(R.string.plans_calendar_day_free, name) else name
    val others = day.plans - 1
    val more = if (others > 0) pluralStringResource(R.plurals.plans_calendar_more, others, others) else ""
    if (day.skipped) return stringResource(R.string.plans_calendar_day_skipped, name, more)
    val standing = when (day.offTarget) {
        "over" -> stringResource(R.string.plans_calendar_over)
        "under" -> stringResource(R.string.plans_calendar_under)
        else -> ""
    }
    val eaten = pluralStringResource(R.plurals.plans_calendar_eaten, day.meals, formatNumber(day.mealsEaten), day.meals)
    return stringResource(
        R.string.plans_calendar_day_planned,
        name,
        formatNumber(day.calories.roundToInt()),
        formatNumber(day.target.roundToInt()),
        standing,
        eaten,
        more,
    )
}

/** A sentence of what the calendar's marks mean. */
@Composable
private fun Legend(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A mark of a day, drawn small, with its word beside it. */
@Composable
private fun Mark(word: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        mark()
        Text(word, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A day's frame and ground in small: of a plan's day, or of one off its target. */
@Composable
private fun Swatch(tint: Color, ground: Float, frame: Float) {
    val shape = RoundedCornerShape(3.dp)
    Box(Modifier.size(12.dp).clip(shape).background(tint.copy(alpha = ground)).border(1.dp, tint.copy(alpha = frame), shape))
}

/** A frame of dashes around a cell, for a day of the month before or after. */
private fun Modifier.dashedFrame(color: Color) = drawBehind {
    val width = 1.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(width / 2, width / 2),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius(6.dp.toPx()),
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}
