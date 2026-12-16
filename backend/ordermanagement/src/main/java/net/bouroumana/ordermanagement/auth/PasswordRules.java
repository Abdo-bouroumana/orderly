package net.bouroumana.ordermanagement.auth;

import net.bouroumana.ordermanagement.common.error.InvalidFieldsException;

import java.nio.charset.StandardCharsets;

/**
 * The rules for a new password (docs/api-contract.md, section 1.9, decision C5):
 * at least 8 characters, different from the email. At most 64 characters and 72 bytes:
 * BCrypt refuses more than 72 bytes, and one character can take up to 4 ("é" takes 2).
 * Checked when a password is created (invitation, reset, change), never at login.
 */
public final class PasswordRules {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    private static final int MAX_BYTES = 72;

    private PasswordRules() {
    }

    /** Throws a 400 VALIDATION_FAILED on the given field if the password breaks a rule. */
    public static void check(String field, String password, String email) {
        String problem = problem(password, email);
        if (problem != null) {
            throw InvalidFieldsException.of(field, problem);
        }
    }

    static String problem(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH) {
            return "Password must be at least " + MIN_LENGTH + " characters.";
        }
        if (password.length() > MAX_LENGTH) {
            return "Password must be at most " + MAX_LENGTH + " characters.";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "Password is too long: use fewer accented characters or emojis.";
        }
        if (password.trim().equalsIgnoreCase(email)) {
            return "Password must be different from your email.";
        }
        return null;
    }
}
