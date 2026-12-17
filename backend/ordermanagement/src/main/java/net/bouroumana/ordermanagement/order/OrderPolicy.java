package net.bouroumana.ordermanagement.order;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * The order rules, in one place. The same methods compute the allowedActions sent to the
 * frontend and check each action when it's called, so the buttons shown and the actions
 * accepted can never disagree (docs/api-contract.md, C4).
 *
 * Owner = the user the order belongs to (an admin ordering for themselves is an owner).
 * Admin = an admin acting on someone else's order: never on their own (four-eyes, ORD-11).
 */
@Component
@RequiredArgsConstructor
public class OrderPolicy {

    /** BR-05: returns are possible for 7 days after delivery. */
    public static final Duration RETURN_WINDOW = Duration.ofDays(7);

    private final Clock clock;

    // --- What the owner can do -------------------------------------------------------

    /** returns: the statuses of the return requests this order already has. */
    public Set<OrderAction> ownerActions(Order order, Set<ReturnRequestStatus> returns) {
        Set<OrderAction> actions = EnumSet.noneOf(OrderAction.class);
        if (canEdit(order)) {
            actions.add(OrderAction.EDIT);
        }
        if (canCancel(order)) {
            actions.add(OrderAction.CANCEL);
        }
        if (returnRefusal(order, returns).isEmpty()) {
            actions.add(OrderAction.REQUEST_RETURN);
        }
        return actions;
    }

    public void requireOwnerCan(Order order, OrderAction action, Set<ReturnRequestStatus> returns) {
        switch (action) {
            case EDIT -> {
                if (!canEdit(order)) {
                    throw notEditable(order);
                }
            }
            case CANCEL -> {
                if (!canCancel(order)) {
                    throw invalidTransition(order, "cancelled");
                }
            }
            case REQUEST_RETURN -> {
                Optional<ErrorCode> refusal = returnRefusal(order, returns);
                if (refusal.isPresent()) {
                    throw new BusinessException(refusal.get(), returnRefusalDetail(refusal.get()));
                }
            }
            default -> throw new IllegalArgumentException("Not an owner action: " + action);
        }
    }

    // --- What an admin can do on someone else's order --------------------------------

    public Set<OrderAction> adminActions(Order order, AuthenticatedUser admin) {
        Set<OrderAction> actions = EnumSet.noneOf(OrderAction.class);
        if (order.belongsTo(admin.id())) {
            return actions;   // their own order: only through "My orders", as an owner
        }
        if (canEdit(order)) {
            actions.add(OrderAction.EDIT);
        }
        if (order.getStatus() == OrderStatus.PENDING) {
            actions.add(OrderAction.CONFIRM);
        }
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            actions.add(OrderAction.DELIVER);
        }
        if (canCancel(order)) {
            actions.add(OrderAction.CANCEL);
        }
        return actions;
    }

    public void requireAdminCan(Order order, OrderAction action, AuthenticatedUser admin) {
        if (order.belongsTo(admin.id())) {
            throw new BusinessException(ErrorCode.OWN_ORDER,
                    "This is your own order: another admin must handle it.");
        }
        switch (action) {
            case EDIT -> {
                if (!canEdit(order)) {
                    throw notEditable(order);
                }
            }
            case CONFIRM -> {
                if (order.getStatus() != OrderStatus.PENDING) {
                    throw invalidTransition(order, "confirmed");
                }
            }
            case DELIVER -> {
                if (order.getStatus() != OrderStatus.CONFIRMED) {
                    throw invalidTransition(order, "delivered");
                }
            }
            case CANCEL -> {
                if (!canCancel(order)) {
                    throw invalidTransition(order, "cancelled");
                }
            }
            default -> throw new IllegalArgumentException("Not an admin action: " + action);
        }
    }

    // --- The return window ----------------------------------------------------------

    /** Delivery + 7 days, for a delivered PRODUCT; null otherwise (no returns possible). */
    public Instant returnWindowEndsAt(Order order) {
        if (order.getType() != OrderType.PRODUCT || order.getDeliveredAt() == null) {
            return null;
        }
        return order.getDeliveredAt().plus(RETURN_WINDOW);
    }

    // --- The rules themselves ---------------------------------------------------------

    private static boolean canEdit(Order order) {
        return order.getStatus() == OrderStatus.PENDING;
    }

    private static boolean canCancel(Order order) {
        return order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.CONFIRMED;
    }

    /** Why a return can't be requested, or empty if it can (RET-01, RET-05). */
    private Optional<ErrorCode> returnRefusal(Order order, Set<ReturnRequestStatus> returns) {
        if (order.getType() != OrderType.PRODUCT || order.getStatus() != OrderStatus.DELIVERED) {
            return Optional.of(ErrorCode.RETURN_NOT_ALLOWED);
        }
        if (returns.contains(ReturnRequestStatus.ACCEPTED)) {
            return Optional.of(ErrorCode.RETURN_ALREADY_ACCEPTED);
        }
        if (!Instant.now(clock).isBefore(returnWindowEndsAt(order))) {
            return Optional.of(ErrorCode.RETURN_WINDOW_CLOSED);
        }
        if (returns.contains(ReturnRequestStatus.PENDING)) {
            return Optional.of(ErrorCode.RETURN_ALREADY_PENDING);
        }
        return Optional.empty();
    }

    private static String returnRefusalDetail(ErrorCode code) {
        return switch (code) {
            case RETURN_NOT_ALLOWED -> "Returns are only possible for delivered products.";
            case RETURN_WINDOW_CLOSED -> "Returns are only possible within 7 days of delivery.";
            case RETURN_ALREADY_PENDING -> "A return request is already pending for this order.";
            case RETURN_ALREADY_ACCEPTED -> "A return was already accepted for this order.";
            default -> code.getTitle();
        };
    }

    private static BusinessException notEditable(Order order) {
        return new BusinessException(ErrorCode.ORDER_NOT_EDITABLE,
                "Only PENDING orders can be edited. This order is " + order.getStatus() + ".");
    }

    private static BusinessException invalidTransition(Order order, String what) {
        return new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                "A " + order.getStatus() + " order can't be " + what + ".");
    }
}
