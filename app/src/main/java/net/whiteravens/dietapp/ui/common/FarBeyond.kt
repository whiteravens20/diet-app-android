// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToLong
import net.whiteravens.dietapp.R

/** A weight as a sentence says it: whole grams below a kilogram, kilograms to a tenth from one. */
@Composable
fun weightLabel(grams: Double): String {
    val whole = grams.roundToLong()
    return if (whole >= 1000) stringResource(R.string.amount_kg, formatNumber(whole / 1000.0, 1))
    else stringResource(R.string.amount_g, formatNumber(whole, 0))
}

/**
 * The question an amount far beyond what it is held against asks before it is kept
 * ([net.whiteravens.dietapp.domain.farBeyond]): what it weighs and what it was held against, in a sentence the caller
 * makes. "Popraw" goes back to the amount, as does dismissing the window; "Zapisz" keeps it as typed.
 */
@Composable
fun FarBeyondDialog(text: String, onChange: () -> Unit, onSave: () -> Unit) {
    AlertDialog(
        onDismissRequest = onChange,
        title = { Text(stringResource(R.string.far_beyond_title)) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.far_beyond_save)) } },
        dismissButton = { TextButton(onClick = onChange) { Text(stringResource(R.string.far_beyond_change)) } },
    )
}
