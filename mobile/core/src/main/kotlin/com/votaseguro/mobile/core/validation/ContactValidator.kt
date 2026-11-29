package com.votaseguro.mobile.core.validation

/**
 * Checks the contact form with the same rules as the voter-registry service, so the voter sees
 * mistakes before anything is sent.
 */
object ContactValidator {

    const val MAX_EMAIL = 150
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val PHONE = Regex("^\\+?\\d{7,15}$")

    /**
     * The e-mail is required: the welcome and vote receipt e-mails go there. The phone is optional.
     */
    fun validate(email: String, phone: String): Map<ContactField, ContactError> {
        val errors = linkedMapOf<ContactField, ContactError>()
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty()) {
            errors[ContactField.EMAIL] = ContactError.EMAIL_REQUIRED
        } else if (trimmedEmail.length > MAX_EMAIL || !EMAIL.matches(trimmedEmail)) {
            errors[ContactField.EMAIL] = ContactError.INVALID_EMAIL
        }
        val trimmedPhone = phone.trim()
        if (trimmedPhone.isNotEmpty() && !PHONE.matches(trimmedPhone)) {
            errors[ContactField.PHONE] = ContactError.INVALID_PHONE
        }
        return errors
    }
}

enum class ContactField(val apiName: String) {
    EMAIL("email"),
    PHONE("phone");

    companion object {
        fun fromApiName(name: String): ContactField? = entries.firstOrNull { it.apiName == name }
    }
}

enum class ContactError {
    EMAIL_REQUIRED,
    INVALID_EMAIL,
    INVALID_PHONE,
    REJECTED_BY_SERVER,
}
