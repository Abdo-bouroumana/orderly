package net.bouroumana.ordermanagement.user;

/**
 * A person as shown inside other resources: an order's owner, who cancelled it,
 * who decided on a return, who did an audited action (docs/api-contract.md, section 11).
 */
public record UserRef(Long id, String firstName, String lastName) {

    /** Null in, null out: many of these references are optional (cancelledBy, decidedBy...). */
    public static UserRef from(User user) {
        if (user == null) {
            return null;
        }
        return new UserRef(user.getId(), user.getFirstName(), user.getLastName());
    }
}
