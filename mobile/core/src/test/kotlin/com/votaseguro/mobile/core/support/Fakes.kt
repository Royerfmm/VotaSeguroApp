package com.votaseguro.mobile.core.support

import com.votaseguro.mobile.core.api.AuthApi
import com.votaseguro.mobile.core.api.HttpClient
import com.votaseguro.mobile.core.api.VoterApi
import com.votaseguro.mobile.core.api.dto.ChangePasswordRequest
import com.votaseguro.mobile.core.api.dto.LoginRequest
import com.votaseguro.mobile.core.api.dto.LoginResponse
import com.votaseguro.mobile.core.api.dto.PollingPlace
import com.votaseguro.mobile.core.api.dto.Residence
import com.votaseguro.mobile.core.api.dto.TokenResponse
import com.votaseguro.mobile.core.api.dto.UpdateContactRequest
import com.votaseguro.mobile.core.api.dto.VoterProfile
import java.time.Instant

const val VALID_ID = "1712345675"

fun voterProfile(email: String? = "maria@example.com", assigned: Boolean = true) = VoterProfile(
    nationalId = VALID_ID,
    firstName = "Maria",
    lastName = "Andrade",
    birthDate = "1990-03-15",
    email = email,
    phone = "0991234567",
    residence = Residence("170150", "Av. Amazonas", "Colon", "N24-10", null),
    address = "Av. Amazonas N24-10 y Colon",
    facultyCode = "FICA",
    pollingPlace = if (assigned) PollingPlace("PP-UIO-001", "Unidad Educativa Central", "Calle 1", "Quito",
        "Pichincha") else null,
    tableNumber = if (assigned) 12 else null,
)

class FakeAuthApi(
    var roles: List<String> = listOf("VOTER"),
    var failure: RuntimeException? = null,
    var mustChangePassword: Boolean = false,
    var expiresInSeconds: Long = 1800,
) : AuthApi(HttpClient(), "http://unused") {
    val requests = mutableListOf<LoginRequest>()
    val calls = mutableListOf<String>()

    override fun login(request: LoginRequest): LoginResponse {
        requests += request
        calls += "login"
        failure?.let { throw it }
        return LoginResponse("jwt", "Bearer", Instant.now().plusSeconds(expiresInSeconds).toString(), "u1",
            request.username, roles, "s1", mustChangePassword)
    }

    override fun heartbeat(token: String) {
        calls += "heartbeat:$token"
        failure?.let { throw it }
    }

    override fun refresh(token: String): TokenResponse {
        calls += "refresh:$token"
        failure?.let { throw it }
        return TokenResponse("jwt-refreshed", "Bearer", Instant.now().plusSeconds(1800).toString())
    }

    override fun changePassword(token: String, request: ChangePasswordRequest): TokenResponse {
        calls += "password:$token"
        failure?.let { throw it }
        return TokenResponse("jwt-changed", "Bearer", Instant.now().plusSeconds(1800).toString())
    }

    override fun logout(token: String) {
        calls += "logout:$token"
        failure?.let { throw it }
    }
}

class FakeVoterApi(var failure: RuntimeException? = null) : VoterApi(HttpClient(), "http://unused") {
    var profile = voterProfile()
    val updates = mutableListOf<UpdateContactRequest>()
    val tokens = mutableListOf<String>()

    override fun getMe(token: String): VoterProfile {
        tokens += token
        failure?.let { throw it }
        return profile
    }

    override fun updateMyContact(token: String, request: UpdateContactRequest): VoterProfile {
        tokens += token
        updates += request
        failure?.let { throw it }
        profile = profile.copy(email = request.email ?: profile.email, phone = request.phone)
        return profile
    }
}
