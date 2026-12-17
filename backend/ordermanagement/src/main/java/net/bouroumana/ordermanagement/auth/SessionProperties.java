package net.bouroumana.ordermanagement.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * The app.session.* settings. A session (one login on one device) lasts at most
 * this long, however often its refresh token is rotated (AUTH-03: 8 hours).
 * reuseGrace: how long a refresh token that was just used is still accepted (10 seconds).
 */
@ConfigurationProperties(prefix = "app.session")
public record SessionProperties(Duration duration, Duration reuseGrace) {

    public SessionProperties {
        if (duration == null || reuseGrace == null) {
            throw new IllegalStateException("app.session.duration and reuse-grace must be set.");
        }
    }
}
