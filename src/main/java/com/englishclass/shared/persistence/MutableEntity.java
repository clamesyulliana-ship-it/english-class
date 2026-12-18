package com.englishclass.shared.persistence;

import com.englishclass.shared.time.ClockHolder;
import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@MappedSuperclass
@EntityListeners(MutableEntity.Timestamps.class)
public abstract class MutableEntity {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public UUID getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    public void assignId(UUID id) {
        this.id = id;
    }

    public void touch(Instant now) {
        this.updatedAt = now;
    }

    public static class Timestamps {
        @PrePersist
        public void prePersist(MutableEntity entity) {
            Instant now = ClockHolder.instant();
            if (entity.id == null) {
                entity.id = UUID.randomUUID();
            }
            if (entity.createdAt == null) {
                entity.createdAt = now;
            }
            entity.updatedAt = now;
        }

        @PreUpdate
        public void preUpdate(MutableEntity entity) {
            entity.updatedAt = ClockHolder.instant();
        }
    }
}
