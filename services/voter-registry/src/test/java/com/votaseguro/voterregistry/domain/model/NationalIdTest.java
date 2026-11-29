package com.votaseguro.voterregistry.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.voterregistry.domain.exception.InvalidNationalIdException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NationalIdTest {

    @ParameterizedTest
    @ValueSource(strings = {"1712345675", "0912345675", "0102030400", "1750000000"})
    void acceptsValidNationalIds(String value) {
        assertThat(new NationalId(value).value()).isEqualTo(value);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "1712345676",  // wrong check digit
            "2512345678",  // province 25 does not exist
            "0012345678",  // province 00 does not exist
            "1772345675",  // third digit must be below 6
            "171234567",   // nine digits
            "17123456755", // eleven digits
            "17123A5675"   // not numeric
    })
    void rejectsInvalidNationalIds(String value) {
        assertThat(NationalId.isValid(value)).isFalse();
        assertThatThrownBy(() -> new NationalId(value)).isInstanceOf(InvalidNationalIdException.class);
    }

    @Test
    void toStringReturnsTheDigits() {
        assertThat(new NationalId("1712345675")).hasToString("1712345675");
    }
}
