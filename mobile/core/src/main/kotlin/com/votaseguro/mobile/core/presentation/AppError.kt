package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.ConnectionException
import com.votaseguro.mobile.core.service.InvalidNationalIdException
import com.votaseguro.mobile.core.service.NotSignedInException
import com.votaseguro.mobile.core.service.PasswordMismatchException
import com.votaseguro.mobile.core.service.RoleNotAllowedException
import com.votaseguro.mobile.core.service.WeakPasswordException

/**
 * An error ready to be shown. The app turns [kind] (and, for service errors, [code] or [status])
 * into Spanish text; [transactionId] is shown so support can find the request in the logs.
 */
data class AppError(
    val kind: Kind,
    val code: String? = null,
    val status: Int? = null,
    val transactionId: String? = null,
) {
    enum class Kind {
        INVALID_NATIONAL_ID,
        ROLE_NOT_ALLOWED,
        SESSION_EXPIRED,
        WEAK_PASSWORD,
        PASSWORD_MISMATCH,
        CONNECTION,
        SERVICE,
        UNEXPECTED,
    }

    companion object {
        fun from(error: Throwable): AppError = when (error) {
            is InvalidNationalIdException -> AppError(Kind.INVALID_NATIONAL_ID)
            is RoleNotAllowedException -> AppError(Kind.ROLE_NOT_ALLOWED)
            is NotSignedInException -> AppError(Kind.SESSION_EXPIRED)
            is WeakPasswordException -> AppError(Kind.WEAK_PASSWORD)
            is PasswordMismatchException -> AppError(Kind.PASSWORD_MISMATCH)
            is ConnectionException -> AppError(Kind.CONNECTION)
            is ApiException -> AppError(Kind.SERVICE, error.code, error.status, error.transactionId)
            else -> AppError(Kind.UNEXPECTED)
        }
    }
}
