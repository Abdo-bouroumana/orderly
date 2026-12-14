package net.bouroumana.ordermanagement.audit;

/**
 * The actions recorded in the audit log (requirements.md, section 9).
 * New actions are added with the features that perform them.
 */
public enum AuditAction {
    LOGIN_SUCCESS,
    LOGIN_FAILED
}
