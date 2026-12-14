package net.bouroumana.ordermanagement.user;

import java.time.Instant;
import java.util.Set;

/**
 * A user as admins see it (docs/api-contract.md, UserSummary). Never the password hash.
 * founder is for display only (C8): the backend decides what can be done (allowedActions).
 */
public record UserSummary(
        Long id,
        String firstName,
        String lastName,
        String email,
        Role role,
        UserStatus status,
        boolean deleted,
        boolean founder,
        Instant createdAt,
        Instant lastLoginAt,
        Set<UserAction> allowedActions) {

    static UserSummary from(User user, Set<UserAction> allowedActions) {
        return new UserSummary(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                user.isDeleted(),
                user.isFounder(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                allowedActions);
    }
}
