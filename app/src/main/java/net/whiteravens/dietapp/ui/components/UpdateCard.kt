// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.update.UpdateFailure
import net.whiteravens.dietapp.data.update.UpdateStep
import net.whiteravens.dietapp.data.update.VersionFile
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.formatNumber

/**
 * The card of a newer build where the user did not ask for one, on the dashboard and at the sign-in: nothing shows
 * while none is out, or once the user put it off.
 */
@Composable
fun UpdateCard(modifier: Modifier = Modifier, viewModel: UpdateViewModel = hiltViewModel()) {
    val version by viewModel.available.collectAsStateWithLifecycle()
    val shown = version ?: return
    NewerBuildCard(shown, viewModel, stringResource(R.string.update_later), { viewModel.later(shown) }, modifier)
}

/**
 * A newer build of the application, [shown]: what it is, with [note] of it where there is one, and getting it, which
 * downloads it, checks it and hands it to the system, which asks before it installs. Until the phone lets the
 * application install applications, the card says so and opens the system's page for it. [other] names what else may be
 * done, beside getting it, and [onOther] does it. The card stands apart from the others in the theme's primary colour,
 * a frame and a light tint of it, for news, not the amber of a warning; on that tint the primary colour itself is too
 * light for words, so what is not filled is written in the tint's own ink.
 */
@Composable
fun NewerBuildCard(
    shown: VersionFile,
    viewModel: UpdateViewModel,
    other: String,
    onOther: () -> Unit,
    modifier: Modifier = Modifier,
    otherEnabled: Boolean = true,
    note: String? = null,
) {
    val step by viewModel.step.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(viewModel.allowed()) }
    // The allowance is given on the system's page: read again on coming back from it.
    WhenShownAgain { allowed = viewModel.allowed() }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            NewerBuild(shown, note, step, allowed, viewModel) {
                TextButton(
                    onClick = onOther,
                    enabled = otherEnabled,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                ) { Text(other) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewerBuild(
    shown: VersionFile,
    note: String?,
    step: UpdateStep,
    allowed: Boolean,
    viewModel: UpdateViewModel,
    other: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(AppIcons.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(stringResource(R.string.update_available, shown.versionName), style = MaterialTheme.typography.titleMedium)
    }
    val size = stringResource(R.string.update_size, formatNumber(shown.size / 1_048_576.0, 1))
    Text(listOfNotNull(size, note).joinToString(" "), style = MaterialTheme.typography.bodySmall)
    when (val now = step) {
        is UpdateStep.Downloading -> {
            val share = if (now.of > 0) (now.done.toFloat() / now.of).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            Said(stringResource(R.string.update_downloading, (share * 100).toInt()))
        }
        UpdateStep.Checking -> Said(stringResource(R.string.update_checking))
        // The system's question may be left open: getting it again, or later, stays offered.
        UpdateStep.Idle, UpdateStep.Handed, is UpdateStep.Failed -> {
            if (now == UpdateStep.Handed) Said(stringResource(R.string.update_handed))
            if (now is UpdateStep.Failed) {
                Text(
                    failureText(now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (!allowed) Said(stringResource(R.string.update_allow_hint))
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (allowed) {
                    Button(onClick = { viewModel.get(shown) }) { Text(stringResource(R.string.update_get)) }
                } else {
                    Button(onClick = { context.startActivity(viewModel.allowance()) }) { Text(stringResource(R.string.update_allow)) }
                }
                other()
            }
        }
    }
}

@Composable
private fun Said(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun failureText(failed: UpdateStep.Failed): String = when (failed.why) {
    UpdateFailure.NOT_FROM_CHANNEL -> stringResource(R.string.update_failed_channel)
    UpdateFailure.DOWNLOAD -> stringResource(R.string.update_failed_download)
    UpdateFailure.CHECKSUM -> stringResource(R.string.update_failed_checksum)
    UpdateFailure.NOT_OURS -> stringResource(R.string.update_failed_not_ours)
    UpdateFailure.CANCELLED -> stringResource(R.string.update_failed_cancelled)
    UpdateFailure.INSTALL -> stringResource(R.string.update_failed_install, failed.detail.orEmpty())
}
