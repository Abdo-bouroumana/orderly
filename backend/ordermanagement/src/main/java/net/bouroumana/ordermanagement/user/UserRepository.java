package net.bouroumana.ordermanagement.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    /** WHERE email = ? AND deleted_at IS NULL: deleted accounts are invisible to login. */
    Optional<User> findByEmailAndDeletedAtIsNull(String email);

    /** USR-06: an email is unique among accounts that are not deleted. */
    boolean existsByEmailAndDeletedAtIsNull(String email);

    /** The same check when editing or restoring: is the email used by another account? */
    boolean existsByEmailAndDeletedAtIsNullAndIdNot(String email, Long id);

    /** NOT-06: the active admins, to notify of new orders and returns. */
    List<User> findByRoleAndStatusAndDeletedAtIsNull(Role role, UserStatus status);

    long countByStatusAndDeletedAtIsNull(UserStatus status);

    long countByDeletedAtIsNotNull();
}
