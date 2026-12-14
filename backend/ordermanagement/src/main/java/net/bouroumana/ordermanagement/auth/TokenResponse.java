package net.bouroumana.ordermanagement.auth;

import java.time.Instant;

/** Response of POST /api/auth/refresh (docs/api-contract.md, TokenResponse). */
public record TokenResponse(String accessToken, Instant accessTokenExpiresAt, Instant sessionExpiresAt) {
}
