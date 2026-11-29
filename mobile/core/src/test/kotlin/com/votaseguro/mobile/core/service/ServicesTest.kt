package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.dto.UpdateContactRequest
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.support.FakeAuthApi
import com.votaseguro.mobile.core.support.FakeVoterApi
import com.votaseguro.mobile.core.support.VALID_ID
import com.votaseguro.mobile.core.validation.ContactField
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ServicesTest {

    private val session = Session()
    private val authApi = FakeAuthApi()
    private val voterApi = FakeVoterApi()
    private val authService = AuthService(authApi, session)
    private val profileService = ProfileService(voterApi, session)

    @Test
    fun `voter signs in with national id as a mobile client`() {
        val current = authService.login(" $VALID_ID ", "Voter123!")

        assertEquals(VALID_ID, current.nationalId)
        assertEquals(VALID_ID, authApi.requests.single().username)
        assertEquals("MOBILE", authApi.requests.single().clientType)
    }

    @Test
    fun `a polling officer is also a voter and may use the app`() {
        authApi.roles = listOf("VOTER", "POLLING_OFFICER")

        assertEquals(listOf("VOTER", "POLLING_OFFICER"), authService.login(VALID_ID, "Voter123!").roles)
    }

    @Test
    fun `invalid national id is rejected without calling the service`() {
        assertThrows<InvalidNationalIdException> { authService.login("1712345676", "Voter123!") }
        assertTrue(authApi.requests.isEmpty())
    }

    @Test
    fun `accounts without the voter role cannot use the app and their session is closed`() {
        authApi.roles = listOf("ADMINISTRATOR")

        assertThrows<RoleNotAllowedException> { authService.login(VALID_ID, "Admin123!") }
        assertNull(session.current())
        assertEquals(listOf("login", "logout:jwt"), authApi.calls)
    }

    @Test
    fun `temporary password is changed with the policy checked first`() {
        authApi.mustChangePassword = true
        assertTrue(authService.login(VALID_ID, "Temp-1234").mustChangePassword)

        assertThrows<PasswordMismatchException> { authService.changePassword("Temp-1234", "NuevaClave2026", "Otra") }
        assertThrows<WeakPasswordException> { authService.changePassword("Temp-1234", "corta", "corta") }
        assertTrue(authApi.calls.none { it.startsWith("password") })

        authService.changePassword("Temp-1234", "NuevaClave2026", "NuevaClave2026")

        assertEquals("jwt-changed", session.current()?.accessToken)
        assertEquals(false, session.current()?.mustChangePassword)
    }

    @Test
    fun `logout closes the session on the server even without network`() {
        authService.login(VALID_ID, "Voter123!")
        authApi.failure = ApiException(503, null, null, emptyList(), "t")

        authService.logout()

        assertNull(session.lastKnown())
        assertTrue("logout:jwt" in authApi.calls)
    }

    @Test
    fun `loads profile with the session token`() {
        authService.login(VALID_ID, "Voter123!")

        val profile = profileService.loadProfile()

        assertEquals(12, profile.tableNumber)
        assertEquals(listOf("jwt"), voterApi.tokens)
    }

    @Test
    fun `requires an active session`() {
        assertThrows<NotSignedInException> { profileService.loadProfile() }
    }

    @Test
    fun `expired token is treated as signed out`() {
        val clock = Clock.fixed(Instant.parse("2026-12-01T14:00:00Z"), ZoneOffset.UTC)
        val expiredSession = Session(clock).apply { start("jwt", clock.instant().minusSeconds(1), VALID_ID) }

        assertThrows<NotSignedInException> { ProfileService(voterApi, expiredSession).loadProfile() }
    }

    @Test
    fun `server rejecting the token ends the session`() {
        authService.login(VALID_ID, "Voter123!")
        voterApi.failure = ApiException(401, null, null, emptyList(), "t1")

        assertThrows<NotSignedInException> { profileService.loadProfile() }
        assertNull(session.current())
    }

    @Test
    fun `saves e-mail and phone sending a blank phone as null`() {
        authService.login(VALID_ID, "Voter123!")

        val profile = profileService.updateContact(" maria@mail.com ", "")

        assertEquals(UpdateContactRequest("maria@mail.com", null), voterApi.updates.single())
        assertEquals("maria@mail.com", profile.email)
    }

    @Test
    fun `invalid contact data is not sent`() {
        authService.login(VALID_ID, "Voter123!")

        val error = assertThrows<ContactValidationException> { profileService.updateContact("bad", "") }

        assertNotNull(error.errors[ContactField.EMAIL])
        assertTrue(voterApi.updates.isEmpty())
    }
}
