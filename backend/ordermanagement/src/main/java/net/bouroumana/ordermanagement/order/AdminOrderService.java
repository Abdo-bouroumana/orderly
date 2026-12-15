package net.bouroumana.ordermanagement.order;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditService;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.common.error.InvalidFieldsException;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.common.web.SortGuard;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import net.bouroumana.ordermanagement.user.UserStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Order management by admins (contract, section 7). Every action on an existing order goes
 * through OrderPolicy.requireAdminCan, which refuses the admin's own orders (four-eyes).
 */
@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderPolicy orderPolicy;
    private final OrderViews orderViews;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<OrderSummary> list(AuthenticatedUser admin, OrderFilters.All filter, Pageable pageable) {
        SortGuard.check(pageable, MyOrderService.SORTABLE_FIELDS);
        return orderViews.adminPage(orderRepository.findAll(OrderSpecifications.forAdmin(filter), pageable), admin);
    }

    /** The newest orders, for the dashboard (DSH-04). */
    @Transactional(readOnly = true)
    public List<OrderSummary> recent(AuthenticatedUser admin, int count) {
        PageRequest newest = PageRequest.of(0, count, Sort.by(Sort.Direction.DESC, "createdAt"));
        return orderViews.adminPage(orderRepository.findAll(Specification.unrestricted(), newest), admin).content();
    }

    /** DSH-02: orders by status, in lowercase keys as in the contract ("pending": 6...). */
    @Transactional(readOnly = true)
    public Map<String, Long> countByStatus() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            counts.put(status.name().toLowerCase(Locale.ROOT), orderRepository.countByStatus(status));
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public OrderDetails get(AuthenticatedUser admin, Long id) {
        return orderViews.adminDetails(find(id), admin);
    }

    /** ORD-04: on behalf of an active user, never the founder, never the admin themselves. */
    @Transactional
    public OrderDetails create(AuthenticatedUser admin, OrderRequests.CreateFor request) {
        User owner = userRepository.findById(request.userId())
                .filter(user -> !user.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "User not found."));
        if (owner.isFounder()) {
            throw new BusinessException(ErrorCode.FOUNDER_HAS_NO_ORDERS, "The founder account can't have orders.");
        }
        if (owner.getId().equals(admin.id())) {
            throw new BusinessException(ErrorCode.OWN_ORDER, "To order for yourself, use My orders.");
        }
        if (owner.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.USER_NOT_ACTIVE, "Orders can only be placed for active users.");
        }
        User creator = userRepository.getReferenceById(admin.id());

        Order order = new Order();
        order.setUser(owner);
        order.setCreatedBy(creator);
        order.setTitle(request.title());
        order.setType(request.type());
        order.setQuantity(request.quantity());
        order.setComment(request.comment());
        orderRepository.save(order);

        auditService.record(creator, AuditAction.ORDER_CREATED, AuditTargetType.ORDER, order.getId(),
                AuditService.details("onBehalfOf", owner.getId()));
        events.publishEvent(new OrderEvents.Created(order.getId(), order.getTitle(), owner.getId(), admin.id()));
        return orderViews.adminDetails(order, admin);
    }

    /** O2, ORD-10: someone else's PENDING order. */
    @Transactional
    public OrderDetails update(AuthenticatedUser admin, Long id, OrderRequests.Update request) {
        Order order = find(id);
        orderPolicy.requireAdminCan(order, OrderAction.EDIT, admin);
        Map<String, Object> changes = MyOrderService.applyUpdate(order, request);
        if (changes != null) {
            auditService.record(actor(admin), AuditAction.ORDER_EDITED, AuditTargetType.ORDER, id, changes);
            events.publishEvent(new OrderEvents.EditedByAdmin(id, order.getTitle(), order.getUser().getId()));
        }
        return orderViews.adminDetails(order, admin);
    }

    /** O3: PENDING -> CONFIRMED. */
    @Transactional
    public OrderDetails confirm(AuthenticatedUser admin, Long id) {
        Order order = find(id);
        orderPolicy.requireAdminCan(order, OrderAction.CONFIRM, admin);
        OrderStatus from = order.getStatus();
        order.confirm();
        recordStatusChange(admin, order, from);
        return orderViews.adminDetails(order, admin);
    }

    /** O4: CONFIRMED -> DELIVERED. */
    @Transactional
    public OrderDetails deliver(AuthenticatedUser admin, Long id) {
        Order order = find(id);
        orderPolicy.requireAdminCan(order, OrderAction.DELIVER, admin);
        OrderStatus from = order.getStatus();
        order.deliver(Instant.now(clock));
        recordStatusChange(admin, order, from);
        return orderViews.adminDetails(order, admin);
    }

    /** O5, O6, ORD-12: a reason is required when an admin cancels. */
    @Transactional
    public OrderDetails cancel(AuthenticatedUser admin, Long id, OrderRequests.Cancel request) {
        Order order = find(id);
        orderPolicy.requireAdminCan(order, OrderAction.CANCEL, admin);
        if (request == null || request.reason() == null) {
            throw InvalidFieldsException.of("reason", "A reason is required when an admin cancels an order.");
        }
        OrderStatus from = order.getStatus();
        User actor = actor(admin);
        order.cancel(actor, request.reason(), Instant.now(clock));
        auditService.record(actor, AuditAction.ORDER_CANCELLED, AuditTargetType.ORDER, id,
                AuditService.details("from", from, "reason", request.reason()));
        announceStatus(order, request.reason());
        return orderViews.adminDetails(order, admin);
    }

    /**
     * O7, ORD-13: when an account is deactivated or deleted, its open orders are cancelled.
     * cancelled_by stays empty (it's the system); the audit entry names the admin who closed the account.
     */
    @Transactional
    public List<Long> cancelOpenOrdersOf(User owner, String reason, User admin) {
        List<Order> open = orderRepository.findByUserIdAndStatusIn(owner.getId(),
                List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED));
        Instant now = Instant.now(clock);
        for (Order order : open) {
            OrderStatus from = order.getStatus();
            order.cancel(null, reason, now);
            auditService.record(admin, AuditAction.ORDER_AUTO_CANCELLED, AuditTargetType.ORDER, order.getId(),
                    AuditService.details("from", from, "reason", reason));
        }
        return MyOrderService.ids(open);
    }

    private Order find(Long id) {
        return orderRepository.findWithPeopleById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Order not found."));
    }

    private void recordStatusChange(AuthenticatedUser admin, Order order, OrderStatus from) {
        auditService.record(actor(admin), AuditAction.ORDER_STATUS_CHANGED, AuditTargetType.ORDER, order.getId(),
                AuditService.details("from", from, "to", order.getStatus()));
        announceStatus(order, null);
    }

    /** Not called by cancelOpenOrdersOf: the owner of a closed account isn't notified (NOT-12). */
    private void announceStatus(Order order, String reason) {
        events.publishEvent(new OrderEvents.StatusChangedByAdmin(order.getId(), order.getTitle(),
                order.getUser().getId(), order.getStatus(), reason));
    }

    /** A reference to the admin's row, enough to fill a foreign key without loading it. */
    private User actor(AuthenticatedUser admin) {
        return userRepository.getReferenceById(admin.id());
    }
}
