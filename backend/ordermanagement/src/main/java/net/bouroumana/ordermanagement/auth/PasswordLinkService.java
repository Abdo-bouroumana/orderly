package net.bouroumana.ordermanagement.auth;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditService;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.email.AccountEmails;
import net.bouroumana.ordermanagement.token.PasswordToken;
import net.bouroumana.ordermanagement.token.PasswordTokenRepository;
import net.bouroumana.ordermanagement.token.TokenType;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Invitation and reset links (state-diagrams.md, section 4). A link is a random token sent
 * by email; only its SHA-256 hash is stored. It works once (used_at), until it expires
 * (expires_at), unless a newer link or a closed account revokes it (revoked_at).
 */
@Service
@RequiredArgsConstructor
public class PasswordLinkService {

    private final PasswordTokenRepository passwordTokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final AccountEmails accountEmails;
    private final AuditService auditService;
    private final PasswordLinkProperties properties;
    private final Clock clock;

    /** A1, A2: a new invitation link (72 h), replacing any earlier one, sent by email (NOT-01). */
    @Transactional
    public void sendInvitation(User user) {
        accountEmails.sendInvitation(user, issue(user, TokenType.INVITE, properties.inviteTtl()));
    }

    /** AUTH-04, AUTH-06: a new reset link (1 h), replacing any earlier one, sent by email (NOT-02). */
    @Transactional
    public void sendPasswordReset(User user) {
        accountEmails.sendPasswordReset(user, issue(user, TokenType.RESET, properties.resetTtl()));
    }

    /**
     * AUTH-04, AUTH-05: "forgot password". Does the same visible thing whatever the email:
     * the caller always gets 202, so this can't be used to find out which emails exist.
     */
    @Transactional
    public void requestReset(String email) {
        userRepository.findByEmailAndDeletedAtIsNull(email)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    sendPasswordReset(user);
                    auditService.record(user, AuditAction.PASSWORD_RESET_REQUESTED, AuditTargetType.USER,
                            user.getId(), null);
                });
    }

    /** T4: when an account is deactivated or deleted, its open links stop working. */
    @Transactional
    public void revokeAll(User user) {
        Instant now = Instant.now(clock);
        passwordTokenRepository.findByUserIdAndUsedAtIsNullAndRevokedAtIsNull(user.getId())
                .forEach(token -> token.setRevokedAt(now));
    }

    /**
     * Lets the "set your password" page greet the user, or say the link is dead, before they type.
     * Not readOnly: the lookup locks the row (SELECT ... FOR UPDATE), which PostgreSQL refuses
     * in a read-only transaction.
     */
    @Transactional
    public PasswordRequests.TokenInfo check(String rawToken) {
        PasswordToken token = findUsable(rawToken);
        User user = token.getUser();
        return new PasswordRequests.TokenInfo(token.getType(), user.getFirstName(), user.getEmail());
    }

    /**
     * T2: sets the password through a link.
     * Invitation (A3): the account becomes ACTIVE. Reset (AUTH-09): every session ends.
     */
    @Transactional
    public void setPassword(String rawToken, String newPassword) {
        PasswordToken token = findUsable(rawToken);
        User user = token.getUser();
        PasswordRules.check("newPassword", newPassword, user.getEmail());

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.setUsedAt(Instant.now(clock));

        if (token.getType() == TokenType.INVITE) {
            user.setStatus(UserStatus.ACTIVE);
            auditService.record(user, AuditAction.INVITATION_ACCEPTED, AuditTargetType.USER, user.getId(), null);
        } else {
            refreshTokenService.revokeAllSessions(user);
            auditService.record(user, AuditAction.PASSWORD_RESET_COMPLETED, AuditTargetType.USER, user.getId(), null);
        }
    }

    /** T1: any earlier open link of the same type is revoked, so only the newest one works. */
    private String issue(User user, TokenType type, Duration ttl) {
        Instant now = Instant.now(clock);
        passwordTokenRepository.findByUserIdAndTypeAndUsedAtIsNullAndRevokedAtIsNull(user.getId(), type)
                .forEach(old -> old.setRevokedAt(now));

        String rawToken = SecureTokens.newToken();
        PasswordToken token = new PasswordToken();
        token.setUser(user);
        token.setType(type);
        token.setTokenHash(SecureTokens.hash(rawToken));
        token.setExpiresAt(now.plus(ttl));
        passwordTokenRepository.save(token);
        return rawToken;
    }

    /**
     * A link that can still be used: known, not used, not revoked, not expired, and the account
     * still in the state the link is for. Every failure gives the same answer (INVALID_TOKEN).
     */
    private PasswordToken findUsable(String rawToken) {
        PasswordToken token = passwordTokenRepository.findByTokenHash(SecureTokens.hash(rawToken))
                .orElseThrow(PasswordLinkService::invalidLink);
        if (token.getUsedAt() != null || token.getRevokedAt() != null
                || !token.getExpiresAt().isAfter(Instant.now(clock))) {
            throw invalidLink();
        }
        User user = token.getUser();
        UserStatus expected = token.getType() == TokenType.INVITE ? UserStatus.INVITED : UserStatus.ACTIVE;
        if (user.isDeleted() || user.getStatus() != expected) {
            throw invalidLink();
        }
        return token;
    }

    private static BusinessException invalidLink() {
        return new BusinessException(ErrorCode.INVALID_TOKEN,
                "This link has expired or was already used. Please ask for a new one.");
    }
}
