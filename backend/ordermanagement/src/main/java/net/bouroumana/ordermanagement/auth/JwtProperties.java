package net.bouroumana.ordermanagement.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * The app.jwt.* settings from application.properties.
 * The secret comes from the JWT_SECRET environment variable.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration accessTokenTtl) {

    public JwtProperties {
        // An unknown ${JWT_SECRET} is kept as literal text here, not reported: catch it with a clear message
        if (secret == null || secret.isBlank() || secret.startsWith("${")) {
            throw new IllegalStateException("JWT_SECRET is not set. Add it to the .env file.");
        }
        if (accessTokenTtl == null) {
            throw new IllegalStateException("app.jwt.access-token-ttl is not set.");
        }
    }
}
