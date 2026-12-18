package com.englishclass.attendance;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "makeup_entitlements")
public class MakeupEntitlement extends MutableEntity {
    @Column(nullable = false, unique = true)
    private UUID sourceParticipationId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private int durationMinutes;
    @Column(nullable = false)
    private String status;
    private Instant resolvedAt;
    private String resolutionReason;

    public UUID getSourceParticipationId() { return sourceParticipationId; }
    public void setSourceParticipationId(UUID sourceParticipationId) { this.sourceParticipationId = sourceParticipationId; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getResolutionReason() { return resolutionReason; }
    public void setResolutionReason(String resolutionReason) { this.resolutionReason = resolutionReason; }
}
