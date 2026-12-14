package net.bouroumana.ordermanagement.email;

/**
 * Sends one plain-text email. An interface so that tests can replace the real sender
 * with one that records the emails instead (and read the links in them).
 */
public interface EmailSender {

    void send(String to, String subject, String body);
}
