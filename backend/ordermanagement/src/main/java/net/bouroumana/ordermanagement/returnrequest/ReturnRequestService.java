package net.bouroumana.ordermanagement.returnrequest;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.audit.AuditAction;
import net.bouroumana.ordermanagement.audit.AuditService;
import net.bouroumana.ordermanagement.audit.AuditTargetType;
import net.bouroumana.ordermanagement.auth.AuthenticatedUser;
import net.bouroumana.ordermanagement.common.error.BusinessException;
import net.bouroumana.ordermanagement.common.error.ErrorCode;
import net.bouroumana.ordermanagement.common.error.InvalidFieldsException;
import net.bouroumana.ordermanagement.common.persistence.TextSearch;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.common.web.SortGuard;
import net.bouroumana.ordermanagement.order.Order;
import net.bouroumana.ordermanagement.order.OrderAction;
import net.bouroumana.ordermanagement.order.OrderPolicy;
import net.bouroumana.ordermanagement.order.OrderRepository;
import net.bouroumana.ordermanagement.user.User;
import net.bouroumana.ordermanagement.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Return requests: the owner's side (sections 4 and 5) and the admins' side (section 8). */
@Service
@RequiredArgsConstructor
public class ReturnRequestService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "status", "decidedAt");

    private final ReturnRequestRepository returnRequestRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderPolicy orderPolicy;
    private final ReturnPolicy returnPolicy;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // --- The owner -------------------------------------------------------------------

    /** R1, RET-01/02/05: a delivered product, within 7 days, no other pending request. */
    @Transactional
    public ReturnRequestResponse request(AuthenticatedUser me, Long orderId, ReturnRequests.Create body) {
        Order order = orderRepository.findByIdAndUserId(orderId, me.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Order not found."));
        boolean hasPending = returnRequestRepository.existsByOrderIdAndStatus(orderId, ReturnRequestStatus.PENDING);
        orderPolicy.requireOwnerCan(order, OrderAction.REQUEST_RETURN, hasPending);

        ReturnRequest request = new ReturnRequest();
        request.setOrder(order);
        request.setReason(body.reason());
        returnRequestRepository.save(request);

        auditService.record(order.getUser(), AuditAction.RETURN_REQUESTED, AuditTargetType.RETURN_REQUEST,
                request.getId(), AuditService.details("orderId", orderId));
        events.publishEvent(new ReturnEvents.Requested(request.getId(), order.getTitle(), me.id()));
        return ReturnRequestResponse.from(request, returnPolicy.ownerActions(request));
    }

    @Transactional(readOnly = true)
    public PageResponse<ReturnRequestResponse> listMine(AuthenticatedUser me, ReturnRequests.MineFilter filter,
                                                        Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        Specification<ReturnRequest> spec = (root, query, cb) ->
                cb.equal(root.get("order").get("user").get("id"), me.id());
        if (filter.status() != null) {
            spec = spec.and(hasStatus(filter.status()));
        }
        return PageResponse.from(returnRequestRepository.findAll(spec, pageable)
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.ownerActions(r))));
    }

    /** R4, RET-08. */
    @Transactional
    public ReturnRequestResponse withdraw(AuthenticatedUser me, Long id) {
        ReturnRequest request = returnRequestRepository.findByIdAndOrderUserId(id, me.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Return request not found."));
        returnPolicy.requireOwnerCanWithdraw(request);
        request.withdraw(Instant.now(clock));
        auditService.record(request.getOrder().getUser(), AuditAction.RETURN_WITHDRAWN,
                AuditTargetType.RETURN_REQUEST, id, null);
        return ReturnRequestResponse.from(request, returnPolicy.ownerActions(request));
    }

    // --- Admins ----------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<ReturnRequestResponse> listAll(AuthenticatedUser admin, ReturnRequests.AllFilter filter,
                                                       Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        Specification<ReturnRequest> spec = Specification.unrestricted();
        if (filter.status() != null) {
            spec = spec.and(hasStatus(filter.status()));
        }
        if (StringUtils.hasText(filter.firstName())) {
            spec = spec.and((root, query, cb) ->
                    TextSearch.contains(cb, root.get("order").get("user").get("firstName"), filter.firstName()));
        }
        if (StringUtils.hasText(filter.lastName())) {
            spec = spec.and((root, query, cb) ->
                    TextSearch.contains(cb, root.get("order").get("user").get("lastName"), filter.lastName()));
        }
        if (filter.from() != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from()));
        }
        if (filter.to() != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), filter.to()));
        }
        return PageResponse.from(returnRequestRepository.findAll(spec, pageable)
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.adminActions(r, admin))));
    }

    /** The newest pending requests, for the dashboard (DSH-04). */
    @Transactional(readOnly = true)
    public List<ReturnRequestResponse> recent(AuthenticatedUser admin, int count) {
        PageRequest newest = PageRequest.of(0, count, Sort.by(Sort.Direction.DESC, "createdAt"));
        return returnRequestRepository.findAll(Specification.unrestricted(), newest)
                .map(r -> ReturnRequestResponse.from(r, returnPolicy.adminActions(r, admin)))
                .getContent();
    }

    @Transactional(readOnly = true)
    public ReturnRequestResponse get(AuthenticatedUser admin, Long id) {
        ReturnRequest request = find(id);
        return ReturnRequestResponse.from(request, returnPolicy.adminActions(request, admin));
    }

    /** R2: comment optional. */
    @Transactional
    public ReturnRequestResponse accept(AuthenticatedUser admin, Long id, ReturnRequests.Decision body) {
        ReturnRequest request = find(id);
        returnPolicy.requireAdminCanDecide(request, admin);
        User actor = userRepository.getReferenceById(admin.id());
        String comment = body == null ? null : body.comment();
        request.accept(actor, comment, Instant.now(clock));
        auditService.record(actor, AuditAction.RETURN_ACCEPTED, AuditTargetType.RETURN_REQUEST, id,
                AuditService.details("comment", comment));
        announceDecision(request);
        return ReturnRequestResponse.from(request, returnPolicy.adminActions(request, admin));
    }

    /** R3: a reason is required. */
    @Transactional
    public ReturnRequestResponse reject(AuthenticatedUser admin, Long id, ReturnRequests.Decision body) {
        ReturnRequest request = find(id);
        returnPolicy.requireAdminCanDecide(request, admin);
        if (body == null || body.comment() == null) {
            throw InvalidFieldsException.of("comment", "A reason is required to reject a return.");
        }
        User actor = userRepository.getReferenceById(admin.id());
        request.reject(actor, body.comment(), Instant.now(clock));
        auditService.record(actor, AuditAction.RETURN_REJECTED, AuditTargetType.RETURN_REQUEST, id,
                AuditService.details("comment", body.comment()));
        announceDecision(request);
        return ReturnRequestResponse.from(request, returnPolicy.adminActions(request, admin));
    }

    /**
     * R5, RET-09: when an account is deactivated or deleted, its pending requests are withdrawn.
     * The audit entry names the admin who closed the account.
     */
    @Transactional
    public List<Long> withdrawPendingOf(User owner, User admin) {
        List<ReturnRequest> pending = returnRequestRepository.findByOrderUserIdAndStatus(owner.getId(),
                ReturnRequestStatus.PENDING);
        Instant now = Instant.now(clock);
        for (ReturnRequest request : pending) {
            request.withdraw(now);
            auditService.record(admin, AuditAction.RETURN_AUTO_WITHDRAWN, AuditTargetType.RETURN_REQUEST,
                    request.getId(), null);
        }
        return pending.stream().map(ReturnRequest::getId).toList();
    }

    @Transactional(readOnly = true)
    public long countPending() {
        return returnRequestRepository.countByStatus(ReturnRequestStatus.PENDING);
    }

    private void announceDecision(ReturnRequest request) {
        Order order = request.getOrder();
        events.publishEvent(new ReturnEvents.Decided(request.getId(), order.getTitle(), order.getUser().getId(),
                request.getStatus(), request.getAdminComment()));
    }

    private ReturnRequest find(Long id) {
        return returnRequestRepository.findWithOrderById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Return request not found."));
    }

    private static Specification<ReturnRequest> hasStatus(ReturnRequestStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }
}
