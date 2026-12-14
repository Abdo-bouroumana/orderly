package net.bouroumana.ordermanagement.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** The app.password-links.* settings (BR-07): invitations last 72 hours, reset links 1 hour. */
@ConfigurationProperties(prefix = "app.password-links")
public record PasswordLinkProperties(Duration inviteTtl, Duration resetTtl) {

    public PasswordLinkProperties {
        if (inviteTtl == null || resetTtl == null) {
            throw new IllegalStateException("app.password-links.invite-ttl and reset-ttl must be set.");
        }
    }
}
