package net.bouroumana.ordermanagement.order;

import net.bouroumana.ordermanagement.common.persistence.TextSearch;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * The order list filters as JPA Specifications: each sent filter adds one condition,
 * and only those are combined into the query.
 */
final class OrderSpecifications {

    private OrderSpecifications() {
    }

    static Specification<Order> forOwner(Long ownerId, OrderFilters.Mine filter) {
        Specification<Order> spec = ownedBy(ownerId);
        if (StringUtils.hasText(filter.title())) {
            spec = spec.and(titleContains(filter.title()));
        }
        if (filter.type() != null) {
            spec = spec.and(hasType(filter.type()));
        }
        if (filter.status() != null) {
            spec = spec.and(hasStatus(filter.status()));
        }
        return spec;
    }

    static Specification<Order> forAdmin(OrderFilters.All filter) {
        Specification<Order> spec = Specification.unrestricted();
        if (filter.userId() != null) {
            spec = spec.and(ownedBy(filter.userId()));
        }
        if (StringUtils.hasText(filter.firstName())) {
            spec = spec.and((root, query, cb) ->
                    TextSearch.contains(cb, root.get("user").get("firstName"), filter.firstName()));
        }
        if (StringUtils.hasText(filter.lastName())) {
            spec = spec.and((root, query, cb) ->
                    TextSearch.contains(cb, root.get("user").get("lastName"), filter.lastName()));
        }
        if (StringUtils.hasText(filter.title())) {
            spec = spec.and(titleContains(filter.title()));
        }
        if (filter.type() != null) {
            spec = spec.and(hasType(filter.type()));
        }
        if (filter.status() != null) {
            spec = spec.and(hasStatus(filter.status()));
        }
        return spec;
    }

    private static Specification<Order> ownedBy(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    private static Specification<Order> titleContains(String text) {
        return (root, query, cb) -> TextSearch.contains(cb, root.get("title"), text);
    }

    private static Specification<Order> hasType(OrderType type) {
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    private static Specification<Order> hasStatus(OrderStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }
}
