package net.bouroumana.ordermanagement.email;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The app.email.* settings.
 *
 * @param from        the sender address of every email
 * @param frontendUrl the Angular app's address: links in emails point there
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(String from, String frontendUrl) {

    public EmailProperties {
        if (from == null || from.isBlank() || frontendUrl == null || frontendUrl.isBlank()) {
            throw new IllegalStateException("app.email.from and app.email.frontend-url must be set.");
        }
        // No trailing slash, so links can always be built as frontendUrl + "/path"
        frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }
}
