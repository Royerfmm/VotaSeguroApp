package com.votaseguro.mobile.ui.password

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.votaseguro.mobile.core.presentation.ChangePasswordController
import com.votaseguro.mobile.core.service.AuthService

/**
 * Keeps the password change screen logic alive across rotations. The logic itself lives in core.
 */
class ChangePasswordViewModel(authService: AuthService) : ViewModel() {
    val controller = ChangePasswordController(authService, viewModelScope)
}
