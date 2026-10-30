package net.bouroumana.ordermanagement.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;

import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name = "audit_log")
public class AuditLog {
    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    private String action;

    @Enumerated(EnumType.STRING)
    private AuditTargetType targetType;

    private Long targetId;

    private String ip_address;

    @CreationTimestamp
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> details;

}
