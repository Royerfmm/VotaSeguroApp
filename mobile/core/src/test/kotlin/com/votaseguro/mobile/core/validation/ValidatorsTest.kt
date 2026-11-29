package com.votaseguro.mobile.core.validation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ValidatorsTest {

    @ParameterizedTest
    @ValueSource(strings = ["1712345675", "0912345675", "0102030400"])
    fun `accepts valid national ids`(value: String) {
        assertTrue(NationalIdValidator.isValid(value))
    }

    @ParameterizedTest
    @ValueSource(strings = ["1712345676", "171234567", "17123456755", "2512345675", "1762345675", "17a2345675", ""])
    fun `rejects invalid national ids`(value: String) {
        assertFalse(NationalIdValidator.isValid(value))
    }

    @Test
    fun `accepts well formed contact data and an empty phone`() {
        assertTrue(ContactValidator.validate("maria@example.com", "").isEmpty())
        assertTrue(ContactValidator.validate("maria@example.com", "+593991234567").isEmpty())
    }

    @Test
    fun `reports each wrong field`() {
        assertEquals(
            mapOf(ContactField.EMAIL to ContactError.INVALID_EMAIL, ContactField.PHONE to ContactError.INVALID_PHONE),
            ContactValidator.validate("maria@", "12-34"),
        )
        assertEquals(mapOf(ContactField.EMAIL to ContactError.EMAIL_REQUIRED), ContactValidator.validate(" ", ""))
    }

    @ParameterizedTest
    @ValueSource(strings = ["corta1A", "sinmayusculas123", "SINMINUSCULAS123", "SinNumerosAqui"])
    fun `rejects passwords outside the policy`(value: String) {
        assertFalse(PasswordRules.isValid(value, "1712345675"))
    }

    @Test
    fun `accepts a strong password that is not the national id`() {
        assertTrue(PasswordRules.isValid("NuevaClave2026", "1712345675"))
    }
}
