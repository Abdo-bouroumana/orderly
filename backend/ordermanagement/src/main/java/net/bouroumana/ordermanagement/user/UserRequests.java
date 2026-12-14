package net.bouroumana.ordermanagement.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/** Request bodies and list filters of the user management endpoints. */
public final class UserRequests {

    private UserRequests() {
    }

    /** POST /api/admin/users (ACC-01: no password, the user chooses it through the invitation). */
    public record Create(
            @NotBlank(message = "First name is required.")
            @Size(max = 100, message = "First name must be at most 100 characters.")
            String firstName,

            @NotBlank(message = "Last name is required.")
            @Size(max = 100, message = "Last name must be at most 100 characters.")
            String lastName,

            @NotBlank(message = "Email is required.")
            @Email(message = "Email is not valid.")
            @Size(max = 255, message = "Email must be at most 255 characters.")
            String email,

            @NotNull(message = "Role is required.")
            Role role) {

        public Create {
            firstName = trim(firstName);
            lastName = trim(lastName);
            email = normalizeEmail(email);
        }
    }

    /** PUT /api/admin/users/{id} (USR-02). */
    public record Update(
            @NotBlank(message = "First name is required.")
            @Size(max = 100, message = "First name must be at most 100 characters.")
            String firstName,

            @NotBlank(message = "Last name is required.")
            @Size(max = 100, message = "Last name must be at most 100 characters.")
            String lastName,

            @NotBlank(message = "Email is required.")
            @Email(message = "Email is not valid.")
            @Size(max = 255, message = "Email must be at most 255 characters.")
            String email,

            @NotNull(message = "Role is required.")
            Role role) {

        public Update {
            firstName = trim(firstName);
            lastName = trim(lastName);
            email = normalizeEmail(email);
        }
    }

    /** GET /api/admin/users?firstName=&lastName=&email=&role=&status=&deleted= (deleted: default false). */
    public record Filter(String firstName, String lastName, String email, Role role, UserStatus status,
                         Boolean deleted) {
    }

    private static String trim(String text) {
        return text == null ? null : text.trim();
    }

    /** Emails are stored in lowercase (ck_users_email_lowercase). */
    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
