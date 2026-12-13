package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.api.dto.Ballot
import com.votaseguro.mobile.core.api.dto.ElectionSummary
import com.votaseguro.mobile.core.service.ElectionService
import com.votaseguro.mobile.core.service.NotSignedInException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeState(
    val loading: Boolean = true,
    val elections: List<ElectionSummary> = emptyList(),
    val error: AppError? = null,
    val sessionExpired: Boolean = false,
) {
    /** No open or scheduled election: the home shows only the welcome text. */
    val empty: Boolean get() = !loading && error == null && elections.isEmpty()
}

/**
 * Screen logic of the home: the open and scheduled elections, or a welcome text when there are none.
 */
class HomeController(
    private val electionService: ElectionService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                val elections = withContext(ioDispatcher) { electionService.currentElections() }
                mutableState.update { it.copy(loading = false, elections = elections) }
            } catch (_: NotSignedInException) {
                mutableState.update { it.copy(loading = false, sessionExpired = true) }
            } catch (error: Exception) {
                mutableState.update { it.copy(loading = false, error = AppError.from(error)) }
            }
        }
    }
}

data class BallotState(
    val loading: Boolean = true,
    val ballot: Ballot? = null,
    val error: AppError? = null,
    val sessionExpired: Boolean = false,
)

/**
 * Screen logic of "Candidatos": the ballot of one election, one block per authority with its candidates.
 */
class BallotController(
    private val electionService: ElectionService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(BallotState())
    val state: StateFlow<BallotState> = mutableState.asStateFlow()

    fun load(electionId: String) {
        mutableState.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                val ballot = withContext(ioDispatcher) { electionService.ballot(electionId) }
                mutableState.update { it.copy(loading = false, ballot = ballot) }
            } catch (_: NotSignedInException) {
                mutableState.update { it.copy(loading = false, sessionExpired = true) }
            } catch (error: Exception) {
                mutableState.update { it.copy(loading = false, error = AppError.from(error)) }
            }
        }
    }
}
