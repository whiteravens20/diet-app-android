// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.Expenditure
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import kotlin.math.abs

/**
 * A corrected target the diary and the weights propose, on the dashboard, as the web's card says it:
 * what the body seems to use against what the formula says, and the target that would come of it,
 * to accept or put off. A weight changing too fast to go by says so in the account's [unit], with
 * nothing to decide. Nothing in the other states. [onDecided] is told once a decision is saved, so
 * that the profile's target is read again.
 */
@Composable
fun ExpenditureCard(
    profileId: String,
    unit: WeightUnit,
    onDecided: () -> Unit,
    viewModel: ExpenditureViewModel = hiltViewModel(key = "expenditure-$profileId"),
) {
    LaunchedEffect(profileId) { viewModel.open(profileId) }
    LifecycleResumeEffect(viewModel) {
        viewModel.read()
        onPauseOrDispose {}
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.decided) { if (state.decided > 0) onDecided() }
    val shown = state.expenditure ?: return
    if (shown.tooFast) {
        ExpenditureTooFast(shown, unit)
        return
    }
    if (!shown.proposed) return
    ExpenditureProposal(
        shown = shown,
        deciding = state.deciding,
        failed = state.failed?.let { "${stringResource(R.string.expenditure_act_failed)} ${errorMessage(it)}" },
        onAccept = { viewModel.decide(ExpenditureViewModel.Decision.ACCEPT) },
        onLater = { viewModel.decide(ExpenditureViewModel.Decision.LATER) },
    )
}

/** The card of a proposal [shown], with its two answers; [failed] says why the last one was not saved. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpenditureProposal(shown: Expenditure, deciding: Boolean, failed: String?, onAccept: () -> Unit, onLater: () -> Unit) {
    val correction = shown.correction ?: return
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.expenditure_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            Text(
                stringResource(
                    if (correction > 0) R.string.expenditure_proposed_more else R.string.expenditure_proposed_less,
                    shown.estimate ?: shown.maintenance,
                    abs(correction),
                    shown.targetCorrected ?: shown.target,
                    shown.target,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (shown.held) {
                Text(
                    stringResource(R.string.expenditure_held, shown.targetCorrected ?: shown.target),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (correction < 0) {
                Text(stringResource(R.string.expenditure_caution), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.expenditure_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept, enabled = !deciding) { Text(stringResource(R.string.expenditure_accept)) }
                OutlinedButton(onClick = onLater, enabled = !deciding) { Text(stringResource(R.string.expenditure_later)) }
            }
            failed?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** The card of a weight [shown] changing too fast to go by: by how much a week, in [unit], and that it cannot be judged yet. */
@Composable
internal fun ExpenditureTooFast(shown: Expenditure, unit: WeightUnit) {
    val pace = shown.kgPerWeek ?: return
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.expenditure_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            Text(
                stringResource(
                    if (pace < 0) R.string.expenditure_too_fast_falling else R.string.expenditure_too_fast_rising,
                    held("${formatNumber(unit.shown(abs(pace)), 1)}\u00A0${unit.code}"),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The correction [profileId] keeps, [correction] kcal a day, on its profile, with the way to take it away. */
@Composable
fun KeptCorrection(
    profileId: String,
    correction: Int,
    onDecided: () -> Unit,
    viewModel: ExpenditureViewModel = hiltViewModel(key = "expenditure-kept-$profileId"),
) {
    LaunchedEffect(profileId) { viewModel.open(profileId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.decided) { if (state.decided > 0) onDecided() }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.expenditure_kept, "${if (correction > 0) "+" else "\u2212"}${abs(correction)}"),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = { viewModel.decide(ExpenditureViewModel.Decision.DROP) }, enabled = !state.deciding) {
                Text(stringResource(R.string.expenditure_drop))
            }
            state.failed?.let {
                Text("${stringResource(R.string.expenditure_act_failed)} ${errorMessage(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
