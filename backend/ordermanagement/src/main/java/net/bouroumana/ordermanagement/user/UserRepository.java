package net.bouroumana.ordermanagement.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    /** WHERE email = ? AND deleted_at IS NULL: deleted accounts are invisible to login. */
    Optional<User> findByEmailAndDeletedAtIsNull(String email);
}
