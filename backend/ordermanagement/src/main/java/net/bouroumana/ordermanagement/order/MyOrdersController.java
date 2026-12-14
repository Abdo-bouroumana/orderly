package net.bouroumana.ordermanagement.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestResponse;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestService;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequests;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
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

/** "My orders" (contract, section 4). Every result is limited to the caller's own orders. */
@RestController
@RequestMapping("/api/me/orders")
@RequiredArgsConstructor
public class MyOrdersController {

    private final MyOrderService myOrderService;
    private final ReturnRequestService returnRequestService;

    /** Newest first. @PageableDefault's own default size is 10: it must be set to 20 here. */
    @GetMapping
    public PageResponse<OrderSummary> list(@AuthenticationPrincipal AuthenticatedUser me,
                                           @ModelAttribute OrderFilters.Mine filter,
                                           @PageableDefault(size = 20, sort = "createdAt",
                                                   direction = Sort.Direction.DESC) Pageable pageable) {
        return myOrderService.list(me, filter, pageable);
    }

    @PostMapping
    public ResponseEntity<OrderDetails> create(@AuthenticationPrincipal AuthenticatedUser me,
                                               @Valid @RequestBody OrderRequests.Create request) {
        OrderDetails order = myOrderService.create(me, request);
        return ResponseEntity.created(URI.create("/api/me/orders/" + order.id())).body(order);
    }

    @GetMapping("/{id}")
    public OrderDetails get(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id) {
        return myOrderService.get(me, id);
    }

    @PutMapping("/{id}")
    public OrderDetails update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
                               @Valid @RequestBody OrderRequests.Update request) {
        return myOrderService.update(me, id, request);
    }

    /** The body is optional: the owner may cancel without a reason. */
    @PostMapping("/{id}/cancel")
    public OrderDetails cancel(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id,
                               @Valid @RequestBody(required = false) OrderRequests.Cancel request) {
        return myOrderService.cancel(me, id, request);
    }

    @PostMapping("/{id}/return-requests")
    public ResponseEntity<ReturnRequestResponse> requestReturn(@AuthenticationPrincipal AuthenticatedUser me,
                                                               @PathVariable Long id,
                                                               @Valid @RequestBody ReturnRequests.Create request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(returnRequestService.request(me, id, request));
    }
}
