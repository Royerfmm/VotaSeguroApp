package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.ConnectionException
import com.votaseguro.mobile.core.service.AuthService
import com.votaseguro.mobile.core.service.ProfileService
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.support.FakeAuthApi
import com.votaseguro.mobile.core.support.FakeVoterApi
import com.votaseguro.mobile.core.support.VALID_ID
import com.votaseguro.mobile.core.support.voterProfile
import com.votaseguro.mobile.core.validation.ContactError
import com.votaseguro.mobile.core.validation.ContactField
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ControllersTest {

    private val dispatcher = StandardTestDispatcher()
    private val session = Session()
    private val authApi = FakeAuthApi()
    private val voterApi = FakeVoterApi()
    private val authService = AuthService(authApi, session)

    private fun TestScope.loginController() = LoginController(authService, this, dispatcher)

    private fun TestScope.profileController() =
        ProfileController(ProfileService(voterApi, session), authService, this, dispatcher)

    @Test
    fun `login keeps only ten digits and signs in`() = runTest(dispatcher) {
        val controller = loginController()
        controller.onNationalIdChange("17-1234-5675-99")
        controller.onPasswordChange("Voter123!")

        assertEquals(VALID_ID, controller.state.value.nationalId)
        controller.submit()
        assertTrue(controller.state.value.loading)
        advanceUntilIdle()

        assertTrue(controller.state.value.signedIn)
        assertEquals("", controller.state.value.password)
    }

    @Test
    fun `login shows service error code`() = runTest(dispatcher) {
        authApi.failure = ApiException(401, "INVALID_CREDENTIALS", null, emptyList(), "t1")
        val controller = loginController()
        controller.onNationalIdChange(VALID_ID)
        controller.onPasswordChange("wrong")

        controller.submit()
        advanceUntilIdle()

        assertEquals(AppError(AppError.Kind.SERVICE, "INVALID_CREDENTIALS", 401, "t1"), controller.state.value.error)
        assertFalse(controller.state.value.signedIn)
    }

    @Test
    fun `login reports staff accounts and connection problems`() = runTest(dispatcher) {
        val controller = loginController()
        controller.onNationalIdChange(VALID_ID)
        controller.onPasswordChange("x")

        authApi.roles = listOf("ADMINISTRATOR")
        controller.submit()
        advanceUntilIdle()
        assertEquals(AppError.Kind.ROLE_NOT_ALLOWED, controller.state.value.error?.kind)

        authApi.failure = ConnectionException(IOException("down"))
        controller.onPasswordChange("x")
        controller.submit()
        advanceUntilIdle()
        assertEquals(AppError.Kind.CONNECTION, controller.state.value.error?.kind)
    }

    @Test
    fun `login tells the app when the temporary password must be changed`() = runTest(dispatcher) {
        authApi.mustChangePassword = true
        val controller = loginController()
        controller.onNationalIdChange(VALID_ID)
        controller.onPasswordChange("Temp-1234")

        controller.submit()
        advanceUntilIdle()

        assertTrue(controller.state.value.signedIn)
        assertTrue(controller.state.value.mustChangePassword)
    }

    @Test
    fun `password change succeeds or shows why it failed`() = runTest(dispatcher) {
        authApi.mustChangePassword = true
        authService.login(VALID_ID, "Temp-1234")
        val controller = ChangePasswordController(authService, this, dispatcher)
        controller.onCurrentChange("Temp-1234")
        controller.onNewChange("corta")
        controller.onConfirmationChange("corta")

        controller.submit()
        advanceUntilIdle()
        assertEquals(AppError.Kind.WEAK_PASSWORD, controller.state.value.error?.kind)

        controller.onNewChange("NuevaClave2026")
        controller.onConfirmationChange("NuevaClave2026")
        controller.submit()
        advanceUntilIdle()
        assertTrue(controller.state.value.changed)
        assertFalse(session.current()!!.mustChangePassword)
    }

    @Test
    fun `profile shows to be assigned when there is no polling place yet`() = runTest(dispatcher) {
        voterApi.profile = voterProfile(assigned = false)
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()

        controller.load()
        advanceUntilIdle()

        assertNull(controller.state.value.profile?.pollingPlace)
        assertEquals("Av. Amazonas N24-10 y Colon", controller.state.value.profile?.address)
    }

    @Test
    fun `profile loads voter data and polling place`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()

        controller.load()
        advanceUntilIdle()

        val state = controller.state.value
        assertFalse(state.loading)
        assertEquals("Unidad Educativa Central", state.profile?.pollingPlace?.name)
        assertEquals(12, state.profile?.tableNumber)
    }

    @Test
    fun `editing contact saves and leaves edit mode`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()
        controller.load()
        advanceUntilIdle()

        controller.startEditing()
        assertEquals("maria@example.com", controller.state.value.form.email)
        controller.onPhoneChange("+593987654321")
        controller.save()
        advanceUntilIdle()

        val state = controller.state.value
        assertFalse(state.editing)
        assertTrue(state.saved)
        assertEquals("+593987654321", state.profile?.phone)
    }

    @Test
    fun `invalid form stays in edit mode with field errors`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()
        controller.load()
        advanceUntilIdle()
        controller.startEditing()
        controller.onEmailChange("maria@")

        controller.save()
        advanceUntilIdle()

        assertTrue(controller.state.value.editing)
        assertEquals(mapOf(ContactField.EMAIL to ContactError.INVALID_EMAIL), controller.state.value.fieldErrors)

        controller.onEmailChange("maria@example.com")
        assertTrue(controller.state.value.fieldErrors.isEmpty())
    }

    @Test
    fun `server validation marks the rejected field`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()
        controller.load()
        advanceUntilIdle()
        controller.startEditing()
        voterApi.failure = ApiException(400, "VALIDATION_FAILED", null, listOf("phone"), "t2")

        controller.save()
        advanceUntilIdle()

        assertEquals(mapOf(ContactField.PHONE to ContactError.REJECTED_BY_SERVER), controller.state.value.fieldErrors)
        assertEquals("VALIDATION_FAILED", controller.state.value.error?.code)
    }

    @Test
    fun `expired session sends the voter back to sign in`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        voterApi.failure = ApiException(401, null, null, emptyList(), "t3")
        val controller = profileController()

        controller.load()
        advanceUntilIdle()

        assertTrue(controller.state.value.signedOut)
        assertTrue(controller.state.value.sessionExpired)
        assertNull(session.current())
    }

    @Test
    fun `sign out ends the session`() = runTest(dispatcher) {
        authService.login(VALID_ID, "Voter123!")
        val controller = profileController()

        controller.signOut()
        advanceUntilIdle()

        assertTrue(controller.state.value.signedOut)
        assertFalse(controller.state.value.sessionExpired)
        assertNull(session.current())
        assertTrue("logout:jwt" in authApi.calls)
    }
}
