package net.bouroumana.ordermanagement.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Order management (contract, section 7). ADMIN only: /api/admin/** in SecurityConfig. */
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrdersController {

    private final AdminOrderService adminOrderService;

    @GetMapping
    public PageResponse<OrderSummary> list(@AuthenticationPrincipal AuthenticatedUser admin,
                                           @ModelAttribute OrderFilters.All filter,
                                           @PageableDefault(size = 20, sort = "createdAt",
                                                   direction = Sort.Direction.DESC) Pageable pageable) {
        return adminOrderService.list(admin, filter, pageable);
    }

    @PostMapping
    public ResponseEntity<OrderDetails> create(@AuthenticationPrincipal AuthenticatedUser admin,
                                               @Valid @RequestBody OrderRequests.CreateFor request) {
        OrderDetails order = adminOrderService.create(admin, request);
        return ResponseEntity.created(URI.create("/api/admin/orders/" + order.id())).body(order);
    }

    @GetMapping("/{id}")
    public OrderDetails get(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminOrderService.get(admin, id);
    }

    @PutMapping("/{id}")
    public OrderDetails update(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                               @Valid @RequestBody OrderRequests.Update request) {
        return adminOrderService.update(admin, id, request);
    }

    @PostMapping("/{id}/confirm")
    public OrderDetails confirm(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminOrderService.confirm(admin, id);
    }

    @PostMapping("/{id}/deliver")
    public OrderDetails deliver(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminOrderService.deliver(admin, id);
    }

    /** The body is required by the contract, but the service reports a missing reason on its field. */
    @PostMapping("/{id}/cancel")
    public OrderDetails cancel(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                               @Valid @RequestBody(required = false) OrderRequests.Cancel request) {
        return adminOrderService.cancel(admin, id, request);
    }
}
