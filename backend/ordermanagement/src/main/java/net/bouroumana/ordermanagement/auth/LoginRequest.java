package net.bouroumana.ordermanagement.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.Locale;

/**
 * Body of POST /api/auth/login. The password rules (length...) are checked when a password
 * is created, not here: at login, a password that breaks them is simply wrong.
 */
public record LoginRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Email is not valid.")
        String email,

        @NotBlank(message = "Password is required.")
        String password) {

    /**
     * Runs when the JSON is read, before @Valid: " Jane@X.com " is checked as "jane@x.com".
     * Emails are stored in lowercase (ck_users_email_lowercase). Locale.ROOT gives the same
     * result whatever the server's language settings. The password is never changed.
     */
    public LoginRequest {
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
    }
}
