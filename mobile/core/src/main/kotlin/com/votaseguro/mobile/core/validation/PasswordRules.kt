package com.votaseguro.mobile.core.validation

/**
 * Same password policy as the auth service, checked before sending: at least 10 characters with upper case,
 * lower case and a digit, and different from the national id (the username).
 */
object PasswordRules {

    const val MIN_LENGTH = 10

    fun isValid(password: String, username: String): Boolean =
        password.length >= MIN_LENGTH &&
            password.any { it.isUpperCase() } &&
            password.any { it.isLowerCase() } &&
            password.any { it.isDigit() } &&
            !password.equals(username, ignoreCase = true)
}
