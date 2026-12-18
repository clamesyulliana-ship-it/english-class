package com.englishclass.scheduling;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_events")
public class SessionEvent {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID sessionId;
    private UUID participationId;
    @Column(nullable = false)
    private String eventType;
    private UUID actorId;
    @Column(nullable = false)
    private Instant occurredAt;
    @Column(columnDefinition = "text")
    private String beforeData;
    @Column(columnDefinition = "text")
    private String afterData;
    private String reason;

    public static SessionEvent of(UUID sessionId, UUID participationId, String type, UUID actorId, Instant at,
                                  String before, String after, String reason) {
        SessionEvent event = new SessionEvent();
        event.id = UUID.randomUUID();
        event.sessionId = sessionId;
        event.participationId = participationId;
        event.eventType = type;
        event.actorId = actorId;
        event.occurredAt = at;
        event.beforeData = before;
        event.afterData = after;
        event.reason = reason;
        return event;
    }
}
