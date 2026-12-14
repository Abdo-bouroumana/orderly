package net.bouroumana.ordermanagement.returnrequest;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import net.bouroumana.ordermanagement.order.Order;
import net.bouroumana.ordermanagement.user.User;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
@Table(name = "return_requests")
public class ReturnRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    private String reason;

    @Enumerated(EnumType.STRING)
    private ReturnRequestStatus status =  ReturnRequestStatus.PENDING;

    private String adminComment;

    @CreationTimestamp
    private Instant createdAt;

    private Instant decidedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    // State changes (state-diagrams.md, section 3). Whether they are allowed is decided by
    // ReturnPolicy. Each one matches the CHECK constraints of V4 (decided_by only for an admin decision).

    /** R2: PENDING -> ACCEPTED. */
    public void accept(User admin, String comment, Instant at) {
        this.status = ReturnRequestStatus.ACCEPTED;
        this.decidedBy = admin;
        this.adminComment = comment;
        this.decidedAt = at;
    }

    /** R3: PENDING -> REJECTED. The comment (the reason) is required. */
    public void reject(User admin, String comment, Instant at) {
        this.status = ReturnRequestStatus.REJECTED;
        this.decidedBy = admin;
        this.adminComment = comment;
        this.decidedAt = at;
    }

    /** R4, R5: PENDING -> WITHDRAWN, by the owner or automatically. Not an admin decision. */
    public void withdraw(Instant at) {
        this.status = ReturnRequestStatus.WITHDRAWN;
        this.decidedAt = at;
    }
}
