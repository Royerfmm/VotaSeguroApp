package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.AuthApi
import com.votaseguro.mobile.core.api.dto.ChangePasswordRequest
import com.votaseguro.mobile.core.api.dto.LoginRequest
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.validation.NationalIdValidator
import com.votaseguro.mobile.core.validation.PasswordRules
import java.time.Instant

/**
 * Signs the voter in and out and changes the temporary password. The voter's username is their national id, and
 * only accounts with the VOTER role may use the mobile app (a polling officer is also a voter, so it may too).
 */
class AuthService(
    private val authApi: AuthApi,
    private val session: Session,
    private val deviceLabel: String? = null,
) {

    fun login(nationalId: String, password: String): Session.Current {
        val id = nationalId.trim()
        if (!NationalIdValidator.isValid(id)) {
            throw InvalidNationalIdException()
        }
        val response = authApi.login(LoginRequest(id, password, deviceLabel = deviceLabel))
        if (VOTER_ROLE !in response.roles) {
            closeQuietly(response.accessToken)
            throw RoleNotAllowedException(response.roles)
        }
        session.start(response.accessToken, Instant.parse(response.expiresAt), response.username, response.roles,
            response.mustChangePassword)
        return session.current() ?: throw NotSignedInException()
    }

    /**
     * Replaces the temporary password. The service answers with a new token for the same session.
     */
    fun changePassword(currentPassword: String, newPassword: String, confirmation: String) {
        val current = session.current() ?: throw NotSignedInException()
        if (newPassword != confirmation) {
            throw PasswordMismatchException()
        }
        if (!PasswordRules.isValid(newPassword, current.nationalId)) {
            throw WeakPasswordException()
        }
        val token = authApi.changePassword(current.accessToken, ChangePasswordRequest(currentPassword, newPassword))
        session.replaceToken(token.accessToken, Instant.parse(token.expiresAt), mustChangePassword = false)
    }

    /**
     * Ends the session here and on the auth service, so the voter can sign in again right away. Without network
     * the service ends it after 5 minutes without heartbeat.
     */
    fun logout() {
        val current = session.lastKnown()
        session.end()
        current?.let { closeQuietly(it.accessToken) }
    }

    fun current(): Session.Current? = session.current()

    private fun closeQuietly(token: String) {
        runCatching { authApi.logout(token) }
    }

    companion object {
        const val VOTER_ROLE = "VOTER"
    }
}
