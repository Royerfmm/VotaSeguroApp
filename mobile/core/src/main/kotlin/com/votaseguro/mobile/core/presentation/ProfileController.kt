package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.dto.VoterProfile
import com.votaseguro.mobile.core.service.AuthService
import com.votaseguro.mobile.core.service.ContactValidationException
import com.votaseguro.mobile.core.service.NotSignedInException
import com.votaseguro.mobile.core.service.ProfileService
import com.votaseguro.mobile.core.validation.ContactError
import com.votaseguro.mobile.core.validation.ContactField
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ContactForm(val email: String = "", val phone: String = "") {
    companion object {
        fun from(profile: VoterProfile) = ContactForm(profile.email.orEmpty(), profile.phone.orEmpty())
    }
}

data class ProfileState(
    val loading: Boolean = true,
    val profile: VoterProfile? = null,
    val error: AppError? = null,
    val editing: Boolean = false,
    val form: ContactForm = ContactForm(),
    val fieldErrors: Map<ContactField, ContactError> = emptyMap(),
    val saving: Boolean = false,
    val saved: Boolean = false,
    /** Set when the session ended (expired or signed out); the app goes back to sign in. */
    val signedOut: Boolean = false,
    val sessionExpired: Boolean = false,
)

/**
 * Screen logic of "Mis datos": shows the voter's data, residence and polling place (or "Por asignar") and edits
 * the e-mail and phone.
 */
class ProfileController(
    private val profileService: ProfileService,
    private val authService: AuthService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = mutableState.asStateFlow()

    fun load() {
        mutableState.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                val profile = withContext(ioDispatcher) { profileService.loadProfile() }
                mutableState.update { it.copy(loading = false, profile = profile) }
            } catch (error: Exception) {
                handleFailure(error) { state, appError -> state.copy(loading = false, error = appError) }
            }
        }
    }

    fun startEditing() {
        val profile = state.value.profile ?: return
        mutableState.update {
            it.copy(editing = true, form = ContactForm.from(profile), fieldErrors = emptyMap(), saved = false,
                error = null)
        }
    }

    fun cancelEditing() {
        mutableState.update { it.copy(editing = false, fieldErrors = emptyMap(), error = null) }
    }

    fun onEmailChange(value: String) = updateForm(ContactField.EMAIL) { it.copy(email = value) }

    fun onPhoneChange(value: String) = updateForm(ContactField.PHONE) { it.copy(phone = value) }

    fun save() {
        val form = state.value.form
        if (state.value.saving) {
            return
        }
        mutableState.update { it.copy(saving = true, error = null, fieldErrors = emptyMap()) }
        scope.launch {
            try {
                val profile = withContext(ioDispatcher) {
                    profileService.updateContact(form.email, form.phone)
                }
                mutableState.update { it.copy(saving = false, editing = false, profile = profile, saved = true) }
            } catch (error: ContactValidationException) {
                mutableState.update { it.copy(saving = false, fieldErrors = error.errors) }
            } catch (error: Exception) {
                handleFailure(error) { state, appError ->
                    state.copy(saving = false, error = appError, fieldErrors = serverFieldErrors(error))
                }
            }
        }
    }

    fun dismissSaved() {
        mutableState.update { it.copy(saved = false) }
    }

    /** Signs out here at once; the call to the auth service runs in the background. */
    fun signOut() {
        mutableState.update { it.copy(signedOut = true) }
        scope.launch(ioDispatcher) { authService.logout() }
    }

    private fun updateForm(field: ContactField, change: (ContactForm) -> ContactForm) {
        mutableState.update { it.copy(form = change(it.form), fieldErrors = it.fieldErrors - field, saved = false) }
    }

    private inline fun handleFailure(error: Exception, onError: (ProfileState, AppError) -> ProfileState) {
        if (error is NotSignedInException) {
            mutableState.update { it.copy(loading = false, saving = false, signedOut = true, sessionExpired = true) }
        } else {
            mutableState.update { onError(it, AppError.from(error)) }
        }
    }

    private fun serverFieldErrors(error: Exception): Map<ContactField, ContactError> =
        (error as? ApiException)?.fields.orEmpty()
            .mapNotNull { ContactField.fromApiName(it) }
            .associateWith { ContactError.REJECTED_BY_SERVER }
}
