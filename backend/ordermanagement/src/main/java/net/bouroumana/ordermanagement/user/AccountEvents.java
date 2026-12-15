package net.bouroumana.ordermanagement.user;

/** What an admin did to an account, announced inside its transaction. Plain values, never entities. */
public final class AccountEvents {

    private AccountEvents() {
    }

    public enum Change {
        ROLE_CHANGED,
        DEACTIVATED,
        REACTIVATED,
        DELETED
    }

    /**
     * @param roleBefore the role before the change: an admin who is demoted is still "an admin whose
     *                   account was modified" (NOT-08)
     * @param roleAfter  the same as roleBefore, except for ROLE_CHANGED
     */
    public record ChangedByAdmin(Long userId, Change change, Role roleBefore, Role roleAfter) {
    }
}
