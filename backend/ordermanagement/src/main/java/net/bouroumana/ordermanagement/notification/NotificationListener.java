package net.bouroumana.ordermanagement.notification;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.email.EmailProperties;
import net.bouroumana.ordermanagement.email.EmailRequested;
import net.bouroumana.ordermanagement.order.OrderEvents;
import net.bouroumana.ordermanagement.returnrequest.ReturnEvents;
import net.bouroumana.ordermanagement.user.AccountEvents;
import net.bouroumana.ordermanagement.user.Role;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Decides who is notified of what, and how (requirements.md, section 8). The only class that
 * knows: the order, return and user services just announce what happened.
 *
 * An @EventListener runs at once, inside the transaction of the service that published the
 * event: the action and its bell rows are saved together or not at all. MANDATORY makes that a
 * rule: without a transaction to join, it fails instead of saving a notification on its own.
 * The emails are only requested here; EmailDispatcher sends them after the commit.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationListener {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;
    private final EmailProperties emailProperties;

    /** NOT-03 for the owner (only if someone else ordered for them), NOT-06 for the admins. */
    @EventListener
    public void on(OrderEvents.Created event) {
        User owner = userRepository.findById(event.ownerId()).orElseThrow();
        if (!event.actorId().equals(event.ownerId())) {
            bellAndEmail(owner, NotificationType.ORDER_CREATED_FOR_YOU, AuditTargetType.ORDER, event.orderId(),
                    data("title", event.title()));
        }
        bellForAdmins(owner, event.actorId(), NotificationType.ORDER_TO_REVIEW, AuditTargetType.ORDER,
                event.orderId(), event.title());
    }

    /** NOT-04. */
    @EventListener
    public void on(OrderEvents.StatusChangedByAdmin event) {
        User owner = userRepository.findById(event.ownerId()).orElseThrow();
        bellAndEmail(owner, NotificationType.ORDER_STATUS_CHANGED, AuditTargetType.ORDER, event.orderId(),
                data("title", event.title(), "status", event.status().name(), "reason", event.reason()));
    }

    /** NOT-07. */
    @EventListener
    public void on(OrderEvents.EditedByAdmin event) {
        User owner = userRepository.findById(event.ownerId()).orElseThrow();
        bellAndEmail(owner, NotificationType.ORDER_EDITED, AuditTargetType.ORDER, event.orderId(),
                data("title", event.title()));
    }

    /** NOT-06. */
    @EventListener
    public void on(ReturnEvents.Requested event) {
        User owner = userRepository.findById(event.ownerId()).orElseThrow();
        bellForAdmins(owner, event.ownerId(), NotificationType.RETURN_TO_REVIEW, AuditTargetType.RETURN_REQUEST,
                event.requestId(), event.orderTitle());
    }

    /** NOT-05. */
    @EventListener
    public void on(ReturnEvents.Decided event) {
        User owner = userRepository.findById(event.ownerId()).orElseThrow();
        bellAndEmail(owner, NotificationType.RETURN_DECIDED, AuditTargetType.RETURN_REQUEST, event.requestId(),
                data("title", event.orderTitle(), "status", event.status().name(), "comment", event.comment()));
    }

    /** NOT-08: only when the account is (or was) an admin's. */
    @EventListener
    public void on(AccountEvents.ChangedByAdmin event) {
        if (event.roleBefore() != Role.ADMIN) {
            return;
        }
        User user = userRepository.findById(event.userId()).orElseThrow();
        bellAndEmail(user, NotificationType.ACCOUNT_CHANGED, AuditTargetType.USER, event.userId(),
                data("change", event.change().name(), "role", event.roleAfter().name()));
    }

    // --- The two channels --------------------------------------------------------------

    private void bellAndEmail(User recipient, NotificationType type, AuditTargetType targetType, Long targetId,
                              Map<String, String> data) {
        notificationRepository.save(new Notification(recipient, type, targetType, targetId, data));
        events.publishEvent(new EmailRequested(recipient.getEmail(), NotificationMessages.emailSubject(type), """
                Hello %s,

                %s

                Open GestionApp: %s
                """.formatted(recipient.getFirstName(), NotificationMessages.message(type, data),
                emailProperties.frontendUrl())));
    }

    /** NOT-06, NOT-09: every active admin except the owner and whoever did the action. Bell only. */
    private void bellForAdmins(User owner, Long actorId, NotificationType type, AuditTargetType targetType,
                               Long targetId, String title) {
        Map<String, String> data = data("title", title, "from", owner.getFirstName() + " " + owner.getLastName());
        userRepository.findByRoleAndStatusAndDeletedAtIsNull(Role.ADMIN, UserStatus.ACTIVE).stream()
                .filter(admin -> !Objects.equals(admin.getId(), owner.getId()))
                .filter(admin -> !Objects.equals(admin.getId(), actorId))
                .forEach(admin -> notificationRepository.save(
                        new Notification(admin, type, targetType, targetId, data)));
    }

    /** Key/value pairs, skipping null values (an optional reason or comment). */
    private static Map<String, String> data(String... keysAndValues) {
        Map<String, String> data = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) {
                data.put(keysAndValues[i], keysAndValues[i + 1]);
            }
        }
        return data;
    }
}
