package com.englishclass.shared.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    private UUID id;
    private UUID actorId;
    private String action;
    private String entityType;
    private UUID entityId;
    private Instant occurredAt;
    private String correlationId;
    @Column(columnDefinition = "text")
    private String changedFields;
    private String reason;

    public static AuditEvent create(UUID actorId, String action, String entityType, UUID entityId,
                                    Instant occurredAt, String correlationId, String changedFields, String reason) {
        AuditEvent event = new AuditEvent();
        event.id = UUID.randomUUID();
        event.actorId = actorId;
        event.action = action;
        event.entityType = entityType;
        event.entityId = entityId;
        event.occurredAt = occurredAt;
        event.correlationId = correlationId;
        event.changedFields = changedFields;
        event.reason = reason;
        return event;
    }
}
