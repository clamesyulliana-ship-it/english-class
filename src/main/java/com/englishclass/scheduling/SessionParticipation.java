package com.englishclass.scheduling;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_participations")
public class SessionParticipation extends MutableEntity {
    @Column(nullable = false)
    private UUID sessionId;
    private UUID enrollmentId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private String attendance;
    private Instant cancellationAt;
    private UUID cancellationActor;
    private String cancellationTiming;
    private String cancellationReason;
    @Column(nullable = false)
    private String billingKind;
    private UUID makeupEntitlementId;

    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public UUID getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public String getAttendance() { return attendance; }
    public void setAttendance(String attendance) { this.attendance = attendance; }
    public Instant getCancellationAt() { return cancellationAt; }
    public void setCancellationAt(Instant cancellationAt) { this.cancellationAt = cancellationAt; }
    public UUID getCancellationActor() { return cancellationActor; }
    public void setCancellationActor(UUID cancellationActor) { this.cancellationActor = cancellationActor; }
    public String getCancellationTiming() { return cancellationTiming; }
    public void setCancellationTiming(String cancellationTiming) { this.cancellationTiming = cancellationTiming; }
    public String getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(String cancellationReason) { this.cancellationReason = cancellationReason; }
    public String getBillingKind() { return billingKind; }
    public void setBillingKind(String billingKind) { this.billingKind = billingKind; }
    public UUID getMakeupEntitlementId() { return makeupEntitlementId; }
    public void setMakeupEntitlementId(UUID makeupEntitlementId) { this.makeupEntitlementId = makeupEntitlementId; }

    public boolean activeSeat() {
        return !"CANCELLED".equals(attendance);
    }
}
