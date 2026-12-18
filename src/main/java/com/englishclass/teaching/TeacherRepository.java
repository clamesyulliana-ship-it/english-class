package com.englishclass.teaching;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherRepository extends JpaRepository<TeacherProfile, UUID> {
    Optional<TeacherProfile> findByUserId(UUID userId);
    Optional<TeacherProfile> findFirstByOrderByCreatedAtAsc();
    long count();
}
