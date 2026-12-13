package com.votaseguro.mobile.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.votaseguro.mobile.R
import com.votaseguro.mobile.core.presentation.AppError
import com.votaseguro.mobile.core.validation.ContactError

/**
 * Spanish message for an error: first by the service's stable code, then by HTTP status.
 */
@Composable
fun errorMessage(error: AppError): String {
    val message = when (error.kind) {
        AppError.Kind.INVALID_NATIONAL_ID -> stringResource(R.string.error_invalid_national_id)
        AppError.Kind.ROLE_NOT_ALLOWED -> stringResource(R.string.error_role_not_allowed)
        AppError.Kind.SESSION_EXPIRED -> stringResource(R.string.error_session_expired)
        AppError.Kind.WEAK_PASSWORD -> stringResource(R.string.error_code_weak_password)
        AppError.Kind.PASSWORD_MISMATCH -> stringResource(R.string.error_password_mismatch)
        AppError.Kind.CONNECTION -> stringResource(R.string.error_connection)
        AppError.Kind.UNEXPECTED -> stringResource(R.string.error_unexpected)
        AppError.Kind.SERVICE -> stringResource(serviceMessage(error))
    }
    val transactionId = error.transactionId ?: return message
    return message + "\n" + stringResource(R.string.error_transaction_id, transactionId)
}

private fun serviceMessage(error: AppError): Int = when (error.code) {
    "INVALID_CREDENTIALS" -> R.string.error_code_invalid_credentials
    "VALIDATION_FAILED" -> R.string.error_code_validation_failed
    "MALFORMED_REQUEST" -> R.string.error_code_malformed_request
    "VOTER_NOT_FOUND" -> R.string.error_code_voter_not_found
    "SESSION_ALREADY_ACTIVE" -> R.string.error_code_session_already_active
    "SESSION_ENDED" -> R.string.error_session_expired
    "PASSWORD_CHANGE_REQUIRED" -> R.string.error_code_password_change_required
    "WEAK_PASSWORD" -> R.string.error_code_weak_password
    "INVALID_CURRENT_PASSWORD" -> R.string.error_code_invalid_current_password
    "RATE_LIMITED" -> R.string.error_code_rate_limited
    "BALLOT_NOT_PUBLISHED" -> R.string.error_code_ballot_not_published
    "ELECTION_NOT_FOUND" -> R.string.error_code_election_not_found
    "SERVICE_UNAVAILABLE" -> R.string.error_status_500
    else -> when (error.status) {
        401 -> R.string.error_status_401
        403 -> R.string.error_status_403
        404 -> R.string.error_status_404
        else -> R.string.error_status_500
    }
}

@Composable
fun fieldErrorMessage(error: ContactError): String = stringResource(
    when (error) {
        ContactError.EMAIL_REQUIRED -> R.string.field_email_required
        ContactError.INVALID_EMAIL -> R.string.field_invalid_email
        ContactError.INVALID_PHONE -> R.string.field_invalid_phone
        ContactError.REJECTED_BY_SERVER -> R.string.field_rejected
    },
)
