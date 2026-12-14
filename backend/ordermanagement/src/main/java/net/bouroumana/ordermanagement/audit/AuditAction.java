package net.bouroumana.ordermanagement.audit;

/**
 * The actions recorded in the audit log (requirements.md, section 9;
 * state-diagrams.md for the names of each transition).
 */
public enum AuditAction {
    // Authentication
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    PASSWORD_CHANGED,
    PASSWORD_RESET_REQUESTED,
    PASSWORD_RESET_COMPLETED,

    // Accounts
    USER_CREATED,
    INVITATION_RESENT,
    INVITATION_ACCEPTED,
    USER_EDITED,
    USER_ACTIVATED,
    USER_DEACTIVATED,
    USER_DELETED,
    USER_RESTORED,
    PASSWORD_RESET_SENT,

    // Orders
    ORDER_CREATED,
    ORDER_EDITED,
    ORDER_CANCELLED,
    ORDER_STATUS_CHANGED,
    ORDER_AUTO_CANCELLED,

    // Returns
    RETURN_REQUESTED,
    RETURN_ACCEPTED,
    RETURN_REJECTED,
    RETURN_WITHDRAWN,
    RETURN_AUTO_WITHDRAWN
}
