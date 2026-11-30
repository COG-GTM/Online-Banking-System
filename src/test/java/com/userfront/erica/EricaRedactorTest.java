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
        assertThat(out).contains("[EMAIL]", "[NUMBER]", "[AMOUNT]").doesNotContain("$20");
    }

    @Test
    void removesSpaceGroupedAmounts() {
        assertThat(EricaRedactor.redact("move $1 234 567.89 now", null)).isEqualTo("move [AMOUNT] now");
    }

    @Test
    void removesStreetAddresses() {
        String out = EricaRedactor.redact("send it to 12 Elm Street please", null);
        assertThat(out).isEqualTo("send it to [ADDRESS] please");
    }

    @Test
    void hmacIsKeyedAndStable() {
        byte[] key = "k1".getBytes();
        assertThat(EricaRedactor.hmac(key, "user")).isEqualTo(EricaRedactor.hmac(key, "user"))
                .isNotEqualTo(EricaRedactor.hmac("k2".getBytes(), "user")).hasSize(64);
    }

}
