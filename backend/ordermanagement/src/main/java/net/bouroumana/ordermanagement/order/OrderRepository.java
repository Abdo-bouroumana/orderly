package net.bouroumana.ordermanagement.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    /**
     * Lists load each order's owner in the same query. Without the entity graph, showing
     * 20 orders would run 1 query for the orders and 20 more for their owners (N+1).
     */
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    /** WHERE id = ? AND user_id = ?: someone else's order is "not found" (C6). */
    @EntityGraph(attributePaths = {"user", "createdBy", "cancelledBy"})
    Optional<Order> findByIdAndUserId(Long id, Long userId);

    /** One order with the people it mentions (the words between "find" and "By" are ignored). */
    @EntityGraph(attributePaths = {"user", "createdBy", "cancelledBy"})
    Optional<Order> findWithPeopleById(Long id);

    /** Open orders of a user, cancelled when the account is closed (O7). */
    List<Order> findByUserIdAndStatusIn(Long userId, Collection<OrderStatus> statuses);

    long countByStatus(OrderStatus status);
}
