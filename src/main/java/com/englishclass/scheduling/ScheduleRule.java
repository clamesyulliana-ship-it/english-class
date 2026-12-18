package com.englishclass.scheduling;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "schedule_rules")
public class ScheduleRule {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID scheduleVersionId;
    @Column(nullable = false)
    private int weekday;
    @Column(nullable = false)
    private LocalTime localStartTime;
    @Column(nullable = false)
    private int durationMinutes;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getScheduleVersionId() { return scheduleVersionId; }
    public void setScheduleVersionId(UUID scheduleVersionId) { this.scheduleVersionId = scheduleVersionId; }
    public int getWeekday() { return weekday; }
    public void setWeekday(int weekday) { this.weekday = weekday; }
    public LocalTime getLocalStartTime() { return localStartTime; }
    public void setLocalStartTime(LocalTime localStartTime) { this.localStartTime = localStartTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
}
