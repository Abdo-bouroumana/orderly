package net.bouroumana.ordermanagement.order;

import net.bouroumana.ordermanagement.user.UserRef;

import java.time.Instant;
import java.util.Set;

/** An order in a list (docs/api-contract.md, OrderSummary). */
public record OrderSummary(
        Long id,
        String title,
        OrderType type,
        Integer quantity,
        OrderStatus status,
        UserRef owner,
        Instant createdAt,
        boolean hasPendingReturn,
        Set<OrderAction> allowedActions) {

    static OrderSummary from(Order order, boolean hasPendingReturn, Set<OrderAction> allowedActions) {
        return new OrderSummary(
                order.getId(),
                order.getTitle(),
                order.getType(),
                order.getQuantity(),
                order.getStatus(),
                UserRef.from(order.getUser()),
                order.getCreatedAt(),
                hasPendingReturn,
                allowedActions);
    }
}
