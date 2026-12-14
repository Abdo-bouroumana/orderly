package net.bouroumana.ordermanagement.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    /** The actor is loaded in the same query (no N+1 when listing). */
    @Override
    @EntityGraph(attributePaths = "actor")
    Page<AuditLog> findAll(Specification<AuditLog> spec, Pageable pageable);

    /** The history of one target, oldest first (an order's history, for example). */
    @EntityGraph(attributePaths = "actor")
    List<AuditLog> findByTargetTypeAndTargetIdOrderByCreatedAtAscIdAsc(AuditTargetType targetType, Long targetId);
}
