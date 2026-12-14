package net.bouroumana.ordermanagement.user;

import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

/**
 * The account rules (state-diagrams.md, section 1), used both for allowedActions and to
 * check each action:
 * - the founder account can't be changed by anyone (USR-08);
 * - an admin can't deactivate, delete or demote their own account, but may edit their
 *   own name and email (USR-07);
 * - each action needs the account to be in the right state.
 */
@Component
public class UserPolicy {

    public Set<UserAction> adminActions(User target, AuthenticatedUser admin) {
        Set<UserAction> actions = EnumSet.noneOf(UserAction.class);
        if (target.isFounder()) {
            return actions;
        }
        boolean own = isOwn(target, admin);
        if (target.isDeleted()) {
            if (!own) {
                actions.add(UserAction.RESTORE);
            }
            return actions;
        }
        actions.add(UserAction.EDIT);
        if (!own) {
            actions.add(UserAction.CHANGE_ROLE);
            actions.add(UserAction.DELETE);
            if (target.getStatus() == UserStatus.ACTIVE) {
                actions.add(UserAction.DEACTIVATE);
            }
            if (target.getStatus() == UserStatus.INACTIVE) {
                actions.add(UserAction.REACTIVATE);
            }
        }
        if (target.getStatus() == UserStatus.INVITED) {
            actions.add(UserAction.RESEND_INVITATION);
        }
        if (target.getStatus() == UserStatus.ACTIVE) {
            actions.add(UserAction.SEND_PASSWORD_RESET);
        }
        return actions;
    }

    public void require(User target, UserAction action, AuthenticatedUser admin) {
        if (target.isFounder()) {
            throw new BusinessException(ErrorCode.FOUNDER_PROTECTED, "The founder account can't be changed.");
        }
        boolean own = isOwn(target, admin);
        switch (action) {
            case EDIT -> requireNotDeleted(target);
            case CHANGE_ROLE -> {
                requireNotOwn(own, "change your own role");
                requireNotDeleted(target);
            }
            case DEACTIVATE -> {
                requireNotOwn(own, "deactivate your own account");
                requireStatus(target, UserStatus.ACTIVE, "Only active accounts can be deactivated.");
            }
            case REACTIVATE -> {
                requireNotOwn(own, "reactivate your own account");
                requireStatus(target, UserStatus.INACTIVE, "Only inactive accounts can be reactivated.");
            }
            case DELETE -> {
                requireNotOwn(own, "delete your own account");
                requireNotDeleted(target);
            }
            case RESTORE -> {
                if (!target.isDeleted()) {
                    throw invalid("This account isn't deleted.");
                }
            }
            case RESEND_INVITATION ->
                    requireStatus(target, UserStatus.INVITED, "Only invited accounts can get a new invitation.");
            case SEND_PASSWORD_RESET -> {
                if (target.isDeleted() || target.getStatus() != UserStatus.ACTIVE) {
                    throw new BusinessException(ErrorCode.USER_NOT_ACTIVE,
                            "A reset link can only be sent to an active account.");
                }
            }
        }
    }

    private static boolean isOwn(User target, AuthenticatedUser admin) {
        return target.getId().equals(admin.id());
    }

    private static void requireNotOwn(boolean own, String what) {
        if (own) {
            throw new BusinessException(ErrorCode.OWN_ACCOUNT, "You can't " + what + ".");
        }
    }

    private static void requireNotDeleted(User target) {
        if (target.isDeleted()) {
            throw invalid("This account is deleted: restore it first.");
        }
    }

    private static void requireStatus(User target, UserStatus status, String detail) {
        if (target.isDeleted() || target.getStatus() != status) {
            throw invalid(detail);
        }
    }

    private static BusinessException invalid(String detail) {
        return new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION, detail);
    }
}
