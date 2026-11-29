package com.votaseguro.auth.domain.model;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.auth.domain.exception.WeakPasswordException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"MiClave2026", "Universidad1Central"})
    void acceptsStrongPasswords(String password) {
        assertThatCode(() -> PasswordPolicy.check(password, "1712345675")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Corta1", "sinmayuscula1", "SINMINUSCULA1", "SinNumeroAlguno", "Ab1712345675"})
    void rejectsWeakPasswords(String password) {
        String username = password.equals("Ab1712345675") ? "ab1712345675" : "1712345675";
        assertThatThrownBy(() -> PasswordPolicy.check(password, username)).isInstanceOf(WeakPasswordException.class);
    }
}
