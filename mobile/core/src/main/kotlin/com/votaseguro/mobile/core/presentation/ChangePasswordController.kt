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

data class ChangePasswordState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmation: String = "",
    val saving: Boolean = false,
    val error: AppError? = null,
    val changed: Boolean = false,
    val signedOut: Boolean = false,
) {
    val canSubmit: Boolean
        get() = currentPassword.isNotEmpty() && newPassword.isNotEmpty() && confirmation.isNotEmpty() && !saving
}

/**
 * Screen logic of the forced password change after the first sign in with the temporary password of the welcome
 * e-mail. Until it succeeds the services answer only the auth endpoints.
 */
class ChangePasswordController(
    private val authService: AuthService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(ChangePasswordState())
    val state: StateFlow<ChangePasswordState> = mutableState.asStateFlow()

    fun onCurrentChange(value: String) = mutableState.update { it.copy(currentPassword = value, error = null) }

    fun onNewChange(value: String) = mutableState.update { it.copy(newPassword = value, error = null) }

    fun onConfirmationChange(value: String) = mutableState.update { it.copy(confirmation = value, error = null) }

    fun submit() {
        val current = state.value
        if (!current.canSubmit) {
            return
        }
        mutableState.update { it.copy(saving = true, error = null) }
        scope.launch {
            try {
                withContext(ioDispatcher) {
                    authService.changePassword(current.currentPassword, current.newPassword, current.confirmation)
                }
                mutableState.value = ChangePasswordState(changed = true)
            } catch (error: Exception) {
                mutableState.update { it.copy(saving = false, error = AppError.from(error)) }
            }
        }
    }

    fun signOut() {
        mutableState.update { it.copy(signedOut = true) }
        scope.launch(ioDispatcher) { authService.logout() }
    }
}
