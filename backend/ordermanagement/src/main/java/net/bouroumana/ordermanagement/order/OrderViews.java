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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
        Set<Long> pending = ordersWithReturn(orders, ReturnRequestStatus.PENDING);
        Set<Long> accepted = ordersWithReturn(orders, ReturnRequestStatus.ACCEPTED);
        return PageResponse.from(orders.map(order -> {
            // Only these two statuses change what the owner can do
            Set<ReturnRequestStatus> returns = EnumSet.noneOf(ReturnRequestStatus.class);
            if (pending.contains(order.getId())) {
                returns.add(ReturnRequestStatus.PENDING);
            }
            if (accepted.contains(order.getId())) {
                returns.add(ReturnRequestStatus.ACCEPTED);
            }
            return OrderSummary.from(order, pending.contains(order.getId()), orderPolicy.ownerActions(order, returns));
        }));
    }

    public PageResponse<OrderSummary> adminPage(Page<Order> orders, AuthenticatedUser admin) {
        Set<Long> pending = ordersWithReturn(orders, ReturnRequestStatus.PENDING);
        return PageResponse.from(orders.map(order ->
                OrderSummary.from(order, pending.contains(order.getId()), orderPolicy.adminActions(order, admin))));
    }

    public OrderDetails ownerDetails(Order order) {
        List<ReturnRequest> returns = returnRequestRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        List<ReturnRequestResponse> returnViews = returns.stream()
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.ownerActions(r)))
                .toList();
        Set<ReturnRequestStatus> statuses = returns.stream().map(ReturnRequest::getStatus).collect(Collectors.toSet());
        return details(order, returnViews, List.of(), orderPolicy.ownerActions(order, statuses));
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
    private Set<Long> ordersWithReturn(Page<Order> orders, ReturnRequestStatus status) {
        List<Long> ids = orders.getContent().stream().map(Order::getId).toList();
        if (ids.isEmpty()) {
            return Set.of();
        }
        return returnRequestRepository.findOrderIdsWithStatus(ids, status);
    }
}
