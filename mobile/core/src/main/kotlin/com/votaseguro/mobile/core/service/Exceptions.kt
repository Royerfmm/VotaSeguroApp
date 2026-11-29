package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.validation.ContactError
import com.votaseguro.mobile.core.validation.ContactField

/** The typed national id is not a valid Ecuadorian cedula; nothing was sent. */
class InvalidNationalIdException : RuntimeException("Invalid national id")

/** The account exists but is not a voter account. The mobile app is only for voters. */
class RoleNotAllowedException(val roles: List<String>) : RuntimeException("Roles not allowed: $roles")

/** There is no active session, or the token expired. */
class NotSignedInException : RuntimeException("Not signed in")

/** The contact form has mistakes; nothing was sent. */
class ContactValidationException(val errors: Map<ContactField, ContactError>) :
    RuntimeException("Invalid contact data: ${errors.keys}")

/** The new password breaks the password policy; nothing was sent. */
class WeakPasswordException : RuntimeException("The new password does not meet the password policy")

/** The new password and its confirmation differ; nothing was sent. */
class PasswordMismatchException : RuntimeException("The passwords do not match")
