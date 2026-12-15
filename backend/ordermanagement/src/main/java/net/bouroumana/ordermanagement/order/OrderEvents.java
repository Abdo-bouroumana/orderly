package net.bouroumana.ordermanagement.order;

/**
 * What happened to an order, announced by the order services inside their transaction.
 * They don't know who listens (the notifications do). Plain values, never entities.
 */
public final class OrderEvents {

    private OrderEvents() {
    }

    /** O1. actorId is the owner, or the admin who ordered on their behalf. */
    public record Created(Long orderId, String title, Long ownerId, Long actorId) {
    }

    /** O3, O4, and O5/O6 when an admin cancels (reason is null otherwise). Not sent when the owner cancels. */
    public record StatusChangedByAdmin(Long orderId, String title, Long ownerId, OrderStatus status, String reason) {
    }

    /** O2, when an admin really changed something. */
    public record EditedByAdmin(Long orderId, String title, Long ownerId) {
    }
}
