package net.bouroumana.ordermanagement;

import net.bouroumana.ordermanagement.email.EmailSender;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces SMTP in tests: keeps the emails, so a test can read them and the links inside. */
public class RecordingEmailSender implements EmailSender {

    private static final Pattern TOKEN = Pattern.compile("#token=([A-Za-z0-9_-]+)");

    public record Email(String to, String subject, String body) {
    }

    private final List<Email> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(String to, String subject, String body) {
        sent.add(new Email(to, subject, body));
    }

    public List<Email> sentTo(String to) {
        return sent.stream().filter(email -> email.to().equals(to)).toList();
    }

    /** The token of the newest link sent to this address. */
    public String lastTokenSentTo(String to) {
        List<Email> emails = sentTo(to);
        if (emails.isEmpty()) {
            throw new AssertionError("No email was sent to " + to);
        }
        Matcher matcher = TOKEN.matcher(emails.getLast().body());
        if (!matcher.find()) {
            throw new AssertionError("No link in the last email sent to " + to);
        }
        return matcher.group(1);
    }
}
