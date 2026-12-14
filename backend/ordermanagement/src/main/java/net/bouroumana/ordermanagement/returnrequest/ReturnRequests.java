package net.bouroumana.ordermanagement.returnrequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;

/** Request bodies and list filters of the return request endpoints. */
public final class ReturnRequests {

    private ReturnRequests() {
    }

    /** POST /api/me/orders/{id}/return-requests (RET-02: an explanation is required). */
    public record Create(
            @NotBlank(message = "Please explain the problem.")
            @Size(max = 2000, message = "Reason must be at most 2000 characters.")
            String reason) {

        public Create {
            reason = reason == null ? null : reason.trim();
        }
    }

    /** POST .../accept (comment optional) and .../reject (comment required, checked by the service). */
    public record Decision(
            @Size(max = 2000, message = "Comment must be at most 2000 characters.")
            String comment) {

        public Decision {
            comment = comment == null || comment.isBlank() ? null : comment.trim();
        }
    }

    /** GET /api/me/return-requests?status= */
    public record MineFilter(ReturnRequestStatus status) {
    }

    /** GET /api/admin/return-requests?status=&firstName=&lastName=&from=&to= (creation date). */
    public record AllFilter(
            ReturnRequestStatus status,
            String firstName,
            String lastName,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
    }
}
