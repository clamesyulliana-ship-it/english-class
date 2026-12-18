package com.englishclass.shared.audit;

import com.englishclass.shared.time.ClockHolder;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void record(UUID actorId, String action, String entityType, UUID entityId, String changedFields, String reason) {
        repository.save(AuditEvent.create(actorId, action, entityType, entityId, ClockHolder.instant(),
                MDC.get("correlationId"), changedFields, reason));
    }
}
