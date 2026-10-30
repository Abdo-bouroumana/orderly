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
@Table(name = "password_tokens")
public class PasswordToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private TokenType type;

//    @JoinColumn(name = "token_hash")
    private String tokenHash;

    @CreationTimestamp
    private Instant createdAt;

    private Instant expiresAt;

    private Instant usedAt;

    private Instant revokedAt;

}
