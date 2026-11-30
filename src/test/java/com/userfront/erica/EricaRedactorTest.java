package com.userfront.erica;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class EricaRedactorTest {

    @Test
    void removesEmailsLongNumbersAndNames() {
        String out = EricaRedactor.redact("Pat Doe pat.doe@example.com card 4111 1111 1111 1111 for $20",
                Arrays.asList("Pat", "Doe"));
        assertThat(out).doesNotContain("Pat", "Doe", "example.com", "4111");
        assertThat(out).contains("[EMAIL]", "[NUMBER]", "$20");
    }

    @Test
    void hashIsSaltedAndStable() {
        assertThat(EricaRedactor.sha256("a", "user")).isEqualTo(EricaRedactor.sha256("a", "user"))
                .isNotEqualTo(EricaRedactor.sha256("b", "user")).hasSize(64);
    }
}
