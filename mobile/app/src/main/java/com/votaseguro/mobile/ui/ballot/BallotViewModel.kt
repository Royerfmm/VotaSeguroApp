package com.votaseguro.mobile.ui.ballot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.votaseguro.mobile.core.presentation.BallotController
import com.votaseguro.mobile.core.service.ElectionService

/** Loads the candidates of one election once and keeps them across rotations. */
class BallotViewModel(electionService: ElectionService, val electionId: String) : ViewModel() {
    val controller = BallotController(electionService, viewModelScope)

    init {
        controller.load(electionId)
    }
}
