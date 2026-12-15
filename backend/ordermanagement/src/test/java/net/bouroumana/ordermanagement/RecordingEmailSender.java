package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.email.EmailRequested;
import net.bouroumana.ordermanagement.email.EmailSender;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replaces SMTP in tests. Keeps two lists:
 * - requested: emails the code asked for. Emails leave after the commit, and most tests are
 *   rolled back, so this is the list those tests read;
 * - sent: emails that really reached the sender, after a commit (EmailDeliveryTest).
 */
public class RecordingEmailSender implements EmailSender {

    private static final Pattern TOKEN = Pattern.compile("#token=([A-Za-z0-9_-]+)");

    public record Email(String to, String subject, String body) {
    }

    private final List<Email> requested = new CopyOnWriteArrayList<>();
    private final List<Email> sent = new CopyOnWriteArrayList<>();
    private final Map<String, Runnable> beforeSending = new ConcurrentHashMap<>();

    @EventListener
    public void onRequest(EmailRequested email) {
        requested.add(new Email(email.to(), email.subject(), email.body()));
    }

    @Override
    public void send(String to, String subject, String body) {
        beforeSending.getOrDefault(to, () -> { }).run();
        sent.add(new Email(to, subject, body));
    }

    /** Simulates a mail server that is slow (the action waits) or down (the action throws) for one address. */
    public void beforeSendingTo(String to, Runnable action) {
        beforeSending.put(to, action);
    }

    public List<Email> requestedFor(String to) {
        return requested.stream().filter(email -> email.to().equals(to)).toList();
    }

    public List<Email> sentTo(String to) {
        return sent.stream().filter(email -> email.to().equals(to)).toList();
    }

    /** The token in the newest link requested for this address. */
    public String lastTokenFor(String to) {
        List<Email> emails = requestedFor(to);
        if (emails.isEmpty()) {
            throw new AssertionError("No email was requested for " + to);
        }
        Matcher matcher = TOKEN.matcher(emails.getLast().body());
        if (!matcher.find()) {
            throw new AssertionError("No link in the last email for " + to);
        }
        return matcher.group(1);
    }
}
