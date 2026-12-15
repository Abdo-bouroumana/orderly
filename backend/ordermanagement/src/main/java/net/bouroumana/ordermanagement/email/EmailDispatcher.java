package net.bouroumana.ordermanagement.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the requested emails (NOT-10):
 * - AFTER_COMMIT: never an email about something that was rolled back;
 * - @Async: in a background thread, so the user doesn't wait for the mail server;
 * - a failure is logged and goes no further: the action it was about is already saved.
 *
 * fallbackExecution: if an email is requested outside a transaction, send it straight away.
 * Without it, Spring would silently drop the event.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailDispatcher {

    private final EmailSender emailSender;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void send(EmailRequested email) {
        try {
            emailSender.send(email.to(), email.subject(), email.body());
        } catch (RuntimeException e) {
            log.error("Email not sent: {}", email, e);
        }
    }
}
