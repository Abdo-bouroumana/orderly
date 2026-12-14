package net.bouroumana.ordermanagement.user;

/** What an admin can do to a user account (docs/api-contract.md, section 1.8). */
public enum UserAction {
    EDIT,
    CHANGE_ROLE,
    DEACTIVATE,
    REACTIVATE,
    DELETE,
    RESTORE,
    RESEND_INVITATION,
    SEND_PASSWORD_RESET
}
