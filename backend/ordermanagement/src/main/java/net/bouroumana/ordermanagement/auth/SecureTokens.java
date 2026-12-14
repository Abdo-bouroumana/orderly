package net.bouroumana.ordermanagement.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Random tokens stored only as hashes: refresh tokens and password links.
 * The raw token is given once (a cookie, an email link); the database keeps its SHA-256.
 */
public final class SecureTokens {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;   // 256 random bits

    private SecureTokens() {
    }

    /** URL-safe Base64: only letters, digits, "-" and "_", safe in a cookie and in a URL. */
    public static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * SHA-256, not BCrypt: the token is 256 random bits, so it can't be guessed and needs
     * no slow hash; and the same token always gives the same hash, so it can be looked up.
     */
    public static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);   // 64 characters: token_hash VARCHAR(64)
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);   // every JVM has it
        }
    }
}
