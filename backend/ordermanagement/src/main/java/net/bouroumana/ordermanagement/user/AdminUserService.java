package net.bouroumana.ordermanagement.user;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditService;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.auth.PasswordLinkService;
import net.bouroumana.ordermanagement.auth.RefreshTokenService;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.common.persistence.TextSearch;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.common.web.SortGuard;
import net.bouroumana.ordermanagement.order.AdminOrderService;
import net.bouroumana.ordermanagement.returnrequest.ReturnRequestService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * User management by admins (contract, section 6). Every action goes through UserPolicy.
 * Closing an account (deactivate, delete) has effects beyond the account itself (A4, A6):
 * open orders cancelled, pending returns withdrawn, links revoked, sessions ended,
 * all in the same transaction, so it's all or nothing.
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("createdAt", "firstName", "lastName", "email", "role", "status", "lastLoginAt");

    private final UserRepository userRepository;
    private final UserPolicy userPolicy;
    private final PasswordLinkService passwordLinkService;
    private final RefreshTokenService refreshTokenService;
    private final AdminOrderService adminOrderService;
    private final ReturnRequestService returnRequestService;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<UserSummary> list(AuthenticatedUser admin, UserRequests.Filter filter, Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        return PageResponse.from(userRepository.findAll(specification(filter), pageable)
                .map(user -> UserSummary.from(user, userPolicy.adminActions(user, admin))));
    }

    @Transactional(readOnly = true)
    public UserSummary get(AuthenticatedUser admin, Long id) {
        User user = find(id);
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** A1, ACC-01/02: the account starts INVITED, and an invitation link is emailed. */
    @Transactional
    public UserSummary create(AuthenticatedUser admin, UserRequests.Create request) {
        if (userRepository.existsByEmailAndDeletedAtIsNull(request.email())) {
            throw emailAlreadyUsed();
        }
        User user = new User();
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEmail(request.email());
        user.setRole(request.role());
        user.setStatus(UserStatus.INVITED);
        userRepository.save(user);

        passwordLinkService.sendInvitation(user);
        auditService.record(actor(admin), AuditAction.USER_CREATED, AuditTargetType.USER, user.getId(),
                AuditService.details("role", user.getRole()));
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** USR-02, USR-07, USR-08: names and email; the role too, but never one's own. */
    @Transactional
    public UserSummary update(AuthenticatedUser admin, Long id, UserRequests.Update request) {
        User user = find(id);
        userPolicy.require(user, UserAction.EDIT, admin);
        if (user.getRole() != request.role()) {
            userPolicy.require(user, UserAction.CHANGE_ROLE, admin);
        }
        if (!user.getEmail().equals(request.email())
                && userRepository.existsByEmailAndDeletedAtIsNullAndIdNot(request.email(), id)) {
            throw emailAlreadyUsed();
        }

        Map<String, Object> changes = new LinkedHashMap<>();
        change(changes, "firstName", user.getFirstName(), request.firstName());
        change(changes, "lastName", user.getLastName(), request.lastName());
        change(changes, "email", user.getEmail(), request.email());
        change(changes, "role", user.getRole(), request.role());

        Role roleBefore = user.getRole();
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEmail(request.email());
        user.setRole(request.role());

        if (!changes.isEmpty()) {
            auditService.record(actor(admin), AuditAction.USER_EDITED, AuditTargetType.USER, id, changes);
        }
        if (roleBefore != user.getRole()) {
            events.publishEvent(new AccountEvents.ChangedByAdmin(id, AccountEvents.Change.ROLE_CHANGED,
                    roleBefore, user.getRole()));
        }
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** A4, USR-03. */
    @Transactional
    public UserSummary deactivate(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.DEACTIVATE, admin);
        user.setStatus(UserStatus.INACTIVE);
        Map<String, Object> effects = closeDown(user, admin, "Account deactivated");
        auditService.record(actor(admin), AuditAction.USER_DEACTIVATED, AuditTargetType.USER, id, effects);
        announce(user, AccountEvents.Change.DEACTIVATED);
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** A5, USR-03. Cancelled orders and withdrawn returns stay as they are (Q1). */
    @Transactional
    public UserSummary reactivate(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.REACTIVATE, admin);
        user.setStatus(UserStatus.ACTIVE);
        auditService.record(actor(admin), AuditAction.USER_ACTIVATED, AuditTargetType.USER, id, null);
        announce(user, AccountEvents.Change.REACTIVATED);
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** A6, USR-04: a soft delete. The status is kept, so a restore returns to it (A7). */
    @Transactional
    public void delete(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.DELETE, admin);
        user.setDeletedAt(Instant.now(clock));
        Map<String, Object> effects = closeDown(user, admin, "Account deleted");
        auditService.record(actor(admin), AuditAction.USER_DELETED, AuditTargetType.USER, id, effects);
        announce(user, AccountEvents.Change.DELETED);
    }

    /** A7, USR-05: refused if another account now uses the email. */
    @Transactional
    public UserSummary restore(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.RESTORE, admin);
        if (userRepository.existsByEmailAndDeletedAtIsNull(user.getEmail())) {
            throw emailAlreadyUsed();
        }
        user.setDeletedAt(null);
        auditService.record(actor(admin), AuditAction.USER_RESTORED, AuditTargetType.USER, id, null);
        return UserSummary.from(user, userPolicy.adminActions(user, admin));
    }

    /** A2, ACC-03: a new link replaces the previous one. */
    @Transactional
    public void resendInvitation(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.RESEND_INVITATION, admin);
        passwordLinkService.sendInvitation(user);
        auditService.record(actor(admin), AuditAction.INVITATION_RESENT, AuditTargetType.USER, id, null);
    }

    /** AUTH-06: the admin never sees or types the password. */
    @Transactional
    public void sendPasswordReset(AuthenticatedUser admin, Long id) {
        User user = find(id);
        userPolicy.require(user, UserAction.SEND_PASSWORD_RESET, admin);
        passwordLinkService.sendPasswordReset(user);
        auditService.record(actor(admin), AuditAction.PASSWORD_RESET_SENT, AuditTargetType.USER, id, null);
    }

    /** DSH-01: users by status (accounts that aren't deleted), and deleted accounts. */
    @Transactional(readOnly = true)
    public Map<String, Long> countByStatus() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("invited", userRepository.countByStatusAndDeletedAtIsNull(UserStatus.INVITED));
        counts.put("active", userRepository.countByStatusAndDeletedAtIsNull(UserStatus.ACTIVE));
        counts.put("inactive", userRepository.countByStatusAndDeletedAtIsNull(UserStatus.INACTIVE));
        counts.put("deleted", userRepository.countByDeletedAtIsNotNull());
        return counts;
    }

    /**
     * The effects of closing an account (A4, A6, AUTH-09). Returns what was cancelled and
     * withdrawn, for the audit entry of the deactivation or deletion.
     */
    private Map<String, Object> closeDown(User user, AuthenticatedUser admin, String reason) {
        User actor = actor(admin);
        List<Long> cancelledOrders = adminOrderService.cancelOpenOrdersOf(user, reason, actor);
        List<Long> withdrawnReturns = returnRequestService.withdrawPendingOf(user, actor);
        passwordLinkService.revokeAll(user);
        refreshTokenService.revokeAllSessions(user);
        return AuditService.details(
                "cancelledOrders", cancelledOrders.isEmpty() ? null : cancelledOrders,
                "withdrawnReturns", withdrawnReturns.isEmpty() ? null : withdrawnReturns);
    }

    private void announce(User user, AccountEvents.Change change) {
        events.publishEvent(new AccountEvents.ChangedByAdmin(user.getId(), change, user.getRole(), user.getRole()));
    }

    /** Admins see deleted accounts too (USR-05): no "not deleted" filter here. */
    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "User not found."));
    }

    private User actor(AuthenticatedUser admin) {
        return userRepository.getReferenceById(admin.id());
    }

    private static BusinessException emailAlreadyUsed() {
        return new BusinessException(ErrorCode.EMAIL_ALREADY_USED, "Another account already uses this email.");
    }

    private static void change(Map<String, Object> changes, String field, Object from, Object to) {
        if (!Objects.equals(from, to)) {
            Map<String, Object> change = new LinkedHashMap<>();
            change.put("from", from);
            change.put("to", to);
            changes.put(field, change);
        }
    }

    private static Specification<User> specification(UserRequests.Filter filter) {
        boolean deleted = Boolean.TRUE.equals(filter.deleted());
        Specification<User> spec = (root, query, cb) ->
                deleted ? cb.isNotNull(root.get("deletedAt")) : cb.isNull(root.get("deletedAt"));
        if (StringUtils.hasText(filter.firstName())) {
            spec = spec.and((root, query, cb) -> TextSearch.contains(cb, root.get("firstName"), filter.firstName()));
        }
        if (StringUtils.hasText(filter.lastName())) {
            spec = spec.and((root, query, cb) -> TextSearch.contains(cb, root.get("lastName"), filter.lastName()));
        }
        if (StringUtils.hasText(filter.email())) {
            spec = spec.and((root, query, cb) -> TextSearch.contains(cb, root.get("email"), filter.email()));
        }
        if (filter.role() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("role"), filter.role()));
        }
        if (filter.status() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), filter.status()));
        }
        return spec;
    }
}
