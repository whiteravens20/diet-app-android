// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.errorMessage

/**
 * What came of a search that gave nothing to pick: that nothing matches ([nothing]), or why it could not be asked and a
 * way to ask it again ([onAgain]). One that failed is not one that found nothing. Nothing while its answer is on the way.
 */
@Composable
fun SearchAnswer(searched: Boolean, failed: Throwable?, onAgain: () -> Unit, nothing: String = stringResource(R.string.pickers_no_matches)) {
    when {
        failed != null -> ReadFailed(failed, onAgain)
        searched -> Text(
            nothing,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.saidByItself(nothing),
        )
    }
}

/** Why a part of a screen could not be read, in the place of what it would hold, and a way to read it again. */
@Composable
fun ReadFailed(failed: Throwable, onAgain: () -> Unit) {
    ErrorLine(errorMessage(failed))
    TextButton(onClick = onAgain) { Text(stringResource(R.string.common_retry)) }
}
