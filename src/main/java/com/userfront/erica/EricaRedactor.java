package com.userfront.erica;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.regex.Pattern;

/** PII redaction and hashing applied before anything reaches an Erica audit event. */
public final class EricaRedactor {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d(?:[ -]?\\d){3,}");

    private EricaRedactor() {}

    public static String redact(String text, Collection<String> sensitiveTerms) {
        if (text == null) {
            return null;
        }
        String out = EMAIL.matcher(text).replaceAll("[EMAIL]");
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

    public static String sha256(String salt, String value) {
        if (value == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((salt + ":" + value).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
