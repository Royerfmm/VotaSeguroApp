package com.votaseguro.mobile.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.votaseguro.mobile.core.presentation.LoginController
import com.votaseguro.mobile.core.service.AuthService

/**
 * Keeps the sign-in screen logic alive across rotations. The logic itself lives in core.
 */
class LoginViewModel(authService: AuthService) : ViewModel() {
    val controller = LoginController(authService, viewModelScope)
}
