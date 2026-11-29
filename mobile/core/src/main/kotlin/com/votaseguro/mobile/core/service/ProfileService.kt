package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.VoterApi
import com.votaseguro.mobile.core.api.dto.UpdateContactRequest
import com.votaseguro.mobile.core.api.dto.VoterProfile
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.validation.ContactValidator

/**
 * Reads and updates the signed-in voter's own record. If the service rejects the token (401),
 * the session ends so the app goes back to sign in.
 */
class ProfileService(private val voterApi: VoterApi, private val session: Session) {

    fun loadProfile(): VoterProfile = withToken { token -> voterApi.getMe(token) }

    /**
     * Validates and saves the e-mail and phone. A blank phone is sent as null, which clears it.
     */
    fun updateContact(email: String, phone: String): VoterProfile {
        val errors = ContactValidator.validate(email, phone)
        if (errors.isNotEmpty()) {
            throw ContactValidationException(errors)
        }
        val request = UpdateContactRequest(email.trim(), phone.blankToNull())
        return withToken { token -> voterApi.updateMyContact(token, request) }
    }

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

    private fun String.blankToNull(): String? = trim().ifEmpty { null }
}
