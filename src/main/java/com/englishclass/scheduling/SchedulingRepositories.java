package com.englishclass.scheduling;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ScheduleVersionRepository extends JpaRepository<ScheduleVersion, UUID> {
    List<ScheduleVersion> findByGroupIdOrderByValidFromAsc(UUID groupId);
}

interface ScheduleRuleRepository extends JpaRepository<ScheduleRule, UUID> {
    List<ScheduleRule> findByScheduleVersionId(UUID scheduleVersionId);
}

interface GenerationBatchRepository extends JpaRepository<GenerationBatch, UUID> {
    Optional<GenerationBatch> findByGroupIdAndPeriod(UUID groupId, LocalDate period);
}

interface TeacherBlockRepository extends JpaRepository<TeacherBlock, UUID> {
    List<TeacherBlock> findByTeacherIdOrderByStartsAtAsc(UUID teacherId);

    @Query("""
            select b from TeacherBlock b
            where b.teacherId = :teacherId and b.startsAt < :to and b.endsAt > :from
            """)
    List<TeacherBlock> overlapping(UUID teacherId, Instant from, Instant to);
}

interface ClassSessionRepository extends JpaRepository<ClassSession, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ClassSession s where s.id = :id")
    Optional<ClassSession> lock(UUID id);

    @Query("""
            select s from ClassSession s
            where s.startsAt >= :from and s.startsAt < :to
            order by s.startsAt
            """)
    List<ClassSession> between(Instant from, Instant to);

    @Query("""
            select s from ClassSession s
            where s.groupId = :groupId and s.sourceLocalDate >= :from and s.sourceLocalDate <= :to
            order by s.startsAt
            """)
    List<ClassSession> generatedIn(UUID groupId, LocalDate from, LocalDate to);

    @Query("""
            select s from ClassSession s
            where s.teacherId = :teacherId and s.status <> 'CANCELLED' and s.startsAt < :to and s.endsAt > :from
            """)
    List<ClassSession> teacherBusy(UUID teacherId, Instant from, Instant to);

    List<ClassSession> findByGroupIdAndStatusAndStartsAtGreaterThanEqualOrderByStartsAtAsc(UUID groupId, String status, Instant from);
}

interface SessionParticipationRepository extends JpaRepository<SessionParticipation, UUID> {
    List<SessionParticipation> findBySessionId(UUID sessionId);
    List<SessionParticipation> findByStudentId(UUID studentId);
    Optional<SessionParticipation> findBySessionIdAndStudentId(UUID sessionId, UUID studentId);

    @Query("""
            select p from SessionParticipation p, ClassSession s
            where p.sessionId = s.id and p.studentId = :studentId and p.attendance <> 'CANCELLED'
              and s.status <> 'CANCELLED' and s.startsAt < :to and s.endsAt > :from
            """)
    List<SessionParticipation> busy(UUID studentId, Instant from, Instant to);
}

interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {
}
