package net.bouroumana.ordermanagement.audit;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.common.web.PageResponse;
import net.bouroumana.ordermanagement.common.web.SortGuard;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * The audit log, read-only (contract, section 9; AUD-04). ADMIN only.
 * There is deliberately no endpoint to change or delete an entry (AUD-02), and the database
 * account couldn't do it anyway (V7 grants only INSERT and SELECT).
 */
@RestController
@RequestMapping("/api/admin/audit-log")
@RequiredArgsConstructor
public class AuditLogController {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "action");

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public PageResponse<AuditEntry> list(@ModelAttribute AuditEntry.Filter filter,
                                         @PageableDefault(size = 20, sort = "createdAt",
                                                 direction = Sort.Direction.DESC) Pageable pageable) {
        SortGuard.check(pageable, SORTABLE_FIELDS);
        return PageResponse.from(auditLogRepository.findAll(specification(filter), pageable).map(AuditEntry::from));
    }

    private static Specification<AuditLog> specification(AuditEntry.Filter filter) {
        Specification<AuditLog> spec = Specification.unrestricted();
        if (filter.actorId() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("actor").get("id"), filter.actorId()));
        }
        if (filter.action() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), filter.action().name()));
        }
        if (filter.targetType() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("targetType"), filter.targetType()));
        }
        if (filter.targetId() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("targetId"), filter.targetId()));
        }
        if (filter.from() != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from()));
        }
        if (filter.to() != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), filter.to()));
        }
        return spec;
    }
}
