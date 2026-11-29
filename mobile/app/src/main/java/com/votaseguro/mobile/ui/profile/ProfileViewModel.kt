package com.votaseguro.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.votaseguro.mobile.core.presentation.ProfileController
import com.votaseguro.mobile.core.service.AuthService
import com.votaseguro.mobile.core.service.ProfileService

/**
 * Keeps the "Mis datos" screen logic alive across rotations and loads the profile once.
 */
class ProfileViewModel(profileService: ProfileService, authService: AuthService) : ViewModel() {
    val controller = ProfileController(profileService, authService, viewModelScope)

    init {
        controller.load()
    }
}
