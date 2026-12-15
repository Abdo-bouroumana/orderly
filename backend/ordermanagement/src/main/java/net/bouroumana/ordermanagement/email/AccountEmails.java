package net.bouroumana.ordermanagement.email;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.user.User;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * The account emails: invitation (NOT-01) and password reset (NOT-02).
 * They are only requested here: EmailDispatcher sends them once the link is really saved, in the
 * background. So "forgot password" doesn't answer more slowly when the email exists (AUTH-05).
 *
 * The token goes after a "#" in the link: the part after "#" is never sent to any server,
 * so it can't end up in a server log (docs/api-contract.md, section 2).
 */
@Service
@RequiredArgsConstructor
public class AccountEmails {

    private final ApplicationEventPublisher events;
    private final EmailProperties properties;

    public void sendInvitation(User user, String rawToken) {
        events.publishEvent(new EmailRequested(user.getEmail(), "You're invited to GestionApp", """
                Hello %s,

                An account has been created for you on GestionApp.
                Choose your password here (the link works once, for 72 hours):

                %s

                If you weren't expecting this email, you can ignore it.
                """.formatted(user.getFirstName(), link(rawToken))));
    }

    public void sendPasswordReset(User user, String rawToken) {
        events.publishEvent(new EmailRequested(user.getEmail(), "Reset your GestionApp password", """
                Hello %s,

                Someone asked to reset the password of your GestionApp account.
                Choose a new password here (the link works once, for 1 hour):

                %s

                If you didn't ask for this, you can ignore this email: your password stays the same.
                """.formatted(user.getFirstName(), link(rawToken))));
    }

    private String link(String rawToken) {
        return properties.frontendUrl() + "/set-password#token=" + rawToken;
    }
}
