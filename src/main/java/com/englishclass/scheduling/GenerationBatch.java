package com.englishclass.scheduling;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "generation_batches")
public class GenerationBatch {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private LocalDate period;
    @Column(nullable = false)
    private String inputFingerprint;
    @Column(nullable = false, columnDefinition = "text")
    private String confirmedInputSnapshot;
    @Column(nullable = false)
    private Instant confirmedAt;
    @Column(nullable = false)
    private UUID createdBy;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getGroupId() { return groupId; }
    public void setGroupId(UUID groupId) { this.groupId = groupId; }
    public LocalDate getPeriod() { return period; }
    public void setPeriod(LocalDate period) { this.period = period; }
    public String getInputFingerprint() { return inputFingerprint; }
    public void setInputFingerprint(String inputFingerprint) { this.inputFingerprint = inputFingerprint; }
    public String getConfirmedInputSnapshot() { return confirmedInputSnapshot; }
    public void setConfirmedInputSnapshot(String confirmedInputSnapshot) { this.confirmedInputSnapshot = confirmedInputSnapshot; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
}
