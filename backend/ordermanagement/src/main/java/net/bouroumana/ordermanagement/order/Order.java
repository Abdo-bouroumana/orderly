package net.bouroumana.ordermanagement.order;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "orders")
@Getter
@Setter
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PENDING;

    @Enumerated(EnumType.STRING)
    private OrderType type;

    private Integer quantity;

    private String comment;

    @CreationTimestamp
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @UpdateTimestamp
    private Instant updatedAt;
    private Instant deliveredAt;
    private Instant cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private User cancelledBy;

    private String cancelReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    // State changes (state-diagrams.md, section 2). Whether they are allowed is decided by
    // OrderPolicy; these methods only apply them, the same way from every code path.

    /** O3: PENDING -> CONFIRMED. */
    public void confirm() {
        this.status = OrderStatus.CONFIRMED;
    }

    /** O4: CONFIRMED -> DELIVERED. The delivery date starts the 7-day return window. */
    public void deliver(Instant at) {
        this.status = OrderStatus.DELIVERED;
        this.deliveredAt = at;
    }

    /** O5, O6, O7: -> CANCELLED. cancelledBy is null for an automatic cancellation. */
    public void cancel(User by, String reason, Instant at) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledBy = by;
        this.cancelReason = reason;
        this.cancelledAt = at;
    }

    public boolean belongsTo(Long userId) {
        return user.getId().equals(userId);
    }
}
