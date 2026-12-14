package net.bouroumana.ordermanagement.order;

import net.bouroumana.ordermanagement.returnrequest.ReturnRequestResponse;
import net.bouroumana.ordermanagement.user.UserRef;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One order with everything about it (docs/api-contract.md, OrderDetails).
 * history is filled only for admins; for the owner it's an empty list.
 */
public record OrderDetails(
        Long id,
        String title,
        OrderType type,
        Integer quantity,
        String comment,
        OrderStatus status,
        UserRef owner,
        UserRef createdBy,
        Instant createdAt,
        Instant updatedAt,
        Instant deliveredAt,
        Instant returnWindowEndsAt,
        Instant cancelledAt,
        UserRef cancelledBy,
        String cancelReason,
        List<ReturnRequestResponse> returnRequests,
        List<HistoryEntry> history,
        Set<OrderAction> allowedActions) {

    /** One line of the order's history, taken from the audit log (D5). */
    public record HistoryEntry(String action, UserRef by, Instant at, Map<String, Object> details) {
    }
}
