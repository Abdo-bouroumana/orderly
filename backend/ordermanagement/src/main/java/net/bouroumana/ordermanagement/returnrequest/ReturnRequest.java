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

}
