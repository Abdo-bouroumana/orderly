package net.bouroumana.ordermanagement.order;

/** What a caller can do to an order (docs/api-contract.md, section 1.8). */
public enum OrderAction {
    EDIT,
    CANCEL,
    CONFIRM,
    DELIVER,
    REQUEST_RETURN
}
