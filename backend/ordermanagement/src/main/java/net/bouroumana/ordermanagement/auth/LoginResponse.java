package net.bouroumana.ordermanagement.auth;

import net.bouroumana.ordermanagement.user.UserProfile;

import java.time.Instant;

/**
 * Response of POST /api/auth/login (docs/api-contract.md, LoginResponse).
 * sessionExpiresAt and the refresh token cookie are added with the sessions (step 4.6).
 */
public record LoginResponse(String accessToken, Instant accessTokenExpiresAt, UserProfile user) {
}
