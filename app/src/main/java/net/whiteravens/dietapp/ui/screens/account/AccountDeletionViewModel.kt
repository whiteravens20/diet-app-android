// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.account

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.AuthRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import net.whiteravens.dietapp.di.ApplicationScope
import net.whiteravens.dietapp.ui.common.attempt
import javax.inject.Inject

/** Whether [typed] is the account's [address], as the web application compares them: the spaces around it and case aside. */
internal fun confirms(typed: String, address: String): Boolean = typed.trim().equals(address, ignoreCase = true)

/**
 * Deletes the account, as the web application's settings do: once its address is typed again, for its password, and
 * with two-step sign-in on for a code of the second step as well. The account and everything it holds go from the
 * instance, then what the phone keeps of it ([AuthRepository.leave]), and the gate in front of the screens shows the
 * sign-in.
 */
@HiltViewModel
class AccountDeletionViewModel @Inject constructor(
    private val users: UserRepository,
    private val auth: AuthRepository,
    @ApplicationScope private val application: CoroutineScope,
) : ViewModel() {
    /**
     * Where [codeAsked], the instance refused a deletion for want of a code of the second step: the account signs in in
     * two steps though the screen did not know it (its state did not come, or two-step sign-in was switched on since).
     */
    data class UiState(val deleting: Boolean = false, val error: Throwable? = null, val codeAsked: Boolean = false)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /**
     * Deletes the account whose address is [address], where [typed] is that address and a [password] is given, and a
     * [code] where the account signs in in two steps (null where it does not). It runs in the application's scope: the
     * session's end takes this screen away, and what the phone keeps goes all the same.
     */
    fun delete(typed: String, address: String, password: String, code: String? = null) {
        if (_state.value.deleting || !confirms(typed, address) || password.isEmpty() || code?.isEmpty() == true) return
        val asked = _state.value.codeAsked
        _state.value = UiState(deleting = true, codeAsked = asked)
        application.launch(Dispatchers.Main.immediate) {
            attempt { users.deleteAccount(password, code) }
                .onSuccess { auth.leave() }
                .onFailure { e ->
                    val forCode = e is ApiException && e.code == "SECOND_FACTOR_CODE_REQUIRED"
                    _state.value = UiState(error = e, codeAsked = asked || forCode)
                }
        }
    }
}
