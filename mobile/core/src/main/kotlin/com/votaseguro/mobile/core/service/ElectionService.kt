package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.ElectionApi
import com.votaseguro.mobile.core.api.dto.Ballot
import com.votaseguro.mobile.core.api.dto.ElectionSummary
import com.votaseguro.mobile.core.session.Session

/**
 * Elections the voter can see (open first, then scheduled by date) and their candidates. If the service rejects
 * the token (401), the session ends so the app goes back to sign in.
 */
class ElectionService(private val electionApi: ElectionApi, private val session: Session) {

    fun currentElections(): List<ElectionSummary> = withToken { token ->
        electionApi.currentElections(token).sortedWith(compareBy({ !it.isOpen }, { it.startsAt }))
    }

    fun ballot(electionId: String): Ballot = withToken { token -> electionApi.ballot(token, electionId) }

    private fun <T> withToken(call: (String) -> T): T {
        val current = session.current() ?: throw NotSignedInException()
        try {
            return call(current.accessToken)
        } catch (ex: ApiException) {
            if (ex.status == 401) {
                session.end()
                throw NotSignedInException()
            }
            throw ex
        }
    }
}
