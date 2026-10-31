package net.bouroumana.ordermanagement.common.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Every error the API can return (docs/api-contract.md, section 1.7).
 * The title is a short headline shown to the user; the specifics go in the detail.
 */
@Getter
public enum ErrorCode {
    // 400
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Invalid data"),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "Invalid request"),

    // 401
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Wrong email or password"),
    ACCOUNT_NOT_ACTIVE(HttpStatus.UNAUTHORIZED, "Account not active"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Not signed in"),

    // 403
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied"),
    CSRF_INVALID(HttpStatus.FORBIDDEN, "Invalid security token"),
    OWN_ORDER(HttpStatus.FORBIDDEN, "Not allowed on your own order"),
    OWN_ACCOUNT(HttpStatus.FORBIDDEN, "Not allowed on your own account"),
    FOUNDER_PROTECTED(HttpStatus.FORBIDDEN, "Founder account is protected"),
    FOUNDER_HAS_NO_ORDERS(HttpStatus.FORBIDDEN, "Founder account can't have orders"),

    // 404
    NOT_FOUND(HttpStatus.NOT_FOUND, "Not found"),

    // 409
    EMAIL_ALREADY_USED(HttpStatus.CONFLICT, "Email already used"),
    INVALID_TOKEN(HttpStatus.CONFLICT, "This link is no longer valid"),
    WRONG_CURRENT_PASSWORD(HttpStatus.CONFLICT, "Wrong current password"),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "Action not allowed in this status"),
    ORDER_NOT_EDITABLE(HttpStatus.CONFLICT, "Order can't be edited"),
    RETURN_NOT_ALLOWED(HttpStatus.CONFLICT, "Return not allowed"),
    RETURN_WINDOW_CLOSED(HttpStatus.CONFLICT, "Return period is over"),
    RETURN_ALREADY_PENDING(HttpStatus.CONFLICT, "A return request is already pending"),
    USER_NOT_ACTIVE(HttpStatus.CONFLICT, "User not active"),

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }
}
