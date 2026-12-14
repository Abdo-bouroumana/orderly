package net.bouroumana.ordermanagement.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** User management (contract, section 6). ADMIN only. */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUsersController {

    private final AdminUserService adminUserService;

    @GetMapping
    public PageResponse<UserSummary> list(@AuthenticationPrincipal AuthenticatedUser admin,
                                          @ModelAttribute UserRequests.Filter filter,
                                          @PageableDefault(size = 20, sort = "createdAt",
                                                  direction = Sort.Direction.DESC) Pageable pageable) {
        return adminUserService.list(admin, filter, pageable);
    }

    @PostMapping
    public ResponseEntity<UserSummary> create(@AuthenticationPrincipal AuthenticatedUser admin,
                                              @Valid @RequestBody UserRequests.Create request) {
        UserSummary user = adminUserService.create(admin, request);
        return ResponseEntity.created(URI.create("/api/admin/users/" + user.id())).body(user);
    }

    @GetMapping("/{id}")
    public UserSummary get(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminUserService.get(admin, id);
    }

    @PutMapping("/{id}")
    public UserSummary update(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                              @Valid @RequestBody UserRequests.Update request) {
        return adminUserService.update(admin, id, request);
    }

    @PostMapping("/{id}/deactivate")
    public UserSummary deactivate(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminUserService.deactivate(admin, id);
    }

    @PostMapping("/{id}/reactivate")
    public UserSummary reactivate(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminUserService.reactivate(admin, id);
    }

    /** A soft delete: for the caller the user is gone, the row is kept (USR-04). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        adminUserService.delete(admin, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    public UserSummary restore(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return adminUserService.restore(admin, id);
    }

    @PostMapping("/{id}/resend-invitation")
    public ResponseEntity<Void> resendInvitation(@AuthenticationPrincipal AuthenticatedUser admin,
                                                 @PathVariable Long id) {
        adminUserService.resendInvitation(admin, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/send-password-reset")
    public ResponseEntity<Void> sendPasswordReset(@AuthenticationPrincipal AuthenticatedUser admin,
                                                  @PathVariable Long id) {
        adminUserService.sendPasswordReset(admin, id);
        return ResponseEntity.noContent().build();
    }
}
