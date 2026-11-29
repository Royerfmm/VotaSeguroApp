package com.votaseguro.desktop.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NationalIdValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"1712345675", "0912345675", "0102030400"})
    void acceptsValidNationalIds(String value) {
        assertThat(NationalIdValidator.isValid(value)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1712345676", "2512345678", "1772345675", "171234567", "17123A5675"})
    void rejectsInvalidNationalIds(String value) {
        assertThat(NationalIdValidator.isValid(value)).isFalse();
    }
}
