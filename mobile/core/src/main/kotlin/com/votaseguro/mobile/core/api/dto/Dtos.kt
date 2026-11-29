package com.votaseguro.mobile.core.api.dto

import kotlinx.serialization.Serializable

/**
 * Body of POST /v1/auth/login. The mobile app always signs in as client type MOBILE, so the auth service allows
 * one mobile session per voter (the web console and the desktop app have their own).
 */
@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    val clientType: String = "MOBILE",
    val deviceLabel: String? = null,
)

/**
 * Answer of POST /v1/auth/login. [expiresAt] is an ISO-8601 instant. [roles] has every role of the account (a
 * polling officer is also a voter). [mustChangePassword] is true while the account has the temporary password of
 * the welcome e-mail.
 */
@Serializable
data class LoginResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresAt: String,
    val userId: String,
    val username: String,
    val roles: List<String> = emptyList(),
    val sessionId: String? = null,
    val mustChangePassword: Boolean = false,
)

/** A new token for the same session, after a refresh or a password change. */
@Serializable
data class TokenResponse(val accessToken: String, val tokenType: String, val expiresAt: String)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String) {
    override fun toString(): String = "ChangePasswordRequest(***)"
}

@Serializable
data class PollingPlace(
    val code: String,
    val name: String,
    val address: String,
    val canton: String,
    val province: String,
)

/** Where the voter lives (INEC parish code plus streets). */
@Serializable
data class Residence(
    val parishCode: String? = null,
    val mainStreet: String? = null,
    val secondaryStreet: String? = null,
    val houseNumber: String? = null,
    val reference: String? = null,
)

/**
 * The signed-in voter's own record (GET /v1/voters/me). [birthDate] is an ISO date (yyyy-MM-dd). [address] is the
 * residence in one line. [pollingPlace] and [tableNumber] are null until the voter is assigned ("Por asignar").
 */
@Serializable
data class VoterProfile(
    val nationalId: String,
    val firstName: String,
    val lastName: String,
    val birthDate: String,
    val email: String? = null,
    val phone: String? = null,
    val residence: Residence? = null,
    val address: String? = null,
    val facultyCode: String? = null,
    val pollingPlace: PollingPlace? = null,
    val tableNumber: Int? = null,
    val active: Boolean = true,
) {
    val fullName: String get() = "$firstName $lastName"
}

/**
 * Body of PATCH /v1/voters/me: only the e-mail and phone can be changed by the voter. A null e-mail keeps the current
 * one; a null phone clears it. The residence is changed by an administrator.
 */
@Serializable
data class UpdateContactRequest(val email: String?, val phone: String?)
