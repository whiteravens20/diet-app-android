// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.formatDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A field that shows a day, none where [day] is null, and opens a calendar to choose another, of the
 * years [years], and not after [latest] where one is named; [hint] under it, as other fields say theirs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    day: LocalDate?,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    years: IntRange = DatePickerDefaults.YearRange,
    latest: LocalDate? = null,
    optional: Boolean = false,
    hint: String? = null,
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
            supportingText = hint?.let { { Text(it) } },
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
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.common_choose_day)) { picking = true }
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
