package net.bouroumana.ordermanagement.returnrequest;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "My return requests" (contract, section 5). Created from an order: POST /api/me/orders/{id}/return-requests. */
@RestController
@RequestMapping("/api/me/return-requests")
@RequiredArgsConstructor
public class MyReturnRequestsController {

    private final ReturnRequestService returnRequestService;

    @GetMapping
    public PageResponse<ReturnRequestResponse> list(@AuthenticationPrincipal AuthenticatedUser me,
                                                    @ModelAttribute ReturnRequests.MineFilter filter,
                                                    @PageableDefault(size = 20, sort = "createdAt",
                                                            direction = Sort.Direction.DESC) Pageable pageable) {
        return returnRequestService.listMine(me, filter, pageable);
    }

    @PostMapping("/{id}/withdraw")
    public ReturnRequestResponse withdraw(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id) {
        return returnRequestService.withdraw(me, id);
    }
}
