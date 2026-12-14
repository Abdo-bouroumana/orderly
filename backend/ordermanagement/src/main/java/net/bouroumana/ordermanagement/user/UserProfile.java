package net.bouroumana.ordermanagement.user;

import java.time.Instant;

/**
 * The logged-in user, as sent to the frontend (docs/api-contract.md, UserProfile).
 * Lists exactly what leaves the server: never the password hash.
 */
public record UserProfile(
        Long id,
        String firstName,
        String lastName,
        String email,
        Role role,
        Instant createdAt,
        Instant lastLoginAt) {

    public static UserProfile from(User user) {
        return new UserProfile(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt(),
                user.getLastLoginAt());
    }
}
