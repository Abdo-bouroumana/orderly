package net.bouroumana.ordermanagement.auth;

import java.time.Instant;

public record AccessToken(String value, Instant expiresAt) {

}
