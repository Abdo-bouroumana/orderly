package net.bouroumana.ordermanagement.notification;

import net.bouroumana.ordermanagement.audit.AuditTargetType;

import java.time.Instant;

/**
 * One notification as sent to the frontend (docs/api-contract.md, Notification).
 * The message is ready to display; target says which page to open on click.
 */
public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        Target target,
        Instant createdAt,
        Instant readAt) {

    public record Target(AuditTargetType type, Long id) {
    }

    /** GET /api/me/notifications/unread-count */
    public record UnreadCount(long count) {
    }

    static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                NotificationMessages.message(notification.getType(), notification.getData()),
                new Target(notification.getTargetType(), notification.getTargetId()),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
