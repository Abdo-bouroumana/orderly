package net.bouroumana.ordermanagement.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
public class AuditLog {
    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User actor;

    private String action;

    private String targetType;

    private Long targetId;

    private String ip_address;

    @CreationTimestamp
    private Instant createdAt;



}
