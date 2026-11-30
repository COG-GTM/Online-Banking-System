package com.userfront.erica;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EricaIntentMatcherTest {

    private final EricaIntentMatcher matcher = new EricaIntentMatcher();

    @ParameterizedTest
    @CsvSource({
            "Lock my debit card, LOCK_CARD",
            "please freeze my card, LOCK_CARD",
            "Unlock my card, UNLOCK_CARD",
            "please unfreeze my card, UNLOCK_CARD",
            "Routing number, ROUTING_NUMBER",
            "Pay a bill, PAY_BILL",
            "Show my bill reminders, BILL_REMINDERS",
            "Show my subscriptions and recurring charges, SUBSCRIPTIONS",
            "Show my Spend Path, SPEND_PATH",
            "what's my balance, BALANCE",
            "hi, HELP",
            "book me a flight to Paris, FALLBACK",
            "my card is 4111 1111 1111 1111, PII_BLOCKED",
            "ssn 123-45-6789, PII_BLOCKED",
            "my number is 123.45.6789, PII_BLOCKED",
            "my password is hunter2, PII_BLOCKED",
            "my pin: 4821, PII_BLOCKED",
            "I forgot my PIN so lock my card, LOCK_CARD"
    })
    void classifiesScriptedIntents(String text, EricaIntent expected) {
        assertThat(matcher.match(text).getIntent()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"'   '"})
    void blankInputFallsBack(String text) {
        EricaIntentMatcher.Match match = matcher.match(text);
        assertThat(match.getIntent()).isEqualTo(EricaIntent.FALLBACK);
        assertThat(match.getRationaleCode()).isEqualTo("INPUT_EMPTY");
    }
}
