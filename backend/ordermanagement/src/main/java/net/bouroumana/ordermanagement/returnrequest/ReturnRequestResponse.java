package net.bouroumana.ordermanagement.returnrequest;

import net.bouroumana.ordermanagement.order.Order;
import net.bouroumana.ordermanagement.user.UserRef;

import java.time.Instant;
import java.util.Set;

/** A return request as sent to the frontend (docs/api-contract.md, ReturnRequest). */
public record ReturnRequestResponse(
        Long id,
        OrderRef order,
        String reason,
        ReturnRequestStatus status,
        String adminComment,
        Instant createdAt,
        Instant decidedAt,
        UserRef decidedBy,
        Set<ReturnAction> allowedActions) {

    /** The order a return request is about, with its owner. */
    public record OrderRef(Long id, String title, UserRef owner) {

        static OrderRef from(Order order) {
            return new OrderRef(order.getId(), order.getTitle(), UserRef.from(order.getUser()));
        }
    }

    public static ReturnRequestResponse from(ReturnRequest request, Set<ReturnAction> allowedActions) {
        return new ReturnRequestResponse(
                request.getId(),
                OrderRef.from(request.getOrder()),
                request.getReason(),
                request.getStatus(),
                request.getAdminComment(),
                request.getCreatedAt(),
                request.getDecidedAt(),
                UserRef.from(request.getDecidedBy()),
                allowedActions);
    }
}
