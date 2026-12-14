package net.bouroumana.ordermanagement.token;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * SELECT ... FOR UPDATE: if two requests present the same token at the same time,
     * the second waits until the first has committed, then sees the token already used.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** The tokens of one session that are still valid. */
    List<RefreshToken> findByFamilyIdAndRevokedAtIsNull(UUID familyId);

    /** All the tokens of a user that are still valid: every session, on every device. */
    List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId);
}
