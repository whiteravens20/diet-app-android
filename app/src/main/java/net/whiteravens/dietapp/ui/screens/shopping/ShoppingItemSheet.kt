// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.FarAmount
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.ui.common.FarBeyondDialog
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.unitName
import net.whiteravens.dietapp.ui.common.weightLabel
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.RowSheet
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.rememberRowSheetState
import net.whiteravens.dietapp.ui.components.segmentColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/**
 * What the sign at the end of a list's row opens: what is at home of it and what was bought, to be put right, and under
 * its name what the list needs of it and what is left to buy, which follows the fields as they are typed in. What is at
 * home starts at what the pantry had when the list was made: a pantry does not know everything in a kitchen. The API
 * keeps one number for everything the user has for a row; the fields are its two parts, and the part that changed is sent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingItemSheet(
    item: ShoppingItem,
    busy: Boolean,
    readOnly: Boolean,
    onChange: (RowChange) -> Unit,
    onClosed: () -> Unit,
    inGrams: Boolean = false,
    onInGrams: (Boolean) -> Unit = {},
) {
    val sheet = rememberRowSheetState(onClosed)
    val locale = LocalConfiguration.current.locales[0]
    // A row counted in pieces that have a weight is typed in grams where the phone was last told so; the API keeps
    // pieces whatever the fields hold.
    val perPiece = item.gramsPerPiece?.takeIf { item.unit == "piece" }
    val grams = perPiece != null && inGrams
    /** What a field shows of [pieces] of the row: whole grams where it is typed in grams. */
    fun shown(pieces: Double, inG: Boolean): String = if (inG && perPiece != null) gramsField(pieces, perPiece) else fieldOf(pieces, locale)
    // The fields as typed, and the box of a purchase by weight, begun anew whenever the server's row changes. What is
    // kept of them while the phone is turned is named by the row as the server has it: a restored state is not checked
    // against what it was begun from, and a row changed elsewhere in the meantime would take its own old fields.
    val server = listOf(item.atHome, item.purchasedQuantity, item.checked, item.boughtLooseOn)
    // The unit the fields hold now: it follows a change of the choice once the fields are turned into it.
    var typedIn by rememberSaveable(item.id, key = "shopping-typed-in:${item.id}") { mutableStateOf(grams) }
    var home by rememberSaveable(item.id, server, key = "shopping-home:${item.id}:$server") {
        mutableStateOf(shown(item.atHome, typedIn))
    }
    var bought by rememberSaveable(item.id, server, key = "shopping-bought:${item.id}:$server") {
        mutableStateOf(shown(boughtOf(item), typedIn))
    }
    // What the server has is shown in the new unit; a number typed and not saved stays as typed, now in the new unit,
    // for it was typed in the unit that was wrong for it: 250 typed for grams in a row of handfuls stays 250, in grams.
    LaunchedEffect(grams) {
        if (typedIn != grams) {
            if (home == shown(item.atHome, typedIn)) home = shown(item.atHome, grams)
            if (bought == shown(boughtOf(item), typedIn)) bought = shown(boughtOf(item), grams)
            typedIn = grams
        }
    }
    var loose by rememberSaveable(item.id, server, key = "shopping-loose:${item.id}:$server") {
        mutableStateOf(item.boughtLooseOn != null)
    }
    /** What a field says of an amount the server has as [kept]. */
    fun amountIn(field: String, kept: Double): Double = keptOrTyped(field, shown(kept, typedIn), kept, perPiece.takeIf { typedIn })
    val homeNow = amountIn(home, item.atHome)
    val boughtNow = amountIn(bought, boughtOf(item))
    val pending = rowChange(item, homeNow, boughtNow, loose)
    // A change that would keep an amount far beyond what the row is for, asked about before it goes, with those amounts.
    var asking by remember(item.id) { mutableStateOf<Pair<RowChange, Map<RowField, FarAmount>>?>(null) }
    // The field "Popraw" goes back to, once the question is gone.
    var fixing by remember(item.id) { mutableStateOf<RowField?>(null) }
    val homeFocus = remember { FocusRequester() }
    val boughtFocus = remember { FocusRequester() }
    LaunchedEffect(fixing) {
        val field = fixing ?: return@LaunchedEffect
        runCatching { (if (field == RowField.HOME) homeFocus else boughtFocus).requestFocus() }
        fixing = null
    }
    /** An amount of the row in the unit the fields are typed in. */
    @Composable
    fun inTheirUnit(pieces: Double): String =
        if (typedIn && perPiece != null) amountLabel((pieces * perPiece).roundToLong().toDouble(), "g") else amountLabel(pieces, item.displayUnit)

    RowSheet(
        sheet,
        item.name,
        under = {
            Text(
                stringResource(R.string.shopping_needed_and_left, inTheirUnit(item.totalQuantity), inTheirUnit(remainingOf(item, homeNow, boughtNow))),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        save = {
            Button(
                onClick = {
                    val far = farAmounts(item, pending, homeNow, boughtNow)
                    if (far.isEmpty()) sheet.done { onChange(pending) } else asking = pending to far
                },
                enabled = !readOnly && !busy && !pending.isEmpty,
            ) { Text(stringResource(R.string.common_save)) }
        },
    ) {
        // Pieces that have a weight are typed in them or in grams, as the phone was last told.
        if (perPiece != null) {
            SingleChoiceSegmentedButtonRow {
                listOf(false, true).forEachIndexed { index, inG ->
                    SegmentedButton(
                        selected = grams == inG,
                        onClick = { onInGrams(inG) },
                        enabled = !readOnly && !busy,
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        colors = segmentColors(),
                    ) { Text(unitName(if (inG) "g" else item.displayUnit)) }
                }
            }
        }
        AmountField(
            stringResource(R.string.shopping_at_home_field),
            home,
            if (typedIn) "g" else item.displayUnit,
            besideOf(homeNow, typedIn, perPiece, item.displayUnit),
            enabled = !readOnly && !busy,
            modifier = Modifier.focusRequester(homeFocus),
        ) { home = it }
        AmountField(
            stringResource(R.string.shopping_bought_field),
            bought,
            if (typedIn) "g" else item.displayUnit,
            besideOf(boughtNow, typedIn, perPiece, item.displayUnit),
            enabled = !readOnly && !busy,
            modifier = Modifier.focusRequester(boughtFocus),
        ) { bought = it }
        // Fresh meat or fish sold in packs, bought by weight this time: the plan says what to freeze of it.
        if (item.byWeight) {
            CheckRow(
                label = stringResource(R.string.shopping_bought_loose_box),
                hint = stringResource(R.string.shopping_bought_loose_hint),
                checked = loose,
                enabled = !readOnly && !busy,
            ) { loose = it }
        }
    }
    asking?.let { (change, far) ->
        val need = amountLabel(item.totalQuantity, item.displayUnit, item.gramsOf(item.totalQuantity))
        FarBeyondDialog(
            text = far.values.map { amount ->
                stringResource(R.string.far_beyond_need, amountLabel(amount.amount, item.displayUnit), weightLabel(amount.grams), need)
            }.joinToString(" "),
            // Back to the first field asked about.
            onChange = {
                asking = null
                fixing = far.keys.first()
            },
            onSave = {
                asking = null
                sheet.done { onChange(change) }
            },
        )
    }
}

/**
 * Beside a field of a row counted in pieces that have a weight: what its [pieces] weigh, "7500 g", or, typed in grams,
 * how many pieces they come to, "≈ 8,3 garści". Nothing for a row of another kind or an empty field.
 */
@Composable
private fun besideOf(pieces: Double, inGrams: Boolean, perPiece: Double?, unit: String): String? = when {
    perPiece == null || pieces <= 0.0 -> null
    inGrams -> "≈ ${amountLabel((pieces * 10).roundToLong() / 10.0, unit)}"
    else -> stringResource(R.string.amount_g, formatNumber(pieces * perPiece, 0))
}

/**
 * A field of a row's amount, in [unit], with [beside] after the unit where there is something to say beside it; a
 * number under nothing is not taken, an empty field is.
 */
@Composable
private fun AmountField(
    label: String,
    value: String,
    unit: String,
    beside: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onValue: (String) -> Unit,
) {
    val named = unitName(unit)
    val suffix = if (beside == null) named else stringResource(R.string.amount_with_grams, named, beside)
    OutlinedField(
        value = value,
        onValueChange = onValue,
        accept = { typedNow -> typedNow.takeIf { it.isBlank() || it.trim().replace(',', '.').toDoubleOrNull()?.let { amount -> amount >= 0 } == true } },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

/** A field's text for an amount: empty for none, the number in the language's own way otherwise, without grouping. */
private fun fieldOf(amount: Double, locale: Locale): String =
    if (amount <= 0.0) "" else NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(amount)
