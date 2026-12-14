package net.bouroumana.ordermanagement.audit;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * The only place that writes to the audit log. Entries are never modified or deleted (AUD-02),
 * and never contain passwords or tokens (AUD-03).
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    /**
     * Joins the caller's transaction: the entry is saved together with the action it describes.
     *
     * @param actor      who did it; null for system actions and logins with an unknown email
     * @param targetType what it was done to; null when there is no target
     * @param details    extra information (old and new values, reason...), may be null
     */
    @Transactional
    public void record(User actor, AuditAction action, AuditTargetType targetType, Long targetId,
                       Map<String, Object> details, String ipAddress) {
        AuditLog entry = new AuditLog();
        entry.setActor(actor);
        entry.setAction(action.name());
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetails(details);
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }
}
