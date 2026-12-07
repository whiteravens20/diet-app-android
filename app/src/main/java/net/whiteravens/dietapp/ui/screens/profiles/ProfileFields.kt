// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package net.whiteravens.dietapp.ui.screens.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.CaloriePreview
import net.whiteravens.dietapp.domain.CalorieTarget
import net.whiteravens.dietapp.domain.DIARY_REMINDER_HOURS
import net.whiteravens.dietapp.domain.DayKind
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.GoalAdvice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.LAST_DIARY_DAY
import net.whiteravens.dietapp.domain.MacroKindChoices
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.MacroSplit
import net.whiteravens.dietapp.domain.LabelLimit
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.OLDER_FASTEST_PACE_KG
import net.whiteravens.dietapp.domain.SupplyLevel
import net.whiteravens.dietapp.domain.notes
import net.whiteravens.dietapp.ui.common.carbsTarget
import net.whiteravens.dietapp.ui.common.fatTarget
import net.whiteravens.dietapp.ui.common.Bound
import net.whiteravens.dietapp.ui.common.activityLevelLabel
import net.whiteravens.dietapp.ui.common.allergenLabel
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.formatHour
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.noteText
import net.whiteravens.dietapp.ui.common.weightAmount
import net.whiteravens.dietapp.ui.common.numberProblem
import net.whiteravens.dietapp.ui.common.proteinKindLabel
import net.whiteravens.dietapp.ui.common.refusalText
import net.whiteravens.dietapp.ui.common.reminderCadenceLabel
import net.whiteravens.dietapp.ui.common.sexLabel
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.FieldRow
import net.whiteravens.dietapp.ui.components.SideBySide
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.OutlinedField
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.roundToInt

/*
 * The fields a profile is made of, as every form that asks for them shows them: the form of a
 * profile, the first profile's steps and the calculator. Each shows the form as it is and hands a
 * change of it to `onEdit`; a field says what is wrong with it as `marks` say.
 */

/** How a field hands on a change of the form. */
internal typealias FormEdit = ((ProfileForm) -> ProfileForm) -> Unit

/**
 * What the fields of a profile's form say is wrong with them: what holds no number where one is
 * needed ([notNumbers], and by kind of protein [kindNotNumbers]), once going on or saving was
 * refused for it; and what the API refused ([refusals]), with its reasons.
 */
data class ProfileMarks(
    val notNumbers: Set<ProfileField> = emptySet(),
    val kindNotNumbers: Map<String, Set<KindPart>> = emptyMap(),
    val refusals: ProfileRefusals = ProfileRefusals(),
) {
    operator fun contains(field: ProfileField): Boolean = field in notNumbers || field in refusals.fields
}

/** What [field] says is wrong with it: no number where one is needed, or the API's refusal with its bound said as [bound]. */
@Composable
private fun ProfileMarks.of(field: ProfileField, bound: Bound = Bound.Number(), whole: Boolean = true): String? =
    numberProblem(field in notNumbers, refusals.fields[field], bound, whole)

/**
 * What hears a field of a profile's form left, whatever it holds then: the form of a kept profile, which keeps what a
 * field holds once it is left. None for a form that keeps nothing before it is sent.
 */
internal val LocalFieldLeft = staticCompositionLocalOf<(() -> Unit)?> { null }

/** A field typed into, with its hint, or what is wrong with it once that is said. [accept] says what of a change it takes (`OutlinedField`). */
@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    problem: String? = null,
    placeholder: String? = null,
    /** The unit of what it holds, after the number, where the label does not say it. */
    suffix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Number,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    optional: Boolean = false,
    accept: (String) -> String? = { it },
) {
    val left = LocalFieldLeft.current
    OutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        supportingText = (problem ?: hint)?.let { { Text(it) } },
        isError = problem != null,
        singleLine = true,
        optional = optional,
        accept = accept,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth().then(if (left != null) Modifier.leaving(left) else Modifier),
    )
}

/** A field that was focused and is no longer: [onLeave] hears it, once each time. */
private fun Modifier.leaving(onLeave: () -> Unit): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val left by rememberUpdatedState(onLeave)
    onFocusChanged { now ->
        if (focused && !now.isFocused) left()
        focused = now.isFocused
    }
}

/**
 * A choice among a few, as the web's select is: a field that opens its options, where [enabled];
 * [description] says what it chooses where the label alone does not, as the web's `aria-label` does.
 */
