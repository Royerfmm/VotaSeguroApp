package com.votaseguro.auth.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.votaseguro.auth.domain.model.PasswordPolicy;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SecureRandomPasswordGeneratorTest {

    private final SecureRandomPasswordGenerator generator = new SecureRandomPasswordGenerator();

    @Test
    void generatesUniquePasswordsThatMeetThePolicyAndAvoidAmbiguousCharacters() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String password = generator.generateTemporaryPassword();
            assertThat(password).hasSize(SecureRandomPasswordGenerator.LENGTH).doesNotContainAnyWhitespaces()
                    .containsPattern("[A-Z]").containsPattern("[a-z]").containsPattern("[0-9]")
                    .doesNotContain("0", "O", "1", "l", "I");
            assertThatCode(() -> PasswordPolicy.check(password, "1712345675")).doesNotThrowAnyException();
            seen.add(password);
        }
        assertThat(seen).hasSize(200);
    }
}
