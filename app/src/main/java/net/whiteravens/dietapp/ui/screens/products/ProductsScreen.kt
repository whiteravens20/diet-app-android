// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.products

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.OwnProduct
import net.whiteravens.dietapp.domain.OwnProductLimits
import net.whiteravens.dietapp.domain.OwnProductState
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.unitName
import net.whiteravens.dietapp.ui.components.menuScroll
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.NamedButton
import net.whiteravens.dietapp.ui.components.OPEN_FOOD_FACTS
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.offProductPage
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.screens.diary.Note
import net.whiteravens.dietapp.ui.screens.diary.plainNumber
import net.whiteravens.dietapp.ui.components.DOT
import java.io.IOException
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.screenPadding

private const val ODBL = "https://opendatacommons.org/licenses/odbl/1-0/"

/** How many products an account holds when the screen says its limits: nine in ten of the most it may hold. */
private const val NEAR_THE_MOST = OwnProductLimits.MOST_HELD * 9 / 10

/**
 * The account's products with a barcode, new to the base or its corrections of the base's: their state,
 * a new one written, one changed, sent to the instance's reviewers, taken back or removed, and the file of
 * what people of the instance added. As the web's page has them; the base itself is searched in the
 * diary's window.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsScreen(onBack: () -> Unit, viewModel: ProductsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val web = rememberWebPages()
    val context = LocalContext.current
    val saveTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { place ->
        place?.let {
            viewModel.saveAdditions { text ->
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(place)?.use { file -> file.write(text.toByteArray()) }
                }
            }
        }
    }

    AppScreen(title = stringResource(R.string.products_title), onBack = onBack, note = stringResource(R.string.products_subhead)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::openNew) { Text(stringResource(R.string.products_add)) }
                    OutlinedButton(onClick = { saveTo.launch("products-added.json") }) { Text(stringResource(R.string.products_file)) }
                }
                // The limits are said once the account comes near the most it may hold.
                if (state.items.size >= NEAR_THE_MOST) {
                    Note(
                        stringResource(
                            R.string.products_limits,
                            formatNumber(OwnProductLimits.MOST_HELD),
                            formatNumber(OwnProductLimits.WRITTEN_A_DAY),
                            formatNumber(OwnProductLimits.SENT_A_DAY),
                        ),
                    )
                }
                if (state.fileSaved) Note(stringResource(R.string.products_file_saved), Modifier.saidByItself())
            }
            state.refused?.takeIf { state.refusedOn == null }?.let { refused ->
                item { ErrorBanner(if (refused is IOException) stringResource(R.string.products_offline) else errorMessage(refused)) }
            }
            when {
                state.loading -> item { Skeleton(Modifier.fillMaxWidth().height(160.dp)) }
                state.failed != null -> item {
                    Column {
                        val failed = state.failed!!
                        ErrorBanner(if (failed is IOException) stringResource(R.string.products_offline) else errorMessage(failed))
                        Button(onClick = viewModel::read, modifier = Modifier.padding(top = 12.dp)) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }
                state.items.isEmpty() -> item {
                    EmptyState(
                        icon = AppIcons.Inventory,
                        title = stringResource(R.string.products_empty_title),
                        description = stringResource(R.string.products_empty_body),
                    )
                }
                else -> items(state.items, key = { it.product.id }) { own -> RowMotion {
                        OwnProductCard(
                            own,
                            state.asking?.takeIf { it.first == own.product.id }?.second,
                            state.busy,
                            state.refused?.takeIf { state.refusedOn == own.product.id },
                            viewModel,
                        )
                    }
                }
            }
            // Where the base comes from and its licence, under the list.
            item {
                Column {
                    Note(stringResource(R.string.products_source))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { web.openOutside(OPEN_FOOD_FACTS) }) { Text(stringResource(R.string.diary_product_source_name)) }
                        TextButton(onClick = { web.openOutside(ODBL) }) { Text(stringResource(R.string.diary_product_source_licence)) }
                    }
                }
            }
        }
    }

    if (state.writing) {
        OwnProductDialog(
            product = state.writingOn,
            code = "",
            onSaved = { viewModel.saved() },
            onDismiss = viewModel::closeWindow,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnProductCard(own: OwnProduct, asking: ProductsViewModel.Ask?, busy: Boolean, refused: Throwable?, viewModel: ProductsViewModel) {
    val product = own.product
    val web = rememberWebPages()
    AppCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(product.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                LabelChip(
                    stringResource(
                        when {
                            product.correction -> R.string.products_state_correction
                            own.state == OwnProductState.SENT -> R.string.products_state_sent
                            own.state == OwnProductState.REJECTED -> R.string.products_state_rejected
                            else -> R.string.products_state_own
                        },
                    ),
                )
            }
            listOfNotNull(product.brand, product.pack, product.code).joinToString(DOT).takeIf { it.isNotEmpty() }?.let { Note(it) }
            val grams = { value: Double? -> value?.let(::plainNumber) ?: "—" }
            Note(
                stringResource(R.string.diary_per_100, formatNumber((product.calories ?: 0.0).roundToInt()), unitName(product.unit)) + DOT +
                    stringResource(R.string.products_macros, grams(product.protein), grams(product.fat), grams(product.carbs)),
            )
            own.reason?.let { reason ->
                Text(stringResource(R.string.products_reason, reason), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (product.doubtful) Text(stringResource(R.string.products_doubtful), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            // A correction stays its author's: the base has the product it corrects.
            product.code?.takeIf { product.correction }?.let { code ->
                Note(stringResource(R.string.products_correction_note))
                TextButton(onClick = { web.openOutside(offProductPage(code)) }) { Text(stringResource(R.string.products_correct_at_off)) }
            }
            // One named action, the change; sending, taking back and removing in the card's menu.
            Row(verticalAlignment = Alignment.CenterVertically) {
                NamedButton(
                    stringResource(R.string.products_edit),
                    stringResource(R.string.plans_action_for, stringResource(R.string.products_edit), product.name),
                    onClick = { viewModel.openOn(own) },
                    enabled = !busy,
                )
                Spacer(Modifier.weight(1f))
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menu = true }, enabled = !busy) {
                        Icon(
                            AppIcons.MoreVert,
                            contentDescription = stringResource(R.string.plans_action_for, stringResource(R.string.products_options), product.name),
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, scrollState = menuScroll(menu)) {
                        if (own.state == OwnProductState.SENT) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.products_withdraw)) },
                                onClick = {
                                    menu = false
                                    viewModel.withdraw(product.id)
                                },
                            )
                        } else if (!product.correction) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.products_send)) },
                                enabled = own.sendable,
                                onClick = {
                                    menu = false
                                    viewModel.ask(product.id, ProductsViewModel.Ask.SEND)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.products_remove)) },
                            onClick = {
                                menu = false
                                viewModel.ask(product.id, ProductsViewModel.Ask.REMOVE)
                            },
                        )
                    }
                }
            }
            refused?.let { ErrorBanner(if (it is IOException) stringResource(R.string.products_offline) else errorMessage(it)) }
            if (!own.sendable && own.state != OwnProductState.SENT && !product.correction) Note(stringResource(R.string.products_send_needs))
            asking?.let { asked ->
                Note(stringResource(if (asked == ProductsViewModel.Ask.SEND) R.string.products_send_note else R.string.products_remove_note))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (asked == ProductsViewModel.Ask.SEND) viewModel.send(product.id) else viewModel.remove(product.id)
                        },
                        enabled = !busy,
                    ) {
                        Text(stringResource(if (asked == ProductsViewModel.Ask.SEND) R.string.products_send_confirm else R.string.products_remove_confirm))
                    }
                    TextButton(onClick = viewModel::notNow) { Text(stringResource(R.string.common_cancel)) }
                }
            }
        }
    }
}