@Composable
internal fun <T> ChoiceField(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true,
    description: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { expanded = it && enabled }, modifier = modifier.fillMaxWidth()) {
        OutlinedField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            supportingText = hint?.let { { Text(it) } },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth()
                .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** What the profile is called. */
@Composable
internal fun NameField(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit) {
    FormField(
        value = form.name,
        onValueChange = { typed -> onEdit { it.copy(name = typed) } },
        label = stringResource(R.string.profile_name),
        hint = stringResource(R.string.profile_name_hint),
        problem = marks.of(ProfileField.NAME, Bound.Characters),
        keyboardType = KeyboardType.Text,
        capitalization = KeyboardCapitalization.Words,
    )
}

/** Age, height and weight: the width they need side by side at the font's usual size, as three fields of grams do. */
internal val BODY_FIGURES = FieldRow(288.dp, 1f, 1f, 1f)

/**
 * The body a calorie target is worked out from: age, height, weight, sex and how much it moves.
 * The weight is typed in the account's unit.
 */
@Composable
internal fun BodyFields(form: ProfileForm, unit: WeightUnit, marks: ProfileMarks, onEdit: FormEdit) {
    // The three figures side by side where they fit at the font's size; one under another where not.
    SideBySide(BODY_FIGURES) { place ->
        FormField(
            value = form.age,
            onValueChange = { typed -> onEdit { it.copy(age = typed) } },
            label = stringResource(R.string.profile_age),
            problem = marks.of(ProfileField.AGE),
            modifier = place(0),
        )
        FormField(
            value = form.height,
            onValueChange = { typed -> onEdit { it.copy(height = typed) } },
            label = stringResource(R.string.profile_height_cm),
            problem = marks.of(ProfileField.HEIGHT, Bound.Number(decimals = 1), whole = false),
            keyboardType = KeyboardType.Decimal,
            modifier = place(1),
        )
        FormField(
            value = form.weight,
            onValueChange = { typed -> onEdit { it.copy(weight = typed) } },
            label = stringResource(R.string.profile_weight, unit.code),
            problem = marks.of(ProfileField.WEIGHT, unit.refusalBound, whole = false),
            keyboardType = KeyboardType.Decimal,
            modifier = place(2),
        )
    }
    ChoiceField(
        label = stringResource(R.string.profile_sex),
        options = listOf(null, "male", "female", "non_binary"),
        selected = form.sex,
        optionLabel = { sexLabel(it) },
        onSelect = { chosen -> onEdit { it.copy(sex = chosen) } },
        hint = stringResource(R.string.profile_sex_hint),
    )
    ChoiceField(
        label = stringResource(R.string.profile_activity_level),
        options = ProfileChoices.ACTIVITY_LEVELS,
        selected = form.activityLevel,
        optionLabel = { activityLevelLabel(it) },
        onSelect = { chosen -> onEdit { it.copy(activityLevel = chosen) } },
        hint = stringResource(R.string.profile_activity_week),
    )
    activityHint(form.activityLevel)?.let { meaning ->
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(meaning, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

/** What an activity level means, under the field that chooses it. */
@Composable
private fun activityHint(level: String): String? = when (level) {
    "sedentary" -> stringResource(R.string.profile_activity_hint_sedentary)
    "light" -> stringResource(R.string.profile_activity_hint_light)
    "moderate" -> stringResource(R.string.profile_activity_hint_moderate)
    "active" -> stringResource(R.string.profile_activity_hint_active)
    "very_active" -> stringResource(R.string.profile_activity_hint_very_active)
    else -> null
}

/** A pace that a limit slowed: more than a quarter of maintenance, or under the floor. */
private fun CalorieTarget.slowed(): Boolean = deficitCapped || safetyFloorApplied || maintenanceUnderFloor

/** What sets the calorie target in the pace's place: a target typed by hand, or grams that stand. */
enum class PaceDecidedBy { TYPED, GRAMS }

/**
 * What sets the calorie target of the figures a form came to ([calculation]) in the pace's place: a target typed by hand
 * where the form holds one ([typed]), which goes before grams that stand, or else the grams, whether their energy is the
 * target or a body planned no loss is held at its maintenance; null where the pace sets it.
 */
internal fun paceDecidedBy(calculation: CalorieTarget?, typed: Boolean): PaceDecidedBy? = when {
    calculation == null || calculation.source != "manual_override" -> null
    calculation.grams != null && !typed -> PaceDecidedBy.GRAMS
    else -> PaceDecidedBy.TYPED
}

/**
 * The pace of loss, chosen among all of them, each saying what it comes to in a day for the body
 * the form describes ([paces], in the order of the choices, once they are known). A pace that a
 * limit slowed, or that is held for a body planned no loss, says so on its row. From 65 the two
 * faster paces are not offered, unless one of them is the form's already: it says that it counts
 * as the slower one.
 */
@Composable
internal fun PaceChoice(
    form: ProfileForm,
    unit: WeightUnit,
    paces: List<CalorieTarget>?,
    /**
     * What sets the calorie target in the pace's place ([paceDecidedBy]): then no pace says what it comes to, which the
     * target would not be, and a line says what sets it. The pace chosen stays, for when the pace sets the target again.
     */
    decidedBy: PaceDecidedBy? = null,
    onEdit: FormEdit,
) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_pace), style = MaterialTheme.typography.titleSmall)
        ProfileChoices.PACES.forEachIndexed { index, pace ->
            val at = paces?.getOrNull(index)
            val chosen = pace == form.weeklyLossTarget
            if (at?.paceHeldForAge == true && !chosen) return@forEachIndexed
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onEdit { it.copy(weeklyLossTarget = pace) } }),
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = chosen, onClick = null)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(paceLabel(pace, unit), style = MaterialTheme.typography.bodyMedium)
                        if (at != null && decidedBy == null) {
                            val mark = when {
                                pace != null && at.goalHeld -> DOT + stringResource(R.string.profile_pace_held)
                                at.paceHeldForAge ->
                                    DOT + stringResource(R.string.profile_pace_held_for_age, weightAmount(OLDER_FASTEST_PACE_KG, unit))
                                pace != null && at.slowed() -> DOT + stringResource(R.string.profile_pace_slowed)
                                else -> ""
                            }
                            Text(
                                stringResource(R.string.profile_pace_comes_to, formatNumber(at.dailyTarget)) + mark,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        val anySlowed = paces?.withIndex()?.any { (index, at) -> ProfileChoices.PACES.getOrNull(index) != null && !at.goalHeld && at.slowed() } == true
        val notes = listOfNotNull(
            decidedBy?.let {
                stringResource(if (it == PaceDecidedBy.GRAMS) R.string.profile_pace_decided_grams else R.string.profile_pace_decided_typed)
            },
            stringResource(R.string.profile_pace_slowed_note).takeIf { anySlowed && decidedBy == null },
            stringResource(R.string.profile_pace_age_note, weightAmount(OLDER_FASTEST_PACE_KG, unit))
                .takeIf { paces?.any { it.paceHeldForAge } == true },
            stringResource(R.string.profile_pace_older_note).takeIf { paces?.firstOrNull()?.warnings?.contains("older") == true },
            stringResource(R.string.profile_pace_pregnancy_note).takeIf { form.sex != "male" },
        )
        notes.forEach { note ->
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * How the profile is used: the planner with the diary, or the diary alone. The diary alone puts the planner's fields out
 * of sight, where they keep what they hold. Offered only where the instance names it (`InstanceRules.diaryOnly`).
 */
@Composable
internal fun UseChoice(form: ProfileForm, onEdit: FormEdit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_use), style = MaterialTheme.typography.titleSmall)
        listOf(false, true).forEach { diary ->
            val chosen = form.diaryOnly == diary
            // The whole row chooses; its name is its title, and the line under it is what it says of it.
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onEdit { it.copy(diaryOnly = diary) } }),
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = chosen, onClick = null)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(
                            stringResource(if (diary) R.string.profile_use_diary else R.string.profile_use_planner),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            stringResource(if (diary) R.string.profile_use_diary_hint else R.string.profile_use_planner_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A pace by name: keeping the weight, or losing an amount a week. A quarter of a kilogram is said
 * to the hundredth; in pounds, where no pace is a round number, to the tenth.
 */
@Composable
internal fun paceLabel(pace: String?, unit: WeightUnit): String =
    if (pace == null) stringResource(R.string.profile_pace_none) else stringResource(R.string.profile_pace_lose, weightAmount(pace.toDouble(), unit))

/** The weight the profile works towards, in the account's unit; the chart of weights draws it. */
@Composable
internal fun TargetWeightField(form: ProfileForm, unit: WeightUnit, marks: ProfileMarks, onEdit: FormEdit) {
    FormField(
        value = form.targetWeight,
        onValueChange = { typed -> onEdit { it.copy(targetWeight = typed) } },
        label = stringResource(R.string.profile_target_weight, unit.code),
        optional = true,
        hint = stringResource(R.string.profile_target_weight_hint),
        problem = marks.of(ProfileField.TARGET_WEIGHT, unit.refusalBound, whole = false),
        keyboardType = KeyboardType.Decimal,
    )
}

/**
 * The day the profile wants to weigh its target weight by, chosen in a calendar from this year (or from a day gone it
 * still names) to the last the application is for, and taken away where there is one.
 */
@Composable
internal fun GoalDateField(form: ProfileForm, onEdit: FormEdit) {
    val day = form.targetWeightBy
    val thisYear = LocalDate.now().year
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DateField(
            stringResource(R.string.profile_goal_date),
            day,
            onPick = { picked -> onEdit { it.copy(targetWeightBy = picked) } },
            Modifier.weight(1f),
            years = minOf(day?.year ?: thisYear, thisYear)..LAST_DIARY_DAY.year,
            optional = true,
            hint = stringResource(R.string.profile_goal_date_hint),
        )
        if (day != null) {
            TextButton(onClick = { onEdit { it.copy(targetWeightBy = null) } }, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.common_clear))
            }
        }
    }
}

