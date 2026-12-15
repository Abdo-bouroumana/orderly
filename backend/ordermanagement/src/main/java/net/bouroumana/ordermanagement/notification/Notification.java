package net.bouroumana.ordermanagement.notification;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

/**
 * One line under a user's bell. It has no setters: what a notification says never changes.
 * Only readAt does, through NotificationRepository's queries (the database account can't
 * update any other column, see V8).
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // for Hibernate
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    private AuditTargetType targetType;

    private Long targetId;

    /** Text values only: an enum here would differ from the stored JSON (the audit log bug of Phase 5). */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> data;

    @CreationTimestamp
    private Instant createdAt;

    private Instant readAt;

    public Notification(User user, NotificationType type, AuditTargetType targetType, Long targetId,
                        Map<String, String> data) {
        this.user = user;
        this.type = type;
        this.targetType = targetType;
        this.targetId = targetId;
        this.data = data;
    }
}
