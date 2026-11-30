package com.userfront.erica;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Collection;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** PII redaction and hashing applied before anything reaches an Erica audit event. */
public final class EricaRedactor {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern STREET_ADDRESS = Pattern.compile(
            "(?i)\\b\\d{1,6}\\s+(?:[a-z0-9.'-]+\\s+){0,4}(?:street|st|avenue|ave|road|rd|boulevard|blvd|lane|ln|drive|dr|court|ct|way|place|pl|terrace|circle|cir|parkway|pkwy|highway|hwy)\\b\\.?");
    private static final Pattern AMOUNT = Pattern.compile("\\$\\s?\\d(?:[\\d,]| (?=\\d))*(?:\\.\\d{2})?");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d(?:[ -]?\\d){3,}");

    private EricaRedactor() {}

    public static String redact(String text, Collection<String> sensitiveTerms) {
        if (text == null) {
            return null;
        }
        String out = EMAIL.matcher(text).replaceAll("[EMAIL]");
        out = STREET_ADDRESS.matcher(out).replaceAll("[ADDRESS]");
        out = AMOUNT.matcher(out).replaceAll("[AMOUNT]");
        out = LONG_NUMBER.matcher(out).replaceAll("[NUMBER]");
        if (sensitiveTerms != null) {
            for (String term : sensitiveTerms) {
                if (term != null && term.trim().length() > 1) {
                    out = out.replaceAll("(?i)" + Pattern.quote(term.trim()), "[NAME]");
                }
            }
        }
        return out;
    }

    /** Keyed hash (HMAC-SHA256), so audit readers without the key cannot test guesses. */
    public static String hmac(byte[] key, String value) {
        if (value == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] hash = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
