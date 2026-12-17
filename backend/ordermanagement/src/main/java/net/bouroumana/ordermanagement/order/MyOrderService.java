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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** "My orders": what any logged-in user does with their own orders (contract, section 4). */
@Service
@RequiredArgsConstructor
public class MyOrderService {

    static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "title", "type", "status");

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderPolicy orderPolicy;
    private final OrderViews orderViews;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<OrderSummary> list(AuthenticatedUser me, OrderFilters.Mine filter, Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        return orderViews.ownerPage(orderRepository.findAll(OrderSpecifications.forOwner(me.id(), filter), pageable));
    }

    @Transactional(readOnly = true)
    public OrderDetails get(AuthenticatedUser me, Long id) {
        return orderViews.ownerDetails(findMine(me, id));
    }

    /** O1, ORD-01..03. */
    @Transactional
    public OrderDetails create(AuthenticatedUser me, OrderRequests.Create request) {
        User owner = userRepository.findById(me.id()).orElseThrow();
        if (owner.isFounder()) {
            throw new BusinessException(ErrorCode.FOUNDER_HAS_NO_ORDERS,
                    "The founder account can't place orders.");
        }

        Order order = new Order();
        order.setUser(owner);
        order.setCreatedBy(owner);
        order.setTitle(request.title());
        order.setType(request.type());
        order.setQuantity(request.quantity());
        order.setComment(request.comment());
        orderRepository.save(order);

        auditService.record(owner, AuditAction.ORDER_CREATED, AuditTargetType.ORDER, order.getId(), null);
        events.publishEvent(new OrderEvents.Created(order.getId(), order.getTitle(), owner.getId(), owner.getId()));
        return orderViews.ownerDetails(order);
    }

    /** O2, ORD-06: title, quantity, comment, only while PENDING. */
    @Transactional
    public OrderDetails update(AuthenticatedUser me, Long id, OrderRequests.Update request) {
        Order order = findMine(me, id);
        orderPolicy.requireOwnerCan(order, OrderAction.EDIT, Set.of());
        Map<String, Object> changes = applyUpdate(order, request);
        if (changes != null) {
            auditService.record(order.getUser(), AuditAction.ORDER_EDITED, AuditTargetType.ORDER, id, changes);
        }
        return orderViews.ownerDetails(order);
    }

    /** O5, O6, ORD-07: PENDING or CONFIRMED, reason optional. */
    @Transactional
    public OrderDetails cancel(AuthenticatedUser me, Long id, OrderRequests.Cancel request) {
        Order order = findMine(me, id);
        orderPolicy.requireOwnerCan(order, OrderAction.CANCEL, Set.of());
        String reason = request == null ? null : request.reason();
        OrderStatus from = order.getStatus();

        order.cancel(order.getUser(), reason, Instant.now(clock));
        auditService.record(order.getUser(), AuditAction.ORDER_CANCELLED, AuditTargetType.ORDER, id,
                AuditService.details("from", from, "reason", reason));
        return orderViews.ownerDetails(order);
    }

    /** Someone else's order is "not found", never "forbidden" (C6). */
    Order findMine(AuthenticatedUser me, Long id) {
        return orderRepository.findByIdAndUserId(id, me.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Order not found."));
    }

    /**
     * Applies an edit (used by the owner and by admins). The quantity rule needs the order's
     * type, which the request doesn't carry: checked here, reported like a @Valid error.
     * Returns the changes for the audit log ({"title": {"from": ..., "to": ...}}), or null.
     */
    static Map<String, Object> applyUpdate(Order order, OrderRequests.Update request) {
        String quantityProblem = QuantityMatchesType.Validator.problem(order.getType(), request.quantity());
        if (quantityProblem != null) {
            throw InvalidFieldsException.of("quantity", quantityProblem);
        }

        Map<String, Object> changes = new LinkedHashMap<>();
        record(changes, "title", order.getTitle(), request.title());
        record(changes, "quantity", order.getQuantity(), request.quantity());
        record(changes, "comment", order.getComment(), request.comment());

        order.setTitle(request.title());
        order.setQuantity(request.quantity());
        order.setComment(request.comment());
        return changes.isEmpty() ? null : changes;
    }

    private static void record(Map<String, Object> changes, String field, Object from, Object to) {
        if (!Objects.equals(from, to)) {
            Map<String, Object> change = new LinkedHashMap<>();
            change.put("from", from);
            change.put("to", to);
            changes.put(field, change);
        }
    }

    /** The ids of orders cancelled automatically, for the caller's audit entry. */
    static List<Long> ids(List<Order> orders) {
        return orders.stream().map(Order::getId).toList();
    }
}
