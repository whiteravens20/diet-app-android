// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.common.hearsPresses
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The room a day takes with the button that takes it away beside it. */
internal val DAY_AND_CLEAR = FieldRow(290.dp)

/**
 * A field that shows a day, none where [day] is null, and opens a calendar to choose another, of the
 * years [years], and not after [latest] where one is named. One that may stay empty has [onClear], which
 * takes the day away again: a button in line with the field's frame where both fit at the font's size, and
 * under the field where not, as the end of the day would be cut. [hint] stands right under the field, as under others.
 */
@Composable
fun DateField(
    label: String,
    day: LocalDate?,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    years: IntRange = DatePickerDefaults.YearRange,
    latest: LocalDate? = null,
    enabled: Boolean = true,
    hint: String? = null,
    onClear: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier) {
        val beside = holds(DAY_AND_CLEAR)
        Column {
            // The label stands above the frame, which is as high as the button: at their feet the two are in line.
            Row(horizontalArrangement = Arrangement.spacedBy(FIELD_GAP), verticalAlignment = Alignment.Bottom) {
                Day(label, day, onPick, Modifier.weight(1f), years, latest, enabled, optional = onClear != null)
                if (day != null && onClear != null && beside) Clear(onClear, enabled)
            }
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp),
                )
            }
            if (day != null && onClear != null && !beside) Clear(onClear, enabled, Modifier.padding(top = FIELD_GAP))
        }
    }
}

@Composable
private fun Clear(onClear: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) =
    TextButton(onClick = onClear, enabled = enabled, modifier = modifier) { Text(stringResource(R.string.common_clear)) }

/** The field itself, and the calendar it opens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Day(
    label: String,
    day: LocalDate?,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier,
    years: IntRange,
    latest: LocalDate?,
    enabled: Boolean,
    optional: Boolean,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val shown = day?.let { formatDate(it.toString()) }
    val optionalWord = stringResource(R.string.common_optional)
    Box(modifier) {
        OutlinedField(
            value = shown.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            trailingIcon = { Icon(AppIcons.DateRange, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            optional = optional,
            modifier = Modifier.fillMaxWidth(),
        )
        // What takes the press lies over the whole field, and a screen reader finds nothing under it: it says what the field shows.
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = stringResource(R.string.common_choose_day)) { picking = true }
                .semantics {
                    contentDescription = listOfNotNull(label, shown).joinToString()
                    if (optional) stateDescription = optionalWord
                },
        )
    }

    if (picking) {
        // The picker counts days in UTC: a day made into a moment there, and back, is the same day.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (day ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = years,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    latest == null || !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(latest)
            },
        )
        DatePickerDialog(
            modifier = Modifier.hearsPresses(),
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let { millis -> onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()) }
                        picking = false
                    },
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel)) } },
        ) { DatePicker(state = picker) }
    }
}
