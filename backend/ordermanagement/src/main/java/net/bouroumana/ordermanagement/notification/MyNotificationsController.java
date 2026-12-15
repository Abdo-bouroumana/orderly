package net.bouroumana.ordermanagement.notification;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The bell (contract, section 10). Always limited to the caller's own notifications. */
@RestController
@RequestMapping("/api/me/notifications")
@RequiredArgsConstructor
public class MyNotificationsController {

    private final NotificationService notificationService;

    /** Newest first; the id settles the order of two notifications created at the same instant. */
    @GetMapping
    public PageResponse<NotificationResponse> list(@AuthenticationPrincipal AuthenticatedUser me,
                                                   @RequestParam(defaultValue = "false") boolean unread,
                                                   @PageableDefault(size = 20, sort = {"createdAt", "id"},
                                                           direction = Sort.Direction.DESC) Pageable pageable) {
        return notificationService.list(me, unread, pageable);
    }

    /** Asked for every 60 seconds by each open page (C9). */
    @GetMapping("/unread-count")
    public NotificationResponse.UnreadCount unreadCount(@AuthenticationPrincipal AuthenticatedUser me) {
        return new NotificationResponse.UnreadCount(notificationService.unreadCount(me));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long id) {
        notificationService.markRead(me, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal AuthenticatedUser me) {
        notificationService.markAllRead(me);
        return ResponseEntity.noContent().build();
    }
}
