package com.englishclass.teaching;

import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.security.Access;
import com.englishclass.students.StudentProfile;
import com.englishclass.students.StudentRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TeachingAccess {

    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final GroupRepository groups;
    private final EnrollmentRepository enrollments;
    private final EnrollmentRateRepository rates;
    private final BillingSettingRepository billingSettings;

    public TeachingAccess(TeacherRepository teachers, StudentRepository students, GroupRepository groups,
                          EnrollmentRepository enrollments, EnrollmentRateRepository rates,
                          BillingSettingRepository billingSettings) {
        this.teachers = teachers;
        this.students = students;
        this.groups = groups;
        this.enrollments = enrollments;
        this.rates = rates;
        this.billingSettings = billingSettings;
    }

    public TeacherProfile requireActingTeacher(Access access) {
        if (access.teacherId() != null) {
            return teachers.findById(access.teacherId()).orElseThrow(ApiExceptions::notFound);
        }
        if (access.admin()) {
            return teachers.findAll().stream().findFirst()
                    .orElseThrow(() -> ApiExceptions.conflict("TEACHER_REQUIRED", "Todavía no existe la ficha de la profesora."));
        }
        throw ApiExceptions.forbidden();
    }

    public void requirePermission(Access access, String permission) {
        if (!access.has(permission) && !access.admin()) {
            throw ApiExceptions.forbidden();
        }
    }

    public StudentProfile requireStudent(UUID id, Access access) {
        StudentProfile student = students.findById(id).orElseThrow(ApiExceptions::notFound);
        if (access.admin()) {
            return student;
        }
        if (access.teacherId() != null && (student.getCreatedByTeacherId().equals(access.teacherId())
                || enrollments.visibleToTeacher(id, access.teacherId()))) {
            return student;
        }
        if (access.studentId() != null && access.studentId().equals(id)) {
            return student;
        }
        throw ApiExceptions.notFound();
    }

    public TeachingGroup requireGroup(UUID id, Access access) {
        TeachingGroup group = groups.findById(id).orElseThrow(ApiExceptions::notFound);
        if (access.admin() || (access.teacherId() != null && access.teacherId().equals(group.getTeacherId()))) {
            return group;
        }
        throw ApiExceptions.notFound();
    }

    public List<Enrollment> enrollmentsOfGroup(UUID groupId) {
        return enrollments.findByGroupIdOrderByValidFromAsc(groupId);
    }

    public List<EnrollmentRate> ratesOf(UUID enrollmentId) {
        return rates.findByEnrollmentIdOrderByValidFromAsc(enrollmentId);
    }

    public StudentProfile student(UUID id) {
        return students.findById(id).orElseThrow(ApiExceptions::notFound);
    }

    public TeacherProfile teacher(UUID id) {
        return teachers.findById(id).orElseThrow(ApiExceptions::notFound);
    }

    public List<Enrollment> enrollmentsOfStudentWithTeacher(UUID teacherId, UUID studentId) {
        return enrollments.findForTeacherAndStudent(teacherId, studentId);
    }

    public java.math.BigDecimal monthlyFee(UUID teacherId, UUID studentId, String currency, java.time.LocalDate day) {
        return billingSettings.activeOn(teacherId, studentId, currency, day).stream()
                .map(StudentBillingSetting::getMonthlyFee)
                .findFirst()
                .orElse(java.math.BigDecimal.ZERO.setScale(2));
    }

    public Enrollment requireEnrollment(UUID id, Access access) {
        Enrollment enrollment = enrollments.findById(id).orElseThrow(ApiExceptions::notFound);
        requireGroup(enrollment.getGroupId(), access);
        requireStudent(enrollment.getStudentId(), access);
        return enrollment;
    }
}
