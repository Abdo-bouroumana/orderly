package net.bouroumana.ordermanagement.audit;

import lombok.RequiredArgsConstructor;
import net.bouroumana.ordermanagement.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.util.List;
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
     * Records an action done during the current HTTP request: the client IP is read from it,
     * so callers don't have to pass it around.
     */
    @Transactional
    public void record(User actor, AuditAction action, AuditTargetType targetType, Long targetId,
                       Map<String, Object> details) {
        record(actor, action, targetType, targetId, details, currentClientIp());
    }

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
        entry.setDetails(details == null ? null : plainJson(details));
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }

    /**
     * The details exactly as they'll be stored in JSON: enums become their names.
     * Otherwise the map in memory (OrderStatus.PENDING) and the stored JSON ("PENDING")
     * differ, and Hibernate believes the entry changed.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> plainJson(Map<String, Object> details) {
        return (Map<String, Object>) plainValue(details);
    }

    private static Object plainValue(Object value) {
        if (value instanceof Enum<?> e) {
            return e.name();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((key, inner) -> copy.put(String.valueOf(key), plainValue(inner)));
            return copy;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(AuditService::plainValue).toList();
        }
        return value;
    }

    /**
     * Builds a details map from key/value pairs, skipping null values (Map.of refuses them).
     * Returns null when nothing is left, so the column stays empty.
     */
    public static Map<String, Object> details(Object... keysAndValues) {
        Map<String, Object> details = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) {
                details.put((String) keysAndValues[i], keysAndValues[i + 1]);
            }
        }
        return details.isEmpty() ? null : details;
    }

    /** The caller's IP, or null outside an HTTP request (a scheduled job, for example). */
    private static String currentClientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getRemoteAddr();
        }
        return null;
    }
}
