package net.bouroumana.ordermanagement.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * The app.session.* settings. A session (one login on one device) lasts at most
 * this long, however often its refresh token is rotated (AUTH-03: 8 hours).
 */
@ConfigurationProperties(prefix = "app.session")
public record SessionProperties(Duration duration) {

    public SessionProperties {
        if (duration == null) {
            throw new IllegalStateException("app.session.duration is not set.");
        }
    }
}