/**
 * What the day of the target weight asks of the pace ([goalAdvice]), under the day: what a week has to lose, the pace
 * that gets there or the day the fastest one does, and a button that chooses that pace. Nothing changes by itself.
 */
@Composable
internal fun GoalAdviceNote(advice: GoalAdvice?, unit: WeightUnit, onPace: (String) -> Unit) {
    if (advice == null) return
    val lines = buildList {
        when (advice) {
            GoalAdvice.Passed -> add(stringResource(R.string.profile_goal_passed))
            is GoalAdvice.Needs -> add(stringResource(R.string.profile_goal_needs, weightAmount(advice.neededKg, unit)))
            is GoalAdvice.Pace -> {
                add(stringResource(R.string.profile_goal_needs, weightAmount(advice.neededKg, unit)))
                add(
                    if (advice.chosen) {
                        stringResource(R.string.profile_goal_pace_chosen)
                    } else {
                        stringResource(R.string.profile_goal_pace, weightAmount(advice.pace.toDouble(), unit))
                    },
                )
            }
            is GoalAdvice.TooNear -> {
                advice.neededKg?.let { add(stringResource(R.string.profile_goal_needs, weightAmount(it, unit))) }
                add(stringResource(R.string.profile_goal_too_near, weightAmount(advice.lossKg, unit), formatDate(advice.reachedOn.toString())))
            }
        }
    }
    val offered = when (advice) {
        is GoalAdvice.Pace -> advice.pace.takeUnless { advice.chosen }
        is GoalAdvice.TooNear -> advice.pace.takeUnless { advice.chosen }
        else -> null
    }
    // Said as the form changes it, for whoever cannot see it change.
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (offered != null) {
            OutlinedButton(onClick = { onPace(offered) }, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.profile_goal_set_pace))
            }
        }
    }
}

/** Whether the diary shows each meal of the profile with its share of the day, on a day no plan holds. */
@Composable
internal fun MealSharesChoice(form: ProfileForm, onEdit: FormEdit) {
    CheckRow(
        label = stringResource(R.string.profile_meal_shares),
        hint = stringResource(R.string.profile_meal_shares_hint),
        checked = form.mealShares,
        onChange = { ticked -> onEdit { it.copy(mealShares = ticked) } },
    )
}

/** Whether the profile tracks water, and what that switches: its water card, its week's water, its reminder to drink. */
@Composable
internal fun WaterTrackingChoice(form: ProfileForm, onEdit: FormEdit) {
    CheckRow(
        label = stringResource(R.string.profile_water_tracking),
        hint = stringResource(R.string.profile_water_tracking_hint),
        checked = form.waterTracking,
        onChange = { ticked -> onEdit { it.copy(waterTracking = ticked) } },
    )
}

/** The water a day the profile aims at, in ml; empty for none. */
@Composable
internal fun WaterTargetField(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit) {
    FormField(
        value = form.waterTarget,
        onValueChange = { typed -> onEdit { it.copy(waterTarget = typed) } },
        label = stringResource(R.string.profile_water_target),
        optional = true,
        hint = stringResource(R.string.profile_water_target_hint),
        problem = marks.of(ProfileField.WATER_TARGET),
    )
}

/** A calorie target of one's own, in place of the one the pace comes to: at least [least], what the body may type. */
@Composable
internal fun OwnTargetField(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit, least: Double? = null) {
    FormField(
        value = form.ownTarget,
        onValueChange = { typed -> onEdit { it.copy(ownTarget = typed) } },
        label = stringResource(R.string.profile_own_target),
        optional = true,
        // Grams that stand are the targets: what decides where no target is typed is them, not the pace.
        hint = stringResource(
            if (form.targetsWay == TargetsWay.GRAMS) R.string.profile_own_target_hint_grams else R.string.profile_own_target_hint,
            (least ?: ProfileChoices.LEAST_TYPED_TARGET).roundToInt(),
        ),
        placeholder = stringResource(R.string.profile_auto),
        problem = marks.of(ProfileField.OWN_TARGET),
    )
}

/** A box tinted as the web's warnings are, for what is to be heeded. */
@Composable
internal fun WarningBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/**
 * Why losing weight is a risk for the body the form describes, when a loss is asked for: no loss is
 * planned for it, and plans follow maintenance. For an underweight body it says where to turn.
 */
