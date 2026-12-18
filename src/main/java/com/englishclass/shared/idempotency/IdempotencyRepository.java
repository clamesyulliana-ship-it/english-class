package com.englishclass.shared.idempotency;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface IdempotencyRepository extends JpaRepository<IdempotencyRecord, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from IdempotencyRecord r where r.actorId = :actorId and r.route = :route and r.idempotencyKey = :key")
    Optional<IdempotencyRecord> lock(UUID actorId, String route, String key);
}
