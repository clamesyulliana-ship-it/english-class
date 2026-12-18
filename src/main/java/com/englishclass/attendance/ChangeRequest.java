package com.englishclass.attendance;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "change_requests")
public class ChangeRequest extends MutableEntity {
    @Column(nullable = false)
    private UUID participationId;
    @Column(nullable = false)
    private UUID requestedBy;
    @Column(nullable = false)
    private String type;
    private Instant proposedStartsAt;
    @Column(nullable = false)
    private String status;
    @Column(nullable = false)
    private String reason;
    private UUID decidedBy;
    private Instant decidedAt;
    private String decisionReason;

    public UUID getParticipationId() { return participationId; }
    public void setParticipationId(UUID participationId) { this.participationId = participationId; }
    public UUID getRequestedBy() { return requestedBy; }
    public void setRequestedBy(UUID requestedBy) { this.requestedBy = requestedBy; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Instant getProposedStartsAt() { return proposedStartsAt; }
    public void setProposedStartsAt(Instant proposedStartsAt) { this.proposedStartsAt = proposedStartsAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public UUID getDecidedBy() { return decidedBy; }
    public void setDecidedBy(UUID decidedBy) { this.decidedBy = decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
}
