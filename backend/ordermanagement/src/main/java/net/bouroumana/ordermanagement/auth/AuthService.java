package net.bouroumana.ordermanagement.auth;

import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditService;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserProfile;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Login, refresh and logout. Returns the response bodies and the refresh token;
 * turning the refresh token into a cookie is the controller's job (HTTP stays there).
 */
@Service
public class AuthService {

    /** The same sentence for an unknown email and a wrong password: it must not reveal which. */
    private static final String INVALID_CREDENTIALS_DETAIL = "Wrong email or password.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuditService auditService;

    /** Checked when the email is unknown, so every failed login takes the same time. */
    private final String dummyHash;

    public record LoginResult(LoginResponse body, IssuedRefreshToken refreshToken) {
    }

    public record RefreshResult(TokenResponse body, IssuedRefreshToken refreshToken) {
    }

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenService refreshTokenService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.auditService = auditService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * Commits even when it ends with a BusinessException: on the failure paths, the only
     * thing written is the LOGIN_FAILED audit entry, and it must not be rolled back.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult login(LoginRequest request, String ipAddress) {
        // Already trimmed and lowercased by LoginRequest
        String email = request.email();
        Optional<User> found = userRepository.findByEmailAndDeletedAtIsNull(email);

        if (found.isEmpty()) {
            // Result ignored: this only makes the response take as long as a real check
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.record(null, AuditAction.LOGIN_FAILED, null, null,
                    Map.of("email", email, "reason", "UNKNOWN_EMAIL"), ipAddress);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, INVALID_CREDENTIALS_DETAIL);
        }

        User user = found.get();

        // The password first: the account status is only revealed to someone who knows it
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            recordFailure(user, "WRONG_PASSWORD", ipAddress);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, INVALID_CREDENTIALS_DETAIL);
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            recordFailure(user, "ACCOUNT_NOT_ACTIVE", ipAddress);
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_ACTIVE,
                    "This account is not active. Please contact an administrator.");
        }

        // No save() needed: the entity is managed, Hibernate writes the change at commit
        user.setLastLoginAt(Instant.now());
        auditService.record(user, AuditAction.LOGIN_SUCCESS, AuditTargetType.USER, user.getId(), null, ipAddress);

        AccessToken accessToken = jwtService.createAccessToken(user);
        IssuedRefreshToken refreshToken = refreshTokenService.startSession(user);
        LoginResponse body = new LoginResponse(accessToken.value(), accessToken.expiresAt(),
                refreshToken.expiresAt(), UserProfile.from(user));
        return new LoginResult(body, refreshToken);
    }

    /**
     * Exchanges a refresh token for a new access token and the next refresh token.
     * Same noRollbackFor as login: when a reused token is detected, the sessions revoked by
     * RefreshTokenService must stay revoked although the method ends with an exception.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public RefreshResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw RefreshTokenService.sessionEnded();
        }

        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
        AccessToken accessToken = jwtService.createAccessToken(rotation.user());
        TokenResponse body = new TokenResponse(accessToken.value(), accessToken.expiresAt(),
                rotation.refreshToken().expiresAt());
        return new RefreshResult(body, rotation.refreshToken());
    }

    /**
     * AUTH-07, AUTH-09: change my own password. Every session of the user ends, on every
     * device; this device gets a new session straight away, so the user stays logged in here.
     */
    @Transactional
    public RefreshResult changePassword(AuthenticatedUser me, PasswordRequests.Change request) {
        User user = userRepository.findById(me.id()).orElseThrow();
        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.WRONG_CURRENT_PASSWORD, "Your current password is wrong.");
        }
        PasswordRules.check("newPassword", request.newPassword(), user.getEmail());

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenService.revokeAllSessions(user);
        IssuedRefreshToken refreshToken = refreshTokenService.startSession(user);
        AccessToken accessToken = jwtService.createAccessToken(user);
        auditService.record(user, AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, user.getId(), null);

        TokenResponse body = new TokenResponse(accessToken.value(), accessToken.expiresAt(), refreshToken.expiresAt());
        return new RefreshResult(body, refreshToken);
    }

    /** Ends the session of this refresh token. Without a token there is nothing to end. */
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.endSession(rawRefreshToken);
        }
    }

    private void recordFailure(User user, String reason, String ipAddress) {
        auditService.record(user, AuditAction.LOGIN_FAILED, AuditTargetType.USER, user.getId(),
                Map.of("reason", reason), ipAddress);
    }
}
