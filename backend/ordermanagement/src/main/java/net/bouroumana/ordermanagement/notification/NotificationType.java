package net.bouroumana.ordermanagement.notification;

/** What a notification is about. Same names as ck_notifications_type in V8. */
public enum NotificationType {
    /** NOT-03 */
    ORDER_CREATED_FOR_YOU,
    /** NOT-04 */
    ORDER_STATUS_CHANGED,
    /** NOT-07 */
    ORDER_EDITED,
    /** NOT-05 */
    RETURN_DECIDED,
    /** NOT-06 */
    ORDER_TO_REVIEW,
    /** NOT-06 */
    RETURN_TO_REVIEW,
    /** NOT-08 */
    ACCOUNT_CHANGED
}
