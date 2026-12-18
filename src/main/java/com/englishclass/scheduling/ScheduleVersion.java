package com.englishclass.scheduling;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "schedule_versions")
public class ScheduleVersion extends MutableEntity {
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private LocalDate validFrom;
    private LocalDate validTo;
    @Column(nullable = false)
    private String timezone;
    @Column(nullable = false)
    private int cancellationNoticeHours;
    @Column(nullable = false)
    private UUID createdBy;

    public UUID getGroupId() { return groupId; }
    public void setGroupId(UUID groupId) { this.groupId = groupId; }
    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public void setValidTo(LocalDate validTo) { this.validTo = validTo; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public int getCancellationNoticeHours() { return cancellationNoticeHours; }
    public void setCancellationNoticeHours(int cancellationNoticeHours) { this.cancellationNoticeHours = cancellationNoticeHours; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public boolean covers(LocalDate date) {
        return !date.isBefore(validFrom) && (validTo == null || date.isBefore(validTo));
    }
}