@Composable
internal fun RiskNote(reasons: List<String>) {
    if (reasons.isEmpty()) return
    WarningBox {
        reasons.forEach { reason ->
            Text(
                when (reason) {
                    "minor" -> stringResource(R.string.profile_risk_minor)
                    else -> stringResource(R.string.profile_risk_underweight)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            stringResource(R.string.profile_risk_held),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if ("underweight" in reasons) {
            Text(
                stringResource(R.string.profile_risk_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The diet, and with [meals] the number of meals a day. With the meals, each diet is marked when
 * the catalogue has no recipe, or few, for one of that many meals, and the chosen pair gets a line
 * saying what that means for a plan. The custom diet asks for its split: how much of a day's
 * energy comes from protein, fat and carbohydrate.
 */
@Composable
internal fun DietFields(
    form: ProfileForm,
    marks: ProfileMarks,
    rules: InstanceRules?,
    onEdit: FormEdit,
    meals: Boolean = true,
    /** The day's calorie target the form's figures come to, and the weight they hold: what the custom diet's grams are worked out at. */
    target: Int? = null,
    weightKg: Double? = null,
    /** What the targets the form shows come to now: what a switch to grams that stand begins with. */
    gramsNow: Nutrition? = null,
) {
    ChoiceField(
        label = stringResource(R.string.profile_diet_type),
        options = ProfileChoices.DIETS,
        selected = form.dietType,
        optionLabel = { diet ->
            val name = dietTypeLabel(diet)
            when (if (meals) rules?.supplyOf(diet, form.mealCount)?.level else null) {
                SupplyLevel.NONE -> stringResource(R.string.catalogue_diet_none, name)
                SupplyLevel.THIN -> stringResource(R.string.catalogue_diet_thin, name)
                else -> name
            }
        },
        onSelect = { chosen -> onEdit { it.copy(dietType = chosen) } },
    )
    if (meals) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.profile_meals_per_day), style = MaterialTheme.typography.titleSmall)
            val counts = ProfileChoices.MEAL_COUNT.toList()
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                counts.forEachIndexed { index, count ->
                    SegmentedButton(
                        selected = form.mealCount == count,
                        onClick = { onEdit { it.copy(mealCount = count) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = counts.size),
                    ) { Text(count.toString()) }
                }
            }
            SupplyNote(rules, form.dietType, form.mealCount)
        }
    }
    // What a day of the diet chosen aims at, unless grams that stand set the targets, what choosing it switches on, and
    // its caution, under the choice.
    DietAbout(
        form.dietType,
        rules?.dietSplits?.get(form.dietType)?.takeIf { form.targetsWay == TargetsWay.DIET },
        limitsOn = meals,
        lessFibre = rules?.carbsLessFibre?.contains(form.dietType) == true,
    )
    // Grams that stand, where the instance names them.
    if (rules?.macroGrams == true) TargetsWayChoice(form, onEdit, gramsNow)
    if (form.targetsWay == TargetsWay.GRAMS) {
        StandingGramsFields(form, marks, onEdit)
    } else if (form.dietType == "custom") {
        OwnTargetsFields(
            own = form.own,
            target = target,
            weightKg = weightKg,
            notNumbers = marks.notNumbers,
            refusals = marks.refusals.fields,
            onEdit = { change -> onEdit { it.copy(own = change(it.own)) } },
        )
    }
    // How each target is judged, where the instance names the kinds; on keto and low-carb with the diet's targets the
    // band rules carbohydrate.
    rules?.macroKinds?.let { choices ->
        MacroKindsFields(form, onEdit, choices, bandRulesCarbs = form.targetsWay == TargetsWay.DIET && form.dietType in CARB_CEILING_DIETS)
    }
}

/**
 * How the profile's macro targets are set: as its diet splits a day (on the custom diet, its own split or protein per
 * kilogram), or as grams that stand, which begin with what the targets come to [now]. Kept the moment it is chosen.
 */
@Composable
private fun TargetsWayChoice(form: ProfileForm, onEdit: FormEdit, now: Nutrition?) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_targets_way), style = MaterialTheme.typography.titleSmall)
        TargetsWay.entries.forEach { way ->
            val chosen = form.targetsWay == way
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onEdit { it.inTargetsWay(way, now) } }),
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = chosen, onClick = null)
                    Text(
                        stringResource(
                            when {
                                way == TargetsWay.GRAMS -> R.string.profile_targets_way_grams
                                form.dietType == "custom" -> R.string.profile_targets_way_own
                                else -> R.string.profile_targets_way_diet
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.profile_targets_way_grams_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // One's own split in per cent, or protein per kilogram, is the custom diet's way: said where another diet is.
        if (form.dietType != "custom") {
            Text(
                stringResource(R.string.profile_targets_way_own_hint, dietTypeLabel("custom")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The diets without meat or fish, whose dishes rich in protein are few. */
private val PLANT_DIETS = setOf("vegan", "vegetarian")

/**
 * How each macro's target is judged ([MacroKinds]), as three short lists under the targets' way, the instance's
 * [choices] in each, "cel" unless the profile keeps another. Where the band rules carbohydrate ([bandRulesCarbs]) a line
 * says so in place of its list, and what the profile keeps of it stays. Each choice is kept the moment it is made.
 */
@Composable
private fun MacroKindsFields(form: ProfileForm, onEdit: FormEdit, choices: MacroKindChoices, bandRulesCarbs: Boolean) {
    val kinds = form.kinds
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_kinds_title), style = MaterialTheme.typography.titleSmall)
        ChoiceField(
            label = stringResource(R.string.profile_kinds_protein),
            options = choices.protein,
            selected = kinds.protein,
            optionLabel = { kindLabel(it) },
            onSelect = { chosen -> onEdit { it.copy(kinds = it.kinds.copy(protein = chosen)) } },
        )
        ChoiceField(
            label = stringResource(R.string.profile_kinds_fat),
            options = choices.fat,
            selected = kinds.fat,
            optionLabel = { kindLabel(it) },
            onSelect = { chosen -> onEdit { it.copy(kinds = it.kinds.copy(fat = chosen)) } },
        )
        if (bandRulesCarbs) {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(stringResource(R.string.profile_kinds_carbs), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.profile_kinds_band), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            ChoiceField(
                label = stringResource(R.string.profile_kinds_carbs),
                options = choices.carbs,
                selected = kinds.carbs,
                optionLabel = { kindLabel(it) },
                onSelect = { chosen -> onEdit { it.copy(kinds = it.kinds.copy(carbs = chosen)) } },
            )
        }
        Text(stringResource(R.string.profile_kinds_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // A plant diet holds all three limits on fewer dishes: some of its days come out a few grams over.
        if (form.dietType in PLANT_DIETS && kinds.protein == MacroKinds.LEAST && kinds.fat == MacroKinds.MOST && kinds.carbs == MacroKinds.MOST) {
            Text(stringResource(R.string.profile_kinds_plant), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The kind of each day of the profile's week, Monday first: a choice for each day, the weekday's name its label. A day
 * of the diary no plan holds aims by its kind, and a new plan's days take it; the week's average stays on the target.
 */
@Composable
internal fun WeekKindsFields(form: ProfileForm, onEdit: FormEdit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_week_title), style = MaterialTheme.typography.titleSmall)
        form.week.forEachIndexed { day, kind ->
            ChoiceField(
                label = weekdayName(day),
                options = DayKind.ALL,
                selected = kind,
                optionLabel = { dayKindLabel(it) },
                onSelect = { chosen -> onEdit { it.copy(week = it.week.toMutableList().also { week -> week[day] = chosen }) } },
            )
        }
        Text(stringResource(R.string.profile_week_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The name of a day of the week, Monday the first ([day] 0), in the app's language. */
@Composable
internal fun weekdayName(day: Int): String =
    DayOfWeek.of(day + 1).getDisplayName(TextStyle.FULL_STANDALONE, LocalConfiguration.current.locales[0])
        .replaceFirstChar { it.titlecase(LocalConfiguration.current.locales[0]) }

/** A kind of day by name: "Zwykły", "Odpoczynek", "Treningowy". */
@Composable
internal fun dayKindLabel(kind: String): String = when (kind) {
    DayKind.REST -> stringResource(R.string.plans_day_kind_rest)
    DayKind.TRAINING -> stringResource(R.string.plans_day_kind_training)
    else -> stringResource(R.string.plans_day_kind_normal)
}

/** A kind of a macro target by name: "cel", "co najmniej", "najwyżej". */
@Composable
private fun kindLabel(kind: String): String = when (kind) {
    MacroKinds.LEAST -> stringResource(R.string.profile_kind_least)
    MacroKinds.MOST -> stringResource(R.string.profile_kind_most)
    else -> stringResource(R.string.profile_kind_aim)
}

/**
 * Protein, fat and carbohydrate in grams that stand, whole grams; the body's own bounds are the API's to say, which the
 * fields word as bounds of the body ([standingRefusal]). On keto and low-carb a line says that they keep to no band.
 */
@Composable
private fun StandingGramsFields(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit) {
    val standing = form.standing
    // A bound the API named is said as a bound of the body; anything else as the field says it.
    val protein = marks.refusals.fields[ProfileField.STANDING_PROTEIN]?.let { standingRefusal(ProfileField.STANDING_PROTEIN, it) }
        ?: marks.of(ProfileField.STANDING_PROTEIN)
    val fat = marks.refusals.fields[ProfileField.STANDING_FAT]?.let { standingRefusal(ProfileField.STANDING_FAT, it) }
        ?: marks.of(ProfileField.STANDING_FAT)
    val carbs = marks.of(ProfileField.STANDING_CARBS)
    // Fields line up at their frames where a label takes two lines.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        FormField(standing.protein, { typed -> onEdit { it.copy(standing = it.standing.copy(protein = typed)) } }, stringResource(R.string.profile_split_grams_protein), Modifier.weight(1f), problem = protein, keyboardType = KeyboardType.Number)
        FormField(standing.fat, { typed -> onEdit { it.copy(standing = it.standing.copy(fat = typed)) } }, stringResource(R.string.profile_split_grams_fat), Modifier.weight(1f), problem = fat, keyboardType = KeyboardType.Number)
        FormField(standing.carbs, { typed -> onEdit { it.copy(standing = it.standing.copy(carbs = typed)) } }, stringResource(R.string.profile_split_grams_carbs), Modifier.weight(1f), problem = carbs, keyboardType = KeyboardType.Number)
    }
    // The energy they come to under what this body may have: said of the three together.
    marks.refusals.fields[ProfileField.STANDING]?.let { refusal ->
        Text(
            standingRefusal(ProfileField.STANDING, refusal) ?: stringResource(R.string.refusal_other),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (form.dietType in CARB_CEILING_DIETS) {
        Text(stringResource(R.string.profile_grams_band), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * What the API said of grams that stand it refused, as a bound of the body: the least or the most of protein and the
 * least of fat at this weight and these grams, or the least energy; null for any other refusal, said in the field's
 * own words.
 */
@Composable
private fun standingRefusal(field: ProfileField, refusal: FieldRefusal): String? = when {
    field == ProfileField.STANDING_PROTEIN && refusal is FieldRefusal.TooSmall ->
        stringResource(R.string.profile_grams_protein_least, formatNumber(refusal.least.roundToInt()))
    field == ProfileField.STANDING_PROTEIN && refusal is FieldRefusal.TooBig ->
        stringResource(R.string.profile_grams_protein_most, formatNumber(refusal.most.roundToInt()))
    field == ProfileField.STANDING_FAT && refusal is FieldRefusal.TooSmall ->
        stringResource(R.string.profile_grams_fat_least, formatNumber(refusal.least.roundToInt()))
    field == ProfileField.STANDING && refusal is FieldRefusal.TooSmall ->
        stringResource(R.string.profile_grams_energy_least, formatNumber(refusal.least.roundToInt()))
    else -> null
}

/**
 * A warning when the catalogue has no recipe, or too few, for one of the meals of a diet at a
 * number of meals a day; nothing when it has enough or has not said. It speaks of the catalogue
 * only: a recipe of the account's own can fill a gap, and the planner counts it.
 */
@Composable
internal fun SupplyNote(rules: InstanceRules?, diet: String, mealCount: Int) {
    val found = rules?.supplyOf(diet, mealCount) ?: return
    val name = dietTypeLabel(diet)
    val text = when (found.level) {
        SupplyLevel.ENOUGH -> return
        SupplyLevel.NONE -> found.fewerMeals?.let { fewer -> stringResource(R.string.catalogue_none_fewer, name, mealCount, fewer) }
            ?: stringResource(R.string.catalogue_none, name, mealCount)
        SupplyLevel.THIN -> pluralStringResource(R.plurals.catalogue_thin, found.recipes, found.recipes, name, mealCount)
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
}

/**
 * Allergens, each a chip to tick, under [title] and [hint]: by default those of a profile, which a
 * recipe planned for it never holds.
 */
@Composable
internal fun AllergenChoice(
    selected: Collection<String>,
    onChange: (List<String>) -> Unit,
    enabled: Boolean = true,
    title: String = stringResource(R.string.profile_allergens),
    hint: String = stringResource(R.string.profile_allergens_hint),
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileChoices.ALLERGENS.forEach { allergen ->
                val on = allergen in selected
                FilterChip(
                    selected = on,
                    onClick = { onChange(ProfileChoices.ALLERGENS.filter { if (it == allergen) !on else it in selected }) },
                    label = { Text(allergenLabel(allergen)) },
                    enabled = enabled,
                )
            }
        }
    }
}

/** How often the app nudges to log a weight. */
@Composable
internal fun ReminderField(form: ProfileForm, onEdit: FormEdit) {
    ChoiceField(
        label = stringResource(R.string.profile_reminder),
        options = ProfileChoices.REMINDER_CADENCES,
        selected = form.weightReminderCadence,
        optionLabel = { reminderCadenceLabel(it) },
        onSelect = { chosen -> onEdit { it.copy(weightReminderCadence = chosen) } },
        hint = stringResource(R.string.profile_reminder_hint),
    )
}

/** The reminders to cook ahead and to drink, each with when it comes. */
@Composable
internal fun ReminderChoices(form: ProfileForm, onEdit: FormEdit) {
    // The planner's, out of sight for the diary alone, and kept as it is.
    if (!form.diaryOnly) {
        CheckRow(
            label = stringResource(R.string.profile_cooking_reminders),
            hint = stringResource(R.string.profile_cooking_reminders_hint),
            checked = form.cookingReminders,
            onChange = { ticked -> onEdit { it.copy(cookingReminders = ticked) } },
        )
    }
    // Out of sight while water is not tracked, and kept as it is.
    if (form.waterTracking) {
        CheckRow(
            label = stringResource(R.string.profile_water_reminders),
            hint = stringResource(R.string.profile_water_reminders_hint),
            checked = form.waterReminders,
            onChange = { ticked -> onEdit { it.copy(waterReminders = ticked) } },
        )
    }
}

/** The reminder to write the day down, and the hour of the evening it comes at, where the instance names it. */
@Composable
internal fun DiaryReminderFields(form: ProfileForm, onEdit: FormEdit) {
    CheckRow(
        label = stringResource(R.string.profile_diary_reminders),
        hint = stringResource(R.string.profile_diary_reminders_hint),
        checked = form.diaryReminders,
        onChange = { ticked -> onEdit { it.copy(diaryReminders = ticked) } },
    )
    ChoiceField(
        label = stringResource(R.string.profile_diary_reminder_hour),
        options = DIARY_REMINDER_HOURS,
        selected = form.diaryReminderHour,
        optionLabel = { formatHour(it) },
        onSelect = { chosen -> onEdit { it.copy(diaryReminderHour = chosen) } },
    )
}

/** The name of a limit from labels: `Salt at most`. */
@Composable
internal fun labelLimitName(limit: LabelLimit): String = stringResource(
    when (limit) {
        LabelLimit.SALT_AT_MOST -> R.string.profile_label_limit_salt_at_most
        LabelLimit.FIBER_AT_LEAST -> R.string.profile_label_limit_fiber_at_least
        LabelLimit.SATURATED_FAT_AT_MOST -> R.string.profile_label_limit_saturated_fat_at_most
        LabelLimit.SUGARS_AT_MOST -> R.string.profile_label_limit_sugars_at_most
    },
)

/** The diets whose carbohydrate is a ceiling rather than an aim: choosing one switches on two limits from labels. */
private val CARB_CEILING_DIETS = setOf("low_carb", "keto")

/**
 * What a day of [diet] aims at, in whole per cent of its energy ([split], as the instance says it), that choosing keto
 * or low-carb switches on the limits of fibre and saturated fat where a profile is written ([limitsOn]), and the
 * diet's caution, as the web application says them under the choice.
 */
@Composable
internal fun DietAbout(diet: String, split: MacroSplit?, limitsOn: Boolean, lessFibre: Boolean) {
    val caution = when (diet) {
        "low_carb", "keto" -> R.string.profile_diet_caution_low_carb
        "vegan" -> R.string.profile_diet_caution_vegan
        "high_protein" -> R.string.profile_diet_caution_high_protein
        else -> null
    }
    val switchesOn = limitsOn && diet in CARB_CEILING_DIETS
    if (split == null && caution == null && !switchesOn) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val said = @Composable { text: String ->
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        split?.let {
            said(
                stringResource(
                    when {
                        diet !in CARB_CEILING_DIETS -> R.string.profile_diet_aims
                        // Where the instance counts the diet's carbohydrate less its fibre, its ceiling is of that.
                        lessFibre -> R.string.profile_diet_aims_ceiling_less_fibre
                        else -> R.string.profile_diet_aims_ceiling
                    },
                    it.protein,
                    it.fat,
                    it.carbs,
                ),
            )
        }
        if (switchesOn) said(stringResource(R.string.profile_diet_limits_on))
        caution?.let { said(stringResource(it)) }
        // How the diet's carbohydrate is counted, as the instance counts it: less its fibre, or with it on an instance
        // that does not say it counts so.
        if (diet in CARB_CEILING_DIETS) {
            said(stringResource(if (lessFibre) R.string.profile_diet_counts_less_fibre else R.string.profile_diet_counts_with_fibre))
        }
    }
}

/**
 * The limits from labels a day of a plan or of the diary is noted against: each turned on with its
 * box, and then its grams a day, which start where the line under them says, saturated fat at a
 * tenth of the daily [target] the form's figures come to (null while there are none).
 */
@Composable
internal fun LabelLimitFields(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit, target: Double?) {
    Text(
        stringResource(R.string.profile_label_limits_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LabelLimit.entries.forEach { limit ->
        val typed = form.labels.getValue(limit)
        val name = labelLimitName(limit)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = typed.on,
                    role = Role.Checkbox,
                    onValueChange = { on ->
                        onEdit { it.copy(labels = it.labels + (limit to it.labels.getValue(limit).turned(on, limit.startFor(target)))) }
                    },
                ),
        ) {
            Checkbox(checked = typed.on, onCheckedChange = null)
            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
        }
        if (typed.on) {
            FormField(
                value = typed.grams,
                onValueChange = { grams -> onEdit { it.copy(labels = it.labels + (limit to it.labels.getValue(limit).typed(grams))) } },
                label = name,
                hint = stringResource(R.string.profile_label_limit_unit),
                problem = marks.of(limit.field, whole = false),
                keyboardType = KeyboardType.Decimal,
            )
        }
    }
    Text(
        if (target == null) {
            stringResource(R.string.profile_label_limit_starts_no_target)
        } else {
            stringResource(R.string.profile_label_limit_starts, LabelLimit.SATURATED_FAT_AT_MOST.startFor(target).roundToInt())
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** How often a plan of the profile may repeat itself. */
@Composable
internal fun LimitFields(form: ProfileForm, marks: ProfileMarks, onEdit: FormEdit) {
    val limits = form.limits
    FormField(
        value = limits.consecutiveDays,
        onValueChange = { typed -> onEdit { it.copy(limits = it.limits.copy(consecutiveDays = typed)) } },
        label = stringResource(R.string.profile_max_consecutive_days),
        hint = stringResource(R.string.profile_max_consecutive_days_hint),
        problem = marks.of(ProfileField.CONSECUTIVE_DAYS),
    )
    FormField(
        value = limits.timesPerWeek,
        onValueChange = { typed -> onEdit { it.copy(limits = it.limits.copy(timesPerWeek = typed)) } },
        label = stringResource(R.string.profile_max_times_per_week),
        hint = stringResource(R.string.profile_max_times_per_week_hint),
        problem = marks.of(ProfileField.TIMES_PER_WEEK),
    )
    FormField(
        value = limits.kindPerDay,
        onValueChange = { typed -> onEdit { it.copy(limits = it.limits.copy(kindPerDay = typed)) } },
        label = stringResource(R.string.profile_max_meals_per_day_same_kind),
        optional = true,
        placeholder = stringResource(R.string.profile_no_limit),
        problem = marks.of(ProfileField.KIND_PER_DAY),
    )
    FormField(
        value = limits.kindPerWeek,
        onValueChange = { typed -> onEdit { it.copy(limits = it.limits.copy(kindPerWeek = typed)) } },
        label = stringResource(R.string.profile_max_meals_per_week_same_kind),
        optional = true,
        placeholder = stringResource(R.string.profile_no_limit),
        problem = marks.of(ProfileField.KIND_PER_WEEK),
    )
    Text(
        stringResource(R.string.profile_same_kind_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        stringResource(R.string.profile_same_kind_blocks_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // On the vegan diet most protein comes from one kind: what a limit costs the day's protein.
    if (form.dietType == "vegan") {
        Text(
            stringResource(R.string.profile_same_kind_vegan_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // On the vegetarian diet from three: what strict limits on all of them cost some days' protein.
    if (form.dietType == "vegetarian") {
        Text(
            stringResource(R.string.profile_same_kind_vegetarian_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    KindLimitRows(limits.kindLimits, marks, onEdit)
    FormField(
        value = limits.pantryCoolDown,
        onValueChange = { typed -> onEdit { it.copy(limits = it.limits.copy(pantryCoolDown = typed)) } },
        label = stringResource(R.string.profile_pantry_cool_down),
        hint = stringResource(R.string.profile_pantry_cool_down_hint),
        problem = marks.of(ProfileField.PANTRY_COOL_DOWN),
    )
}

/**
 * The kinds of protein held to numbers of their own: a row for each, with the kind, a number for a
 * day and one for seven days, empty for the profile's own, and a button for another row while a
 * kind is left. A kind another row has is not offered again.
 */
@Composable
private fun KindLimitRows(rows: List<KindLimitTyped>, marks: ProfileMarks, onEdit: FormEdit) {
    val change = { index: Int, edit: (KindLimitTyped) -> KindLimitTyped ->
        onEdit { form -> form.copy(limits = form.limits.copy(kindLimits = form.limits.kindLimits.mapIndexed { at, row -> if (at == index) edit(row) else row })) }
    }
    Text(stringResource(R.string.profile_kind_limits), style = MaterialTheme.typography.titleSmall)
    Text(
        stringResource(R.string.profile_kind_limits_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    rows.forEachIndexed { index, row ->
        Surface(
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ChoiceField(
                    label = stringResource(R.string.profile_kind_limit_kind),
                    options = ProfileChoices.PROTEIN_KINDS.filter { kind -> kind == row.kind || rows.none { it.kind == kind } },
                    selected = row.kind,
                    optionLabel = { proteinKindLabel(it) },
                    onSelect = { kind -> change(index) { it.copy(kind = kind) } },
                )
                FormField(
                    value = row.perDay,
                    onValueChange = { typed -> change(index) { it.copy(perDay = typed) } },
                    label = stringResource(R.string.profile_kind_limit_per_day),
                    optional = true,
                    placeholder = stringResource(R.string.profile_same_as_above),
                    problem = numberProblem(KindPart.DAY in marks.kindNotNumbers[row.kind].orEmpty(), marks.refusals.kinds[row.kind]?.get(KindPart.DAY)),
                )
                FormField(
                    value = row.perWeek,
                    onValueChange = { typed -> change(index) { it.copy(perWeek = typed) } },
                    label = stringResource(R.string.profile_kind_limit_per_week),
                    optional = true,
                    placeholder = stringResource(R.string.profile_same_as_above),
                    problem = numberProblem(KindPart.WEEK in marks.kindNotNumbers[row.kind].orEmpty(), marks.refusals.kinds[row.kind]?.get(KindPart.WEEK)),
                )
                val removing = stringResource(R.string.profile_remove_kind_limit, proteinKindLabel(row.kind))
                TextButton(
                    onClick = { onEdit { form -> form.copy(limits = form.limits.copy(kindLimits = form.limits.kindLimits.filterIndexed { at, _ -> at != index })) } },
                    modifier = Modifier.semantics { contentDescription = removing },
                ) { Text(stringResource(R.string.profile_remove_kind_limit_short)) }
            }
        }
    }
    if (rows.size < ProfileChoices.PROTEIN_KINDS.size) {
        OutlinedButton(
            onClick = {
                onEdit { form ->
                    val kept = form.limits.kindLimits
                    val kind = ProfileChoices.PROTEIN_KINDS.first { kind -> kept.none { it.kind == kind } }
                    form.copy(limits = form.limits.copy(kindLimits = kept + KindLimitTyped(kind)))
                }
            },
            shape = MaterialTheme.shapes.medium,
        ) { Text(stringResource(R.string.profile_add_kind_limit)) }
    }
}

/**
 * What the form's figures come to: the target of a day, maintenance, what the body uses at rest,
 * the grams of protein, fat and carbohydrate, and what stands behind a target that is not simply
 * maintenance less the pace, and that the figures are no medical advice, with the instance's terms
 * that say more. The warnings for somebody under 18 or underweight are the form's own to give, with
 * the box that answers them. What is shown dims while it belongs to figures typed a moment ago;
 * figures the API [refused] wait for the marked fields to be corrected. [withoutTarget] shows only
 * what the body and its activity come to, maintenance and the figure at rest, on a step that asks
 * for no pace yet.
 */
@Composable
internal fun CaloriePreviewCard(
    preview: CaloriePreview?,
    behind: Boolean,
    waiting: Boolean,
    failed: Boolean,
    refused: Boolean,
    /** The instance counts the chosen diet's carbohydrate less its fibre (`InstanceRules.carbsLessFibre`): its target is named so. */
    carbsLessFibre: Boolean,
    modifier: Modifier = Modifier,
    /** The account's weight unit: what a pace comes to is said in it. */
    unit: WeightUnit = WeightUnit.KG,
    withoutTarget: Boolean = false,
) {
    val web = rememberWebPages()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.calorie_preview_title), style = MaterialTheme.typography.titleSmall)
            val c = preview?.calculation
            when {
                c != null && withoutTarget -> Column(Modifier.alpha(if (behind) 0.6f else 1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // A figure that does not fit beside the other goes under it, as with a large font: no word breaks.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column {
                            Text(
                                stringResource(R.string.calorie_preview_maintenance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(kcal(c.maintenance), style = MaterialTheme.typography.headlineSmall)
                        }
                        Column {
                            Text(
                                stringResource(R.string.calorie_preview_at_rest),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(kcal(c.bmr), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    Text(
                        stringResource(R.string.calorie_preview_target_next),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NotAdvice(onTerms = { web.openPublic("terms") })
                }
                c != null -> Column(Modifier.alpha(if (behind) 0.6f else 1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column {
                        Text(
                            stringResource(R.string.calorie_preview_daily_target),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(kcal(c.dailyTarget), style = MaterialTheme.typography.headlineSmall)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Figure(stringResource(R.string.calorie_preview_maintenance), kcal(c.maintenance))
                        Figure(stringResource(R.string.calorie_preview_at_rest), kcal(c.bmr))
                    }
                    // Grams that stand: what they come to, and how far a target typed beside them, or held, stands from it.
                    c.grams?.let { grams ->
                        val difference = when {
                            grams.difference > 0 -> " " + stringResource(R.string.calorie_preview_grams_over, formatNumber(grams.difference))
                            grams.difference < 0 -> " " + stringResource(R.string.calorie_preview_grams_under, formatNumber(-grams.difference))
                            else -> ""
                        }
                        Text(
                            stringResource(R.string.calorie_preview_grams_come, formatNumber(grams.calories)) + difference,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        when {
                            c.goalHeld -> stringResource(R.string.calorie_preview_held)
                            c.dailyDeficit == 0.0 -> stringResource(R.string.calorie_preview_at_maintenance)
                            c.dailyDeficit > 0 -> stringResource(R.string.calorie_preview_under, formatNumber(c.dailyDeficit))
                            else -> stringResource(R.string.calorie_preview_over, formatNumber(-c.dailyDeficit))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(
                            R.string.calorie_preview_macros,
                            formatNumber(c.targetMacros.protein, 3),
                            // Fat as the range a day's moves in as its carbohydrate does inside the band.
                            fatTarget(c.targetMacros.fat, c.targetMacros.fatCeiling),
                            carbsTarget(c.targetMacros.carbs, c.targetMacros.carbsFloor, carbsLessFibre),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (c.customSplitHeld) {
                        Text(
                            stringResource(R.string.calorie_preview_split_held),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    val notes = c.notes(risk = false)
                    if (notes.isNotEmpty()) {
                        WarningBox {
                            notes.forEach { note ->
                                Text(
                                    noteText(note, unit),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (note.strong) FontWeight.Medium else null,
                                    color = if (note.strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    NotAdvice(onTerms = { web.openPublic("terms") })
                }
                // There are figures to work out, and the answer is on its way: nothing is asked of the reader.
                waiting -> {
                    val label = stringResource(R.string.calorie_preview_waiting)
                    Skeleton(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = label })
                }
                else -> Text(
                    stringResource(
                        when {
                            refused -> R.string.calorie_preview_fix_fields
                            failed -> R.string.calorie_preview_failed
                            else -> R.string.calorie_preview_pending
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The target is read out when it changes; the rest is there to be read.
            if (c != null && !behind) {
                val said = stringResource(R.string.calorie_preview_said, formatNumber(c.dailyTarget))
                Text(
                    "",
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = said
                    },
                )
            }
        }
    }
}

@Composable
private fun kcal(value: Double): String = stringResource(R.string.calorie_preview_kcal, formatNumber(value))

/** That the figures are an approximation and no medical advice, with the instance's terms, which say more, as a link. */
@Composable
private fun NotAdvice(onTerms: () -> Unit) {
    val link = stringResource(R.string.calorie_preview_terms)
    val whole = stringResource(R.string.calorie_preview_not_advice, link)
    val linked = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        append(whole)
        val start = whole.indexOf(link)
        if (start >= 0) {
            addLink(
                LinkAnnotation.Clickable(
                    tag = "terms",
                    styles = TextLinkStyles(SpanStyle(color = linked, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline)),
                ) { onTerms() },
                start,
                start + link.length,
            )
        }
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Figure(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
