package net.bouroumana.ordermanagement.auth;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Builds the refresh token cookie (docs/api-contract.md, section 1.3):
 * HttpOnly (JavaScript can't read it), Secure (HTTPS only; browsers also accept it on
 * http://localhost), SameSite=Strict (never sent from another site), Path=/api/auth
 * (only sent to refresh and logout, never to the rest of the API).
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refresh_token";
    private static final String PATH = "/api/auth";

    public ResponseCookie create(IssuedRefreshToken token) {
        Duration maxAge = Duration.between(Instant.now(), token.expiresAt());
        return baseCookie(token.value()).maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge).build();
    }

    /** Max-Age=0 tells the browser to delete the cookie now. */
    public ResponseCookie clear() {
        return baseCookie("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH);
    }
}
