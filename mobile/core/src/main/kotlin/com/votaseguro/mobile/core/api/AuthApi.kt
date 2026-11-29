package com.votaseguro.mobile.core.api

import com.votaseguro.mobile.core.api.dto.ChangePasswordRequest
import com.votaseguro.mobile.core.api.dto.LoginRequest
import com.votaseguro.mobile.core.api.dto.LoginResponse
import com.votaseguro.mobile.core.api.dto.TokenResponse

/**
 * Calls to the auth service through the API gateway.
 */
open class AuthApi(private val http: HttpClient, baseUrl: String) {

    private val base = baseUrl.trimEnd('/') + "/v1/auth"

    open fun login(request: LoginRequest): LoginResponse =
        http.post("$base/login", null, request, LoginRequest.serializer(), LoginResponse.serializer())

    open fun heartbeat(token: String) {
        http.postEmpty<Unit>("$base/sessions/current/heartbeat", token, null)
    }

    open fun refresh(token: String): TokenResponse =
        http.postEmpty("$base/sessions/current/refresh", token, TokenResponse.serializer())!!

    open fun changePassword(token: String, request: ChangePasswordRequest): TokenResponse =
        http.post("$base/password", token, request, ChangePasswordRequest.serializer(), TokenResponse.serializer())

    open fun logout(token: String) {
        http.postEmpty<Unit>("$base/logout", token, null)
    }
}
