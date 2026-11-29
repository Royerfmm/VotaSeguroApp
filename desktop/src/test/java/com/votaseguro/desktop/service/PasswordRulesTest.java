package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordRulesTest {

    @ParameterizedTest
    @ValueSource(strings = {"Corta1", "sinmayusculas123", "SINMINUSCULAS123", "SinNumerosAqui", "1712345675Aa"})
    void rejectsPasswordsOutsideThePolicy(String password) {
        String username = password.startsWith("17") ? password : "1712345675";
        assertThatThrownBy(() -> PasswordRules.check(password, username)).isInstanceOf(WeakPasswordException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"NuevaClave2026", "Mesa-Quito-01"})
    void acceptsPasswordsThatMeetThePolicy(String password) {
        assertThatCode(() -> PasswordRules.check(password, "1712345675")).doesNotThrowAnyException();
    }
}
