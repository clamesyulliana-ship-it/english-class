package com.englishclass.shared.persistence;

import jakarta.persistence.EntityManager;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ResourceLock {

    private static final List<String> ORDER = List.of(
            "TEACHER", "STUDENT", "GROUP", "SESSION", "ENROLLMENT", "ENTITLEMENT", "STATEMENT", "PAYMENT");

    private final EntityManager entityManager;

    public ResourceLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public void lock(LockKey... keys) {
        lock(Arrays.asList(keys));
    }

    public void lock(Collection<LockKey> keys) {
        keys.stream().distinct().sorted().forEach(key -> entityManager
                .createNativeQuery("select pg_advisory_xact_lock(?1)")
                .setParameter(1, key.value())
                .getSingleResult());
    }

    public record LockKey(String type, UUID id) implements Comparable<LockKey> {
        public static LockKey teacher(UUID id) { return new LockKey("TEACHER", id); }
        public static LockKey student(UUID id) { return new LockKey("STUDENT", id); }
        public static LockKey group(UUID id) { return new LockKey("GROUP", id); }
        public static LockKey session(UUID id) { return new LockKey("SESSION", id); }
        public static LockKey enrollment(UUID id) { return new LockKey("ENROLLMENT", id); }
        public static LockKey entitlement(UUID id) { return new LockKey("ENTITLEMENT", id); }
        public static LockKey statement(UUID id) { return new LockKey("STATEMENT", id); }
        public static LockKey payment(UUID id) { return new LockKey("PAYMENT", id); }

        @Override
        public int compareTo(LockKey other) {
            int compared = Integer.compare(ORDER.indexOf(type), ORDER.indexOf(other.type));
            return compared != 0 ? compared : id.compareTo(other.id);
        }

        public long value() {
            long typeBits = (long) ORDER.indexOf(type) << 56;
            long mixed = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
            return typeBits ^ (mixed & 0x00FF_FFFF_FFFF_FFFFL);
        }
    }
}
