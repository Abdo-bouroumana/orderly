package net.bouroumana.ordermanagement.audit;

import net.bouroumana.ordermanagement.user.UserRef;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.util.Map;

/** One audit log entry as admins see it (docs/api-contract.md, AuditEntry). */
public record AuditEntry(
        Long id,
        UserRef actor,
        String action,
        AuditTargetType targetType,
        Long targetId,
        Map<String, Object> details,
        String ipAddress,
        Instant createdAt) {

    static AuditEntry from(AuditLog log) {
        return new AuditEntry(log.getId(), UserRef.from(log.getActor()), log.getAction(), log.getTargetType(),
                log.getTargetId(), log.getDetails(), log.getIpAddress(), log.getCreatedAt());
    }

    /** GET /api/admin/audit-log?actorId=&action=&targetType=&targetId=&from=&to= (AUD-04). */
    public record Filter(
            Long actorId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
    }
}
