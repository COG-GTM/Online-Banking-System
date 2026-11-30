package com.userfront.erica;

import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/** Scripted (rule-based) intent classification for Erica on web. No model is called. */
@Component
public class EricaIntentMatcher {

    private static final Pattern SENSITIVE_NUMBER = Pattern.compile("\\b\\d{3}[-. /]\\d{2}[-. /]\\d{4}\\b|\\d(?:[ -./]?\\d){8,18}");
    private static final Pattern SECRET_KEYWORD = Pattern.compile(
            "(?i)\\b(password|passcode|passwd|pin|cvv|cvc|security code|social security(?: number)?|ssn|one[- ]time code|otp)\\s*(?:is|was|=|:)\\s*\\S");

    public Match match(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new Match(EricaIntent.FALLBACK, "INPUT_EMPTY");
        }
        if (SENSITIVE_NUMBER.matcher(text).find() || SECRET_KEYWORD.matcher(text).find()) {
            return new Match(EricaIntent.PII_BLOCKED, "GUARDRAIL_PII_IN_INPUT");
        }
        String t = text.toLowerCase(Locale.US);
        if ((t.contains("unlock") || t.contains("unfreeze")) && t.contains("card")) {
            return keyword(EricaIntent.UNLOCK_CARD);
        }
        if ((t.contains("lock") || t.contains("freeze")) && t.contains("card")) {
            return keyword(EricaIntent.LOCK_CARD);
        }
        if (t.contains("routing")) {
            return keyword(EricaIntent.ROUTING_NUMBER);
        }
        if (t.contains("pay") && t.contains("bill")) {
            return keyword(EricaIntent.PAY_BILL);
        }
        if (t.contains("bill") || t.contains("due")) {
            return keyword(EricaIntent.BILL_REMINDERS);
        }
        if (t.contains("subscription") || t.contains("recurring") || t.contains("higher than usual")) {
            return keyword(EricaIntent.SUBSCRIPTIONS);
        }
        if (t.contains("spend") || t.contains("spent")) {
            return keyword(EricaIntent.SPEND_PATH);
        }
        if (t.contains("balance")) {
            return keyword(EricaIntent.BALANCE);
        }
        if (t.matches(".*\\b(hi|hello|hey|help)\\b.*") || t.contains("what can you do")) {
            return keyword(EricaIntent.HELP);
        }
        return new Match(EricaIntent.FALLBACK, "INTENT_NO_MATCH");
    }

    private static Match keyword(EricaIntent intent) {
        return new Match(intent, "INTENT_KEYWORD_MATCH");
    }

    public static final class Match {
        private final EricaIntent intent;
        private final String rationaleCode;

        public Match(EricaIntent intent, String rationaleCode) {
            this.intent = intent;
            this.rationaleCode = rationaleCode;
        }

        public EricaIntent getIntent() {
            return intent;
        }

        public String getRationaleCode() {
            return rationaleCode;
        }
    }
}
