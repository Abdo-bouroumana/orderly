package net.bouroumana.ordermanagement.dashboard;

import net.bouroumana.ordermanagement.order.OrderSummary;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestResponse;

import java.util.List;
import java.util.Map;

/** GET /api/admin/dashboard (docs/api-contract.md, Dashboard; DSH-01..04). */
public record DashboardResponse(
        Map<String, Long> users,
        Map<String, Long> orders,
        long pendingReturnRequests,
        List<OrderSummary> recentOrders,
        List<ReturnRequestResponse> recentReturnRequests) {
}
