package net.bouroumana.ordermanagement.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;

import java.time.Instant;

/**
 * An audit entry. @Immutable: Hibernate never sends an UPDATE for it (AUD-02), even if a
 * field looks changed. The database enforces the same rule: the app account can only
 * INSERT and SELECT on audit_log (V7).
 */
@Entity
@Immutable
@Getter
@Setter
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    private String action;

    @Enumerated(EnumType.STRING)
    private AuditTargetType targetType;

    private Long targetId;

    private String ipAddress;

    @CreationTimestamp
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> details;

}
