package net.bouroumana.ordermanagement.notification;

import java.util.Locale;
import java.util.Map;

/**
 * The text of each notification, built from its type and data. The bell and the email use the
 * same sentence, so they can't disagree. The switches have no default: a new NotificationType
 * without a text doesn't compile.
 */
final class NotificationMessages {

    private NotificationMessages() {
    }

    static String message(NotificationType type, Map<String, String> data) {
        String title = "\"" + data.get("title") + "\"";
        return switch (type) {
            case ORDER_CREATED_FOR_YOU -> "An administrator placed an order for you: " + title + ".";
            case ORDER_STATUS_CHANGED -> "Your order " + title + " was " + lower(data.get("status")) + "."
                    + suffix("Reason", data.get("reason"));
            case ORDER_EDITED -> "An administrator changed your order " + title + ".";
            case RETURN_DECIDED -> "Your return request for " + title + " was " + lower(data.get("status")) + "."
                    + suffix("Comment", data.get("comment"));
            case ORDER_TO_REVIEW -> "New order to review: " + title + ", from " + data.get("from") + ".";
            case RETURN_TO_REVIEW -> "New return request to review: " + title + ", from " + data.get("from") + ".";
            case ACCOUNT_CHANGED -> switch (data.get("change")) {
                case "ROLE_CHANGED" -> "Another administrator changed your role to " + data.get("role") + ".";
                case "DEACTIVATED" -> "Another administrator deactivated your account.";
                case "REACTIVATED" -> "Another administrator reactivated your account.";
                case "DELETED" -> "Another administrator deleted your account.";
                default -> "Another administrator changed your account.";
            };
        };
    }

    /** Fixed texts: nothing typed by a user goes into an email header. */
    static String emailSubject(NotificationType type) {
        return switch (type) {
            case ORDER_CREATED_FOR_YOU -> "An order was placed for you";
            case ORDER_STATUS_CHANGED -> "Your order has a new status";
            case ORDER_EDITED -> "Your order was changed";
            case RETURN_DECIDED -> "Your return request was reviewed";
            case ORDER_TO_REVIEW -> "New order to review";
            case RETURN_TO_REVIEW -> "New return request to review";
            case ACCOUNT_CHANGED -> "Your GestionApp account was changed";
        };
    }

    private static String lower(String status) {
        return status.toLowerCase(Locale.ROOT);
    }

    private static String suffix(String label, String text) {
        return text == null ? "" : " " + label + ": " + text;
    }
}
