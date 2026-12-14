package net.bouroumana.ordermanagement.token;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface PasswordTokenRepository extends JpaRepository<PasswordToken, Long> {

    /**
     * SELECT ... FOR UPDATE: two requests using the same link at the same time can't both
     * set a password. (A locking query needs a read-write transaction: never readOnly.)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordToken> findByTokenHash(String tokenHash);

    /** The links of a user that are still open (not used, not revoked), of one type. */
    List<PasswordToken> findByUserIdAndTypeAndUsedAtIsNullAndRevokedAtIsNull(Long userId, TokenType type);

    /** All the open links of a user, revoked when the account is deactivated or deleted (T4). */
    List<PasswordToken> findByUserIdAndUsedAtIsNullAndRevokedAtIsNull(Long userId);
}
