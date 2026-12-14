package net.bouroumana.ordermanagement.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The request bodies of the order endpoints (docs/api-contract.md, OrderCreate / OrderUpdate).
 * Text is trimmed when the JSON is read, before validation: "  " is then caught by @NotBlank.
 */
public final class OrderRequests {

    private OrderRequests() {
    }

    /** POST /api/me/orders */
    @QuantityMatchesType
    public record Create(
            @NotBlank(message = "Title is required.")
            @Size(max = 150, message = "Title must be at most 150 characters.")
            String title,

            @NotNull(message = "Type is required.")
            OrderType type,

            Integer quantity,

            @NotBlank(message = "Please explain why you need this.")
            @Size(max = 2000, message = "Comment must be at most 2000 characters.")
            String comment) implements QuantityMatchesType.Checked {

        public Create {
            title = trim(title);
            comment = trim(comment);
        }
    }

    /** POST /api/admin/orders: the same, for another user (ORD-04). */
    @QuantityMatchesType
    public record CreateFor(
            @NotNull(message = "The user is required.")
            Long userId,

            @NotBlank(message = "Title is required.")
            @Size(max = 150, message = "Title must be at most 150 characters.")
            String title,

            @NotNull(message = "Type is required.")
            OrderType type,

            Integer quantity,

            @NotBlank(message = "Please explain why the user needs this.")
            @Size(max = 2000, message = "Comment must be at most 2000 characters.")
            String comment) implements QuantityMatchesType.Checked {

        public CreateFor {
            title = trim(title);
            comment = trim(comment);
        }
    }

    /**
     * PUT .../orders/{id}. No type: it can never change (ORD-06). The quantity rule is checked
     * by the service, which knows the order's type.
     */
    public record Update(
            @NotBlank(message = "Title is required.")
            @Size(max = 150, message = "Title must be at most 150 characters.")
            String title,

            Integer quantity,

            @NotBlank(message = "Please explain why you need this.")
            @Size(max = 2000, message = "Comment must be at most 2000 characters.")
            String comment) {

        public Update {
            title = trim(title);
            comment = trim(comment);
        }
    }

    /** POST .../cancel. Optional for the owner, required for an admin (checked by the service). */
    public record Cancel(
            @Size(max = 1000, message = "Reason must be at most 1000 characters.")
            String reason) {

        public Cancel {
            reason = trim(reason);
            if (reason != null && reason.isEmpty()) {
                reason = null;
            }
        }
    }

    static String trim(String text) {
        return text == null ? null : text.trim();
    }
}
