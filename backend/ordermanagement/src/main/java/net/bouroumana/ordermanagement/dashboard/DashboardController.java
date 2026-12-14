package net.bouroumana.ordermanagement.dashboard;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.order.AdminOrderService;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestService;
import net.bouroumana.ordermanagement.user.AdminUserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin dashboard (contract, section 9). It only assembles numbers and lists that the
 * feature services already know how to produce: it has no rules of its own.
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final int RECENT_COUNT = 5;

    private final AdminUserService adminUserService;
    private final AdminOrderService adminOrderService;
    private final ReturnRequestService returnRequestService;

    @GetMapping
    public DashboardResponse dashboard(@AuthenticationPrincipal AuthenticatedUser admin) {
        return new DashboardResponse(
                adminUserService.countByStatus(),
                adminOrderService.countByStatus(),
                returnRequestService.countPending(),
                adminOrderService.recent(admin, RECENT_COUNT),
                returnRequestService.recent(admin, RECENT_COUNT));
    }
}
