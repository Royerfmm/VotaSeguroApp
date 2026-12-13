package com.votaseguro.mobile.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.votaseguro.mobile.core.presentation.HomeController
import com.votaseguro.mobile.core.service.ElectionService

/** Keeps the home screen logic alive across rotations and loads the elections once. */
class HomeViewModel(electionService: ElectionService) : ViewModel() {
    val controller = HomeController(electionService, viewModelScope)

    init {
        controller.load()
    }
}
