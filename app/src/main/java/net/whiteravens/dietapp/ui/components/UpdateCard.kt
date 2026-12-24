// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material3.OutlinedButton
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
 * while none is out, or for a day once the user put it off.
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
    val autoBlocker = remember { viewModel.autoBlocker() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(AppIcons.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(stringResource(R.string.update_available, shown.versionName), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
    }
    val size = stringResource(R.string.update_size, formatNumber(shown.size / 1_048_576.0, 1))
    Text(listOfNotNull(size, note).joinToString(" "), style = MaterialTheme.typography.bodySmall)
    when (val now = step) {
        is UpdateStep.Downloading -> {
            val share = if (now.of > 0) (now.done.toFloat() / now.of).coerceIn(0f, 1f) else 0f
            // How far it is stands in words under the bar.
            LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).unsaid())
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
            val why = (now as? UpdateStep.Failed)?.why
            when {
                !allowed -> Said(stringResource(R.string.update_allow_hint))
                why == UpdateFailure.AUTO_BLOCKER -> Said(stringResource(R.string.update_auto_blocker_hint))
                why == UpdateFailure.PROTECTION -> Said(stringResource(R.string.update_protection_hint))
                // Said before it stops the update, with no word of its own to the user.
                now == UpdateStep.Idle && autoBlocker != null -> Said(stringResource(R.string.update_auto_blocker_first))
            }
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when {
                    !allowed -> Button(onClick = { context.startActivity(viewModel.allowance()) }) { Text(stringResource(R.string.update_allow)) }
                    why == UpdateFailure.AUTO_BLOCKER -> {
                        // Turned off first: until it is, getting the build again ends the same way.
                        Button(onClick = { context.openAutoBlocker(autoBlocker) }) { Text(stringResource(R.string.update_auto_blocker)) }
                        // Outlined, for a tonal one is of the card's own tint.
                        OutlinedButton(
                            onClick = { viewModel.get() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        ) { Text(stringResource(R.string.update_get)) }
                    }
                    else -> Button(onClick = { viewModel.get() }) { Text(stringResource(R.string.update_get)) }
                }
                other()
            }
        }
    }
}

/** Opens [itsPage], Auto Blocker's own, or, where the phone has none or keeps it to itself, the security settings that list it. */
private fun Context.openAutoBlocker(itsPage: Intent?) {
    listOfNotNull(itsPage, Intent(Settings.ACTION_SECURITY_SETTINGS)).firstOrNull { page -> runCatching { startActivity(page) }.isSuccess }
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
    UpdateFailure.AUTO_BLOCKER -> stringResource(R.string.update_failed_stopped)
    UpdateFailure.PROTECTION -> stringResource(R.string.update_failed_protection)
    UpdateFailure.INSTALL -> stringResource(R.string.update_failed_install, failed.detail.orEmpty())
}
