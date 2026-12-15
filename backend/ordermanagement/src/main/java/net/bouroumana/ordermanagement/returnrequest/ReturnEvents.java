package net.bouroumana.ordermanagement.returnrequest;

/** What happened to a return request, announced inside its transaction. Plain values, never entities. */
public final class ReturnEvents {

    private ReturnEvents() {
    }

    /** R1. */
    public record Requested(Long requestId, String orderTitle, Long ownerId) {
    }

    /** R2, R3: status is ACCEPTED or REJECTED. The comment is optional when accepted. */
    public record Decided(Long requestId, String orderTitle, Long ownerId, ReturnRequestStatus status,
                          String comment) {
    }
}
