package com.englishclass.teaching;

import com.englishclass.identity.AuthService;
import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.money.MoneyMath;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.shared.persistence.ResourceLock;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.TimeSupport;
import com.englishclass.students.StudentProfile;
import com.englishclass.students.StudentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeachingService {

    private final CurrentUser currentUser;
    private final TeachingAccess accessGuard;
    private final StudentRepository students;
    private final GroupRepository groups;
    private final EnrollmentRepository enrollments;
    private final EnrollmentRateRepository rates;
    private final BillingSettingRepository billingSettings;
    private final ResourceLock locks;
    private final AuditService audit;
    private final AuthService authService;

    public TeachingService(CurrentUser currentUser, TeachingAccess accessGuard, StudentRepository students,
                           GroupRepository groups, EnrollmentRepository enrollments, EnrollmentRateRepository rates,
                           BillingSettingRepository billingSettings, ResourceLock locks, AuditService audit,
                           AuthService authService) {
        this.currentUser = currentUser;
        this.accessGuard = accessGuard;
        this.students = students;
        this.groups = groups;
        this.enrollments = enrollments;
        this.rates = rates;
        this.billingSettings = billingSettings;
        this.locks = locks;
        this.audit = audit;
        this.authService = authService;
    }

    @Transactional
    public Map<String, Object> createStudent(String fullName, String contactEmail, String phone, String timezone) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "students.manage");
        TeacherProfile teacher = accessGuard.requireActingTeacher(access);
        StudentProfile student = new StudentProfile();
        student.setCreatedByTeacherId(teacher.getId());
        student.setFullName(Texts.requiredName(fullName, 200));
        student.setContactEmail(blank(contactEmail));
        student.setPhone(blank(phone));
        student.setTimezone(TimeSupport.zone(timezone).getId());
        student.setActive(true);
        students.save(student);
        audit.record(access.userId(), "STUDENT_CREATED", "student", student.getId(), null, null);
        return studentView(student, true);
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listStudents(String query, int page, int size, String sort) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "students.manage");
        TeacherProfile teacher = access.admin() && access.teacherId() == null ? null : accessGuard.requireActingTeacher(access);
        List<StudentProfile> all = students.findAll().stream()
                .filter(student -> teacher == null || student.getCreatedByTeacherId().equals(teacher.getId())
                        || enrollments.visibleToTeacher(student.getId(), teacher.getId()))
                .filter(student -> query == null || query.isBlank()
                        || student.getFullName().toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT)))
                .sorted(studentSort(sort))
                .toList();
        return new PageResponse<>(PageResponse.of(all, page, size).items().stream().map(student -> studentView(student, true)).toList(),
                page, size, all.size(), PageResponse.of(all, page, size).totalPages());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStudent(UUID id) {
        Access access = currentUser.require();
        if (!access.has("students.manage") && !access.admin()) {
            throw ApiExceptions.forbidden();
        }
        return studentView(accessGuard.requireStudent(id, access), true);
    }

    @Transactional
    public Map<String, Object> patchStudent(UUID id, long version, String fullName, String contactEmail, String phone,
                                           String timezone, Boolean active) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "students.manage");
        StudentProfile student = accessGuard.requireStudent(id, access);
        expectVersion(student.getVersion(), version);
        if (fullName != null) {
            student.setFullName(Texts.requiredName(fullName, 200));
        }
        if (contactEmail != null) {
            student.setContactEmail(blank(contactEmail));
        }
        if (phone != null) {
            student.setPhone(blank(phone));
        }
        if (timezone != null) {
            student.setTimezone(TimeSupport.zone(timezone).getId());
        }
        if (active != null) {
            student.setActive(active);
        }
        audit.record(access.userId(), "STUDENT_UPDATED", "student", student.getId(), null, null);
        return studentView(student, true);
    }

    @Transactional
    public Map<String, Object> inviteStudent(UUID studentId) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "students.manage");
        StudentProfile student = accessGuard.requireStudent(studentId, access);
        if (student.getContactEmail() == null || student.getContactEmail().isBlank()) {
            throw ApiExceptions.bad("EMAIL_REQUIRED", "La ficha necesita un correo de contacto para invitarla.");
        }
        if (student.getUserId() != null) {
            throw ApiExceptions.conflict("ALREADY_LINKED", "La ficha ya tiene una cuenta.");
        }
        return Map.of("studentId", studentId, "email", AuthService.normalize(student.getContactEmail()));
    }

    @Transactional
    public Map<String, Object> createGroup(String name, String modality, int capacity, String timezone, String meetingUrl,
                                           String sharedNotice, String privateNotes) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "groups.manage");
        TeacherProfile teacher = accessGuard.requireActingTeacher(access);
        if (!"INDIVIDUAL".equals(modality) && !"GROUP".equals(modality)) {
            throw ApiExceptions.bad("INVALID_MODALITY", "La modalidad debe ser INDIVIDUAL o GROUP.");
        }
        if (capacity < 1 || ("INDIVIDUAL".equals(modality) && capacity != 1)) {
            throw ApiExceptions.bad("INVALID_CAPACITY", "Un grupo individual admite exactamente un alumno.");
        }
        TimeSupport.requireHttps(meetingUrl);
        TeachingGroup group = new TeachingGroup();
        group.setTeacherId(teacher.getId());
        group.setName(Texts.requiredName(name, 200));
        group.setModality(modality);
        group.setCapacity(capacity);
        group.setTimezone(TimeSupport.zone(timezone).getId());
        group.setMeetingUrl(blank(meetingUrl));
        group.setSharedNotice(blank(sharedNotice));
        group.setPrivateNotes(blank(privateNotes));
        group.setActive(true);
        groups.save(group);
        audit.record(access.userId(), "GROUP_CREATED", "group", group.getId(), null, null);
        return groupView(group, true);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listGroups() {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "groups.manage");
        List<TeachingGroup> found = access.admin() && access.teacherId() == null
                ? groups.findAll()
                : groups.findByTeacherIdOrderByNameAsc(accessGuard.requireActingTeacher(access).getId());
        return found.stream().map(group -> groupView(group, true)).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getGroup(UUID id) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "groups.manage");
        return groupView(accessGuard.requireGroup(id, access), true);
    }

    @Transactional
    public Map<String, Object> patchGroup(UUID id, long version, String name, Integer capacity, String timezone,
                                          String meetingUrl, String sharedNotice, String privateNotes, Boolean active) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "groups.manage");
        TeachingGroup group = accessGuard.requireGroup(id, access);
        expectVersion(group.getVersion(), version);
        if (name != null) {
            group.setName(Texts.requiredName(name, 200));
        }
        if (capacity != null) {
            if (capacity < 1 || ("INDIVIDUAL".equals(group.getModality()) && capacity != 1)) {
                throw ApiExceptions.bad("INVALID_CAPACITY", "La capacidad no es compatible con la modalidad.");
            }
            group.setCapacity(capacity);
        }
        if (timezone != null) {
            group.setTimezone(TimeSupport.zone(timezone).getId());
        }
        if (meetingUrl != null) {
            TimeSupport.requireHttps(meetingUrl);
            group.setMeetingUrl(blank(meetingUrl));
        }
        if (sharedNotice != null) {
            group.setSharedNotice(blank(sharedNotice));
        }
        if (privateNotes != null) {
            group.setPrivateNotes(blank(privateNotes));
        }
        if (active != null) {
            group.setActive(active);
        }
        audit.record(access.userId(), "GROUP_UPDATED", "group", group.getId(), null, null);
        return groupView(group, true);
    }

    @Transactional
    public Map<String, Object> enroll(UUID groupId, UUID studentId, LocalDate validFrom, LocalDate validTo, String hourlyRate, String currency) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "enrollments.manage");
        TeachingGroup group = accessGuard.requireGroup(groupId, access);
        StudentProfile student = accessGuard.requireStudent(studentId, access);
        if (!group.getTeacherId().equals(student.getCreatedByTeacherId())
                && enrollments.findForTeacherAndStudent(group.getTeacherId(), studentId).isEmpty()
                && !student.getCreatedByTeacherId().equals(group.getTeacherId())) {
            throw ApiExceptions.notFound();
        }
        if (validTo != null && !validTo.isAfter(validFrom)) {
            throw ApiExceptions.bad("INVALID_RANGE", "La vigencia final debe ser posterior al inicio.");
        }
        locks.lock(ResourceLock.LockKey.group(groupId), ResourceLock.LockKey.student(studentId));
        long overlapping = enrollments.findByGroupIdOrderByValidFromAsc(groupId).stream()
                .filter(existing -> rangesOverlap(existing.getValidFrom(), existing.getValidTo(), validFrom, validTo))
                .count();
        if ("INDIVIDUAL".equals(group.getModality()) && overlapping > 0) {
            throw ApiExceptions.conflict("CAPACITY", "La modalidad individual ya tiene un alumno en esas fechas.");
        }
        if (overlapping >= group.getCapacity()) {
            throw ApiExceptions.conflict("CAPACITY", "No hay cupo en el grupo para esas fechas.");
        }
        Enrollment enrollment = new Enrollment();
        enrollment.setGroupId(groupId);
        enrollment.setStudentId(studentId);
        enrollment.setValidFrom(validFrom);
        enrollment.setValidTo(validTo);
        enrollment.setStatus("ACTIVE");
        enrollments.saveAndFlush(enrollment);
        if (hourlyRate != null) {
            addRate(enrollment, validFrom, MoneyMath.rate(hourlyRate), MoneyMath.currency(currency), access);
        }
        audit.record(access.userId(), "ENROLLMENT_CREATED", "enrollment", enrollment.getId(), null, null);
        return enrollmentView(enrollment);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listEnrollments(UUID groupId) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "enrollments.manage");
        accessGuard.requireGroup(groupId, access);
        return enrollments.findByGroupIdOrderByValidFromAsc(groupId).stream().map(this::enrollmentView).toList();
    }

    @Transactional
    public Map<String, Object> patchEnrollment(UUID id, long version, String status, LocalDate validTo, String privateNotes) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "enrollments.manage");
        Enrollment enrollment = accessGuard.requireEnrollment(id, access);
        expectVersion(enrollment.getVersion(), version);
        locks.lock(ResourceLock.LockKey.enrollment(id));
        if (status != null) {
            if (!List.of("ACTIVE", "PAUSED", "ENDED").contains(status)) {
                throw ApiExceptions.bad("INVALID_STATUS", "El estado de la matrícula no es válido.");
            }
            enrollment.setStatus(status);
            if ("ENDED".equals(status)) {
                if (validTo == null) {
                    throw ApiExceptions.bad("VALID_TO_REQUIRED", "Cerrar la matrícula exige la fecha final, exclusiva.");
                }
                enrollment.setValidTo(validTo);
            }
        } else if (validTo != null) {
            enrollment.setValidTo(validTo);
        }
        if (privateNotes != null) {
            enrollment.setPrivateNotes(blank(privateNotes));
        }
        audit.record(access.userId(), "ENROLLMENT_UPDATED", "enrollment", enrollment.getId(), null, status);
        Map<String, Object> view = enrollmentView(enrollment);
        view.put("futureSessionsNeedReview", true);
        return view;
    }

    @Transactional
    public Map<String, Object> addRate(UUID enrollmentId, long ignored, LocalDate validFrom, String hourlyRate, String currency) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "enrollments.manage");
        Enrollment enrollment = accessGuard.requireEnrollment(enrollmentId, access);
        EnrollmentRate rate = addRate(enrollment, validFrom, MoneyMath.rate(hourlyRate), MoneyMath.currency(currency), access);
        return rateView(rate);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRates(UUID enrollmentId) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "enrollments.manage");
        accessGuard.requireEnrollment(enrollmentId, access);
        return rates.findByEnrollmentIdOrderByValidFromAsc(enrollmentId).stream().map(this::rateView).toList();
    }

    @Transactional
    public Map<String, Object> addBillingSetting(UUID studentId, String currency, LocalDate validFrom, String paymentMethod, String monthlyFee) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "billing.manage");
        StudentProfile student = accessGuard.requireStudent(studentId, access);
        TeacherProfile teacher = accessGuard.requireActingTeacher(access);
        String code = MoneyMath.currency(currency);
        BigDecimal fee = MoneyMath.money(monthlyFee, false);
        locks.lock(ResourceLock.LockKey.student(studentId), ResourceLock.LockKey.teacher(teacher.getId()));
        billingSettings.findByTeacherIdAndStudentIdOrderByValidFromAsc(teacher.getId(), studentId).stream()
                .filter(existing -> existing.getCurrency().equals(code) && existing.getValidTo() == null)
                .forEach(existing -> closeAt(existing.getValidFrom(), validFrom, existing::setValidTo));
        billingSettings.flush();
        StudentBillingSetting setting = new StudentBillingSetting();
        setting.setTeacherId(teacher.getId());
        setting.setStudentId(student.getId());
        setting.setCurrency(code);
        setting.setValidFrom(validFrom);
        setting.setPaymentMethod(blank(paymentMethod));
        setting.setMonthlyFee(fee);
        billingSettings.save(setting);
        audit.record(access.userId(), "BILLING_SETTING_CREATED", "billing_setting", setting.getId(), null, null);
        return billingView(setting);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBillingSettings(UUID studentId) {
        Access access = currentUser.require();
        accessGuard.requirePermission(access, "billing.manage");
        StudentProfile student = accessGuard.requireStudent(studentId, access);
        TeacherProfile teacher = accessGuard.requireActingTeacher(access);
        return billingSettings.findByTeacherIdAndStudentIdOrderByValidFromAsc(teacher.getId(), student.getId()).stream()
                .map(this::billingView).toList();
    }

    public StudentProfile linkedStudent(UUID id) {
        return students.findById(id).orElseThrow(ApiExceptions::notFound);
    }

    public void attachUser(StudentProfile student, UUID userId) {
        student.setUserId(userId);
    }

    private EnrollmentRate addRate(Enrollment enrollment, LocalDate validFrom, BigDecimal hourly, String currency, Access access) {
        locks.lock(ResourceLock.LockKey.enrollment(enrollment.getId()));
        rates.findByEnrollmentIdOrderByValidFromAsc(enrollment.getId()).stream()
                .filter(existing -> existing.getValidTo() == null)
                .forEach(existing -> closeAt(existing.getValidFrom(), validFrom, existing::setValidTo));
        rates.flush();
        EnrollmentRate rate = new EnrollmentRate();
        rate.setEnrollmentId(enrollment.getId());
        rate.setValidFrom(validFrom);
        rate.setHourlyRate(hourly);
        rate.setCurrency(currency);
        rates.save(rate);
        audit.record(access.userId(), "RATE_CREATED", "enrollment_rate", rate.getId(),
                MoneyMath.plainRate(hourly) + " " + currency, null);
        return rate;
    }

    private void closeAt(LocalDate currentFrom, LocalDate newFrom, java.util.function.Consumer<LocalDate> setter) {
        if (!newFrom.isAfter(currentFrom)) {
            throw ApiExceptions.conflict("OVERLAPPING_VALIDITY", "La nueva vigencia debe empezar después de la abierta.");
        }
        setter.accept(newFrom);
    }

    private boolean rangesOverlap(LocalDate from, LocalDate to, LocalDate otherFrom, LocalDate otherTo) {
        LocalDate end = to == null ? LocalDate.MAX : to;
        LocalDate otherEnd = otherTo == null ? LocalDate.MAX : otherTo;
        return from.isBefore(otherEnd) && otherFrom.isBefore(end);
    }

    private void expectVersion(long actual, long expected) {
        if (actual != expected) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
    }

    private Comparator<StudentProfile> studentSort(String sort) {
        if (sort == null || sort.isBlank() || "fullName".equals(sort) || "fullName,asc".equals(sort)) {
            return Comparator.comparing(StudentProfile::getFullName, String.CASE_INSENSITIVE_ORDER);
        }
        if ("createdAt".equals(sort) || "createdAt,asc".equals(sort)) {
            return Comparator.comparing(StudentProfile::getCreatedAt);
        }
        throw ApiExceptions.bad("INVALID_SORT", "El ordenamiento permitido es fullName o createdAt.");
    }

    private Map<String, Object> studentView(StudentProfile student, boolean staff) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", student.getId());
        body.put("fullName", student.getFullName());
        body.put("timezone", student.getTimezone());
        body.put("active", student.isActive());
        body.put("version", student.getVersion());
        if (staff) {
            body.put("contactEmail", student.getContactEmail());
            body.put("phone", student.getPhone());
            body.put("userId", student.getUserId());
            body.put("createdByTeacherId", student.getCreatedByTeacherId());
        }
        return body;
    }

    private Map<String, Object> groupView(TeachingGroup group, boolean staff) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", group.getId());
        body.put("teacherId", group.getTeacherId());
        body.put("name", group.getName());
        body.put("modality", group.getModality());
        body.put("capacity", group.getCapacity());
        body.put("timezone", group.getTimezone());
        body.put("meetingUrl", group.getMeetingUrl());
        body.put("sharedNotice", group.getSharedNotice());
        body.put("active", group.isActive());
        body.put("version", group.getVersion());
        if (staff) {
            body.put("privateNotes", group.getPrivateNotes());
        }
        return body;
    }

    private Map<String, Object> enrollmentView(Enrollment enrollment) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", enrollment.getId());
        body.put("groupId", enrollment.getGroupId());
        body.put("studentId", enrollment.getStudentId());
        body.put("validFrom", enrollment.getValidFrom());
        body.put("validTo", enrollment.getValidTo());
        body.put("status", enrollment.getStatus());
        body.put("privateNotes", enrollment.getPrivateNotes());
        body.put("version", enrollment.getVersion());
        return body;
    }

    private Map<String, Object> rateView(EnrollmentRate rate) {
        return Map.of(
                "id", rate.getId(),
                "enrollmentId", rate.getEnrollmentId(),
                "validFrom", rate.getValidFrom(),
                "validTo", rate.getValidTo() == null ? "" : rate.getValidTo(),
                "hourlyRate", MoneyMath.plainRate(rate.getHourlyRate()),
                "currency", rate.getCurrency(),
                "version", rate.getVersion());
    }

    private Map<String, Object> billingView(StudentBillingSetting setting) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", setting.getId());
        body.put("currency", setting.getCurrency());
        body.put("validFrom", setting.getValidFrom());
        body.put("validTo", setting.getValidTo());
        body.put("paymentMethod", setting.getPaymentMethod());
        body.put("monthlyFee", MoneyMath.plain(setting.getMonthlyFee()));
        body.put("version", setting.getVersion());
        return body;
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
