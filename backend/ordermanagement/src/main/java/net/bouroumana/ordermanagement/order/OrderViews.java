package net.bouroumana.ordermanagement.order;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditLogRepository;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.returnrequest.ReturnPolicy;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequest;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestRepository;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestResponse;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestStatus;
import net.bouroumana.ordermanagement.user.UserRef;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Turns orders into the response DTOs, for the owner's view or an admin's view.
 * The two views differ in allowedActions (OrderPolicy) and in the history (admins only).
 */
@Component
@RequiredArgsConstructor
public class OrderViews {

    private final OrderPolicy orderPolicy;
    private final ReturnPolicy returnPolicy;
    private final ReturnRequestRepository returnRequestRepository;
    private final AuditLogRepository auditLogRepository;

    public PageResponse<OrderSummary> ownerPage(Page<Order> orders) {
        Set<Long> pending = ordersWithPendingReturn(orders);
        return PageResponse.from(orders.map(order -> {
            boolean hasPending = pending.contains(order.getId());
            return OrderSummary.from(order, hasPending, orderPolicy.ownerActions(order, hasPending));
        }));
    }

    public PageResponse<OrderSummary> adminPage(Page<Order> orders, AuthenticatedUser admin) {
        Set<Long> pending = ordersWithPendingReturn(orders);
        return PageResponse.from(orders.map(order ->
                OrderSummary.from(order, pending.contains(order.getId()), orderPolicy.adminActions(order, admin))));
    }

    public OrderDetails ownerDetails(Order order) {
        List<ReturnRequest> returns = returnRequestRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        List<ReturnRequestResponse> returnViews = returns.stream()
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.ownerActions(r)))
                .toList();
        return details(order, returnViews, List.of(), orderPolicy.ownerActions(order, hasPending(returns)));
    }

    public OrderDetails adminDetails(Order order, AuthenticatedUser admin) {
        List<ReturnRequestResponse> returnViews = returnRequestRepository
                .findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.adminActions(r, admin)))
                .toList();
        List<OrderDetails.HistoryEntry> history = auditLogRepository
                .findByTargetTypeAndTargetIdOrderByCreatedAtAscIdAsc(AuditTargetType.ORDER, order.getId()).stream()
                .map(entry -> new OrderDetails.HistoryEntry(entry.getAction(), UserRef.from(entry.getActor()),
                        entry.getCreatedAt(), entry.getDetails()))
                .toList();
        return details(order, returnViews, history, orderPolicy.adminActions(order, admin));
    }

    private OrderDetails details(Order order, List<ReturnRequestResponse> returns,
                                 List<OrderDetails.HistoryEntry> history, Set<OrderAction> allowedActions) {
        return new OrderDetails(
                order.getId(),
                order.getTitle(),
                order.getType(),
                order.getQuantity(),
                order.getComment(),
                order.getStatus(),
                UserRef.from(order.getUser()),
                UserRef.from(order.getCreatedBy()),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getDeliveredAt(),
                orderPolicy.returnWindowEndsAt(order),
                order.getCancelledAt(),
                UserRef.from(order.getCancelledBy()),
                order.getCancelReason(),
                returns,
                history,
                allowedActions);
    }

    /** One query for the whole page, instead of one per order. */
    private Set<Long> ordersWithPendingReturn(Page<Order> orders) {
        List<Long> ids = orders.getContent().stream().map(Order::getId).toList();
        if (ids.isEmpty()) {
            return Set.of();
        }
        return returnRequestRepository.findOrderIdsWithStatus(ids, ReturnRequestStatus.PENDING);
    }

    private static boolean hasPending(List<ReturnRequest> returns) {
        return returns.stream().anyMatch(r -> r.getStatus() == ReturnRequestStatus.PENDING);
    }
}
