// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.SecondStepCodeField
import net.whiteravens.dietapp.ui.components.Text

/**
 * Deleting the account, with the words of the web application's settings: what goes with it, the account's [address]
 * typed again and its password, with [twoStep] sign-in on (or once the instance asks for it) a code of the second step as
 * well, then one button. Going back leaves it, as the web's "Cancel" does. The password and the code are kept only while
 * the screen is shown.
 */
@Composable
internal fun AccountDeletionCard(address: String, twoStep: Boolean, viewModel: AccountDeletionViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var typed by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    // A code is typed afresh after a refusal: a right one works once, and the app shows a new one every half minute.
    LaunchedEffect(state.error) { if (state.error != null) code = "" }
    // The instance asking for the code says the account signs in in two steps, whatever the screen knew of it.
    val needsCode = twoStep || state.codeAsked
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.account_delete_what), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.account_delete_type_email),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(R.string.account_delete_email)) },
                placeholder = { Text(address) },
                enabled = !state.deleting,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            PasswordField(password, { password = it }, stringResource(R.string.account_delete_password), sending = state.deleting)
            if (needsCode) SecondStepCodeField(code, { code = it })
            state.error?.let {
                Text(
                    "${stringResource(R.string.account_delete_failed)} ${errorMessage(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { viewModel.delete(typed, address, password, code.takeIf { needsCode }) },
                enabled = !state.deleting && confirms(typed, address) && password.isNotEmpty() && (!needsCode || code.isNotEmpty()),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.deleting) R.string.account_delete_deleting else R.string.account_delete_confirm))
            }
        }
    }
}
