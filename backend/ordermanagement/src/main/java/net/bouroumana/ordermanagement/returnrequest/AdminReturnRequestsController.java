package net.bouroumana.ordermanagement.returnrequest;

import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Return request management (contract, section 8). ADMIN only. */
@RestController
@RequestMapping("/api/admin/return-requests")
@RequiredArgsConstructor
public class AdminReturnRequestsController {

    private final ReturnRequestService returnRequestService;

    @GetMapping
    public PageResponse<ReturnRequestResponse> list(@AuthenticationPrincipal AuthenticatedUser admin,
                                                    @ModelAttribute ReturnRequests.AllFilter filter,
                                                    @PageableDefault(size = 20, sort = "createdAt",
                                                            direction = Sort.Direction.DESC) Pageable pageable) {
        return returnRequestService.listAll(admin, filter, pageable);
    }

    @GetMapping("/{id}")
    public ReturnRequestResponse get(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return returnRequestService.get(admin, id);
    }

    @PostMapping("/{id}/accept")
    public ReturnRequestResponse accept(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                                        @Valid @RequestBody(required = false) ReturnRequests.Decision body) {
        return returnRequestService.accept(admin, id, body);
    }

    @PostMapping("/{id}/reject")
    public ReturnRequestResponse reject(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                                        @Valid @RequestBody(required = false) ReturnRequests.Decision body) {
        return returnRequestService.reject(admin, id, body);
    }
}
