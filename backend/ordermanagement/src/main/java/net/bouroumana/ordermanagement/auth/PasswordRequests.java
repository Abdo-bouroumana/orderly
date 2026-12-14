package net.bouroumana.ordermanagement.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import net.bouroumana.ordermanagement.token.TokenType;

import java.util.Locale;

/**
 * Bodies of the password endpoints. Tokens always travel in the body, never in a URL,
 * so they don't end up in server logs. The password rules are checked by the service
 * (PasswordRules), because one of them needs the user's email.
 */
public final class PasswordRequests {

    private PasswordRequests() {
    }

    /** POST /api/auth/forgot-password */
    public record Forgot(
            @NotBlank(message = "Email is required.")
            @Email(message = "Email is not valid.")
            String email) {

        public Forgot {
            email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        }
    }

    /** POST /api/auth/token/check */
    public record TokenCheck(@NotBlank(message = "The link is incomplete.") String token) {
    }

    /** POST /api/auth/set-password: invitation or reset, the token says which. */
    public record SetPassword(
            @NotBlank(message = "The link is incomplete.") String token,
            @NotBlank(message = "Password is required.") String newPassword) {
    }

    /** PUT /api/me/password */
    public record Change(
            @NotBlank(message = "Current password is required.") String currentPassword,
            @NotBlank(message = "New password is required.") String newPassword) {
    }

    /** Response of token/check: lets the page say "Welcome Ali, choose your password". */
    public record TokenInfo(TokenType type, String firstName, String email) {
    }
}
