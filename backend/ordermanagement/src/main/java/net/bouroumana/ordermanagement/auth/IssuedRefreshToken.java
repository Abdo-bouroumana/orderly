package net.bouroumana.ordermanagement.auth;

import java.time.Instant;

/**
 * A refresh token just created: its raw value (sent once, in the cookie, never stored)
 * and the end of its session.
 */
public record IssuedRefreshToken(String value, Instant expiresAt) {
}
