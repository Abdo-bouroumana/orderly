package net.bouroumana.ordermanagement.auth;

import net.bouroumana.ordermanagement.user.UserProfile;

import java.time.Instant;

/**
 * Response of POST /api/auth/login (docs/api-contract.md, LoginResponse).
 * The refresh token is never in the body: only in its httpOnly cookie.
 */
public record LoginResponse(
        String accessToken,
        Instant accessTokenExpiresAt,
        Instant sessionExpiresAt,
        UserProfile user) {
}
