package com.englishclass.scheduling;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "class_sessions")
public class ClassSession extends MutableEntity {
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private Instant startsAt;
    @Column(nullable = false)
    private Instant endsAt;
    @Column(nullable = false)
    private String timezoneSnapshot;
    @Column(nullable = false)
    private String status;
    @Column(nullable = false)
    private int capacitySnapshot;
    private String meetingUrlOverride;
    private UUID sourceRuleId;
    private LocalDate sourceLocalDate;
    @Column(nullable = false)
    private int cancellationNoticeHoursSnapshot;
    private String sharedNotes;
    private String privateNotes;

    public UUID getGroupId() { return groupId; }
    public void setGroupId(UUID groupId) { this.groupId = groupId; }
    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public String getTimezoneSnapshot() { return timezoneSnapshot; }
    public void setTimezoneSnapshot(String timezoneSnapshot) { this.timezoneSnapshot = timezoneSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getCapacitySnapshot() { return capacitySnapshot; }
    public void setCapacitySnapshot(int capacitySnapshot) { this.capacitySnapshot = capacitySnapshot; }
    public String getMeetingUrlOverride() { return meetingUrlOverride; }
    public void setMeetingUrlOverride(String meetingUrlOverride) { this.meetingUrlOverride = meetingUrlOverride; }
    public UUID getSourceRuleId() { return sourceRuleId; }
    public void setSourceRuleId(UUID sourceRuleId) { this.sourceRuleId = sourceRuleId; }
    public LocalDate getSourceLocalDate() { return sourceLocalDate; }
    public void setSourceLocalDate(LocalDate sourceLocalDate) { this.sourceLocalDate = sourceLocalDate; }
    public int getCancellationNoticeHoursSnapshot() { return cancellationNoticeHoursSnapshot; }
    public void setCancellationNoticeHoursSnapshot(int cancellationNoticeHoursSnapshot) { this.cancellationNoticeHoursSnapshot = cancellationNoticeHoursSnapshot; }
    public String getSharedNotes() { return sharedNotes; }
    public void setSharedNotes(String sharedNotes) { this.sharedNotes = sharedNotes; }
    public String getPrivateNotes() { return privateNotes; }
    public void setPrivateNotes(String privateNotes) { this.privateNotes = privateNotes; }

    public int durationMinutes() {
        return (int) java.time.Duration.between(startsAt, endsAt).toMinutes();
    }
}
