package net.bouroumana.ordermanagement.notification;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.common.web.SortGuard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;

/** The bell: a user reads their own notifications and marks them as read (NOT-11). */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "id");

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(AuthenticatedUser me, boolean unreadOnly, Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        Page<Notification> page = unreadOnly
                ? notificationRepository.findByUserIdAndReadAtIsNull(me.id(), pageable)
                : notificationRepository.findByUserId(me.id(), pageable);
        return PageResponse.from(page.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthenticatedUser me) {
        return notificationRepository.countByUserIdAndReadAtIsNull(me.id());
    }

    /** Reading twice is fine: the first read_at is kept. Someone else's is "not found" (C6). */
    @Transactional
    public void markRead(AuthenticatedUser me, Long id) {
        if (!notificationRepository.existsByIdAndUserId(id, me.id())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Notification not found.");
        }
        notificationRepository.markRead(id, me.id(), Instant.now(clock));
    }

    @Transactional
    public void markAllRead(AuthenticatedUser me) {
        notificationRepository.markAllRead(me.id(), Instant.now(clock));
    }
}
