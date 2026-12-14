package net.bouroumana.ordermanagement.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.token.RefreshToken;
import net.bouroumana.ordermanagement.token.RefreshTokenRepository;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Sessions: one login on one device is one "family" of refresh tokens.
 * Each refresh replaces the token by the next one of the same family (rotation),
 * and an already-used token presented again means it was copied (theft detection).
 * Only the SHA-256 hash of a token is stored: a database leak doesn't give usable tokens.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;   // 256 random bits

    private final RefreshTokenRepository refreshTokenRepository;
    private final SessionProperties sessionProperties;

    /** Rotation result: whose session it is, and the token that replaces the one presented. */
    public record Rotation(User user, IssuedRefreshToken refreshToken) {
    }

    /**
     * At login: a new family, ending one session duration from now. Rounded to the second so
     * the end is exactly the same at login and at every refresh (PostgreSQL keeps microseconds).
     */
    @Transactional
    public IssuedRefreshToken startSession(User user) {
        Instant end = Instant.now().plus(sessionProperties.duration()).truncatedTo(ChronoUnit.SECONDS);
        return issue(user, UUID.randomUUID(), end);
    }

    /**
     * Commits even when it ends with a BusinessException: revoking sessions after a
     * reused token must not be rolled back.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken current = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(RefreshTokenService::sessionEnded);
        Instant now = Instant.now();

        if (current.getRevokedAt() != null || !current.getExpiresAt().isAfter(now)) {
            throw sessionEnded();
        }

        User user = current.getUser();

        if (current.getUsedAt() != null) {
            // Already exchanged once: someone kept a copy. End every session of this user.
            log.warn("Reused refresh token for user {}: revoking all their sessions", user.getId());
            revokeAllSessions(user);
            throw sessionEnded();
        }

        if (user.getStatus() != UserStatus.ACTIVE || user.isDeleted()) {
            revokeAllSessions(user);
            throw sessionEnded();
        }

        current.setUsedAt(now);
        // Same family, same end: rotating never makes a session last longer
        IssuedRefreshToken next = issue(user, current.getFamilyId(), current.getExpiresAt());
        return new Rotation(user, next);
    }

    /** At logout: ends the session the token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void endSession(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(token -> {
            Instant now = Instant.now();
            refreshTokenRepository.findByFamilyIdAndRevokedAtIsNull(token.getFamilyId())
                    .forEach(t -> t.setRevokedAt(now));
        });
    }

    /** Ends every session of a user, on every device (theft, and later AUTH-09). */
    @Transactional
    public void revokeAllSessions(User user) {
        Instant now = Instant.now();
        refreshTokenRepository.findByUserIdAndRevokedAtIsNull(user.getId())
                .forEach(token -> token.setRevokedAt(now));
    }

    /** The error for every refresh failure: the client only needs to know it must sign in again. */
    static BusinessException sessionEnded() {
        return new BusinessException(ErrorCode.UNAUTHENTICATED, "Your session has ended. Please sign in again.");
    }

    private IssuedRefreshToken issue(User user, UUID familyId, Instant expiresAt) {
        String rawToken = newRandomToken();

        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(rawToken));
        token.setFamilyId(familyId);
        token.setExpiresAt(expiresAt);
        refreshTokenRepository.save(token);

        return new IssuedRefreshToken(rawToken, expiresAt);
    }

    private static String newRandomToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        // URL-safe Base64: only letters, digits, "-" and "_", all allowed in a cookie
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * SHA-256, not BCrypt: the token is 256 random bits, so it can't be guessed and needs
     * no slow hash; and the same token always gives the same hash, so it can be looked up.
     */
    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);   // 64 characters: token_hash VARCHAR(64)
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);   // every JVM has it
        }
    }
}
