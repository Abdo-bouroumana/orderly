package net.bouroumana.ordermanagement.returnrequest;

import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

/**
 * The return request rules (state-diagrams.md, section 3), used both for allowedActions
 * and to check each action. Creating a request is an order action (OrderPolicy).
 */
@Component
public class ReturnPolicy {

    public Set<ReturnAction> ownerActions(ReturnRequest request) {
        return isPending(request) ? EnumSet.of(ReturnAction.WITHDRAW) : EnumSet.noneOf(ReturnAction.class);
    }

    public Set<ReturnAction> adminActions(ReturnRequest request, AuthenticatedUser admin) {
        if (isOwnOrder(request, admin) || !isPending(request)) {
            return EnumSet.noneOf(ReturnAction.class);
        }
        return EnumSet.of(ReturnAction.ACCEPT, ReturnAction.REJECT);
    }

    public void requireOwnerCanWithdraw(ReturnRequest request) {
        if (!isPending(request)) {
            throw notPending(request);
        }
    }

    /** ACCEPT or REJECT: never on a return for the admin's own order (four-eyes, ORD-11). */
    public void requireAdminCanDecide(ReturnRequest request, AuthenticatedUser admin) {
        if (isOwnOrder(request, admin)) {
            throw new BusinessException(ErrorCode.OWN_ORDER,
                    "This return is for your own order: another admin must decide.");
        }
        if (!isPending(request)) {
            throw notPending(request);
        }
    }

    private static boolean isPending(ReturnRequest request) {
        return request.getStatus() == ReturnRequestStatus.PENDING;
    }

    private static boolean isOwnOrder(ReturnRequest request, AuthenticatedUser admin) {
        return request.getOrder().belongsTo(admin.id());
    }

    private static BusinessException notPending(ReturnRequest request) {
        return new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                "This return request is already " + request.getStatus() + ".");
    }
}
