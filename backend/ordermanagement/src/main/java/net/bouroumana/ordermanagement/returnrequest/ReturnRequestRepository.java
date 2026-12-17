package net.bouroumana.ordermanagement.returnrequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long>,
        JpaSpecificationExecutor<ReturnRequest> {

    /** Lists load the order, its owner and the deciding admin in the same query (no N+1). */
    @Override
    @EntityGraph(attributePaths = {"order", "order.user", "decidedBy"})
    Page<ReturnRequest> findAll(Specification<ReturnRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "order.user", "decidedBy"})
    Optional<ReturnRequest> findWithOrderById(Long id);

    /** Someone else's return request is "not found" (C6). */
    @EntityGraph(attributePaths = {"order", "order.user", "decidedBy"})
    Optional<ReturnRequest> findByIdAndOrderUserId(Long id, Long userId);

    /** The requests of one order, newest first (shown in the order's details). */
    @EntityGraph(attributePaths = {"order", "order.user", "decidedBy"})
    List<ReturnRequest> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    @Query("select distinct r.status from ReturnRequest r where r.order.id = :orderId")
    Set<ReturnRequestStatus> findStatusesByOrderId(@Param("orderId") Long orderId);

    /** Which of these orders have a request in this status: one query for a whole page of orders. */
    @Query("select r.order.id from ReturnRequest r where r.status = :status and r.order.id in :orderIds")
    Set<Long> findOrderIdsWithStatus(@Param("orderIds") Collection<Long> orderIds,
                                     @Param("status") ReturnRequestStatus status);

    /** Pending requests of a user, withdrawn when the account is closed (R5). */
    List<ReturnRequest> findByOrderUserIdAndStatus(Long userId, ReturnRequestStatus status);

    long countByStatus(ReturnRequestStatus status);
}
