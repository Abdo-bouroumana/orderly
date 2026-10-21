package net.bouroumana.ordermanagement.token;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
public class PasswordToken {
    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private TokenType tokenType;

    private String tokenHash;

    @CreationTimestamp
    private Instant createdAt;

    private Instant expiresAt;

    private Instant usedAt;

    private Instant revokedAt;

}
