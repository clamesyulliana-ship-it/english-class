package com.englishclass.teaching;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface GroupRepository extends JpaRepository<TeachingGroup, UUID> {
    List<TeachingGroup> findByTeacherIdOrderByNameAsc(UUID teacherId);
}

interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {
    List<Enrollment> findByGroupIdOrderByValidFromAsc(UUID groupId);
    List<Enrollment> findByStudentId(UUID studentId);

    @Query("""
            select e from Enrollment e, TeachingGroup g
            where e.groupId = g.id and e.studentId = :studentId and g.teacherId = :teacherId
            """)
    List<Enrollment> findForTeacherAndStudent(UUID teacherId, UUID studentId);

    @Query("""
            select count(e) > 0 from Enrollment e, TeachingGroup g
            where e.groupId = g.id and e.studentId = :studentId and g.teacherId = :teacherId
            """)
    boolean visibleToTeacher(UUID studentId, UUID teacherId);
}

interface EnrollmentRateRepository extends JpaRepository<EnrollmentRate, UUID> {
    List<EnrollmentRate> findByEnrollmentIdOrderByValidFromAsc(UUID enrollmentId);
}

interface BillingSettingRepository extends JpaRepository<StudentBillingSetting, UUID> {
    List<StudentBillingSetting> findByTeacherIdAndStudentIdOrderByValidFromAsc(UUID teacherId, UUID studentId);

    @Query("""
            select b from StudentBillingSetting b
            where b.teacherId = :teacherId and b.studentId = :studentId and b.currency = :currency
              and b.validFrom <= :day and (b.validTo is null or b.validTo > :day)
            """)
    List<StudentBillingSetting> activeOn(UUID teacherId, UUID studentId, String currency, LocalDate day);
}
