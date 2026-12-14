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

@Service
public class AuthService {

    /** The same sentence for an unknown email and a wrong password: it must not reveal which. */
    private static final String INVALID_CREDENTIALS_DETAIL = "Wrong email or password.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    /** Checked when the email is unknown, so every failed login takes the same time. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * Commits even when it ends with a BusinessException: on the failure paths, the only
     * thing written is the LOGIN_FAILED audit entry, and it must not be rolled back.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResponse login(LoginRequest request, String ipAddress) {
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
        return new LoginResponse(accessToken.value(), accessToken.expiresAt(), UserProfile.from(user));
    }

    private void recordFailure(User user, String reason, String ipAddress) {
        auditService.record(user, AuditAction.LOGIN_FAILED, AuditTargetType.USER, user.getId(),
                Map.of("reason", reason), ipAddress);
    }
}
