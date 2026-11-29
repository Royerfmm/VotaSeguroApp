package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.service.AuthService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoginState(
    val nationalId: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: AppError? = null,
    val signedIn: Boolean = false,
    /** True when the account still has the temporary password: the app shows the password change first. */
    val mustChangePassword: Boolean = false,
) {
    val canSubmit: Boolean get() = nationalId.length == 10 && password.isNotEmpty() && !loading
}

/**
 * Screen logic of the sign-in screen, independent of Android so it can be unit tested.
 */
class LoginController(
    private val authService: AuthService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = mutableState.asStateFlow()

    fun onNationalIdChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(10)
        mutableState.update { it.copy(nationalId = digits, error = null) }
    }

    fun onPasswordChange(value: String) {
        mutableState.update { it.copy(password = value, error = null) }
    }

    /**
     * Shows a message on the empty form, for example after the session expired.
     */
    fun showError(error: AppError) {
        mutableState.update { it.copy(error = error) }
    }

    fun submit() {
        val current = state.value
        if (!current.canSubmit) {
            return
        }
        mutableState.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                val session = withContext(ioDispatcher) { authService.login(current.nationalId, current.password) }
                mutableState.update {
                    it.copy(loading = false, password = "", signedIn = true,
                        mustChangePassword = session.mustChangePassword)
                }
            } catch (error: Exception) {
                mutableState.update { it.copy(loading = false, password = "", error = AppError.from(error)) }
            }
        }
    }

    /**
     * Called after navigating away, so coming back shows a clean form.
     */
    fun reset() {
        mutableState.value = LoginState()
    }
}
