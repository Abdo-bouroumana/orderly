package net.bouroumana.ordermanagement.email;

/**
 * "Send this email if the current transaction succeeds." Published by the code that needs an
 * email, handled by EmailDispatcher. Plain text values only: it is read in another thread,
 * after the transaction, where an entity's lazy relations can't be loaded any more.
 */
public record EmailRequested(String to, String subject, String body) {

    /** The body is left out: it can contain an invitation or reset link, which must never be logged. */
    @Override
    public String toString() {
        return "EmailRequested[subject=" + subject + "]";
    }
}
