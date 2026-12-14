package net.bouroumana.ordermanagement.common.web;

import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Only lets a list be sorted by the fields it declares. Without it, ?sort= accepts any
 * property: sorting by a hidden one (user.passwordHash) leaks information through the order
 * of the results, and an unknown one makes Hibernate fail with a 500.
 */
public final class SortGuard {

    private SortGuard() {
    }

    /** Returns the pageable unchanged if every sort field is allowed. */
    public static Pageable check(Pageable pageable, Set<String> allowedFields) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedFields.contains(order.getProperty())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST,
                        "Sorting by '" + order.getProperty() + "' is not allowed.");
            }
        }
        return pageable;
    }
}
