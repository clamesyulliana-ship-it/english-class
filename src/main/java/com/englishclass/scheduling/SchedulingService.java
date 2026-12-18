package com.englishclass.scheduling;

import com.englishclass.billing.ChargeWriter;
import com.englishclass.config.AppProperties;
import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.idempotency.IdempotencyService;
import com.englishclass.shared.money.MoneyMath;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.shared.persistence.ResourceLock;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.ClockHolder;
import com.englishclass.shared.time.TimeSupport;
import com.englishclass.students.StudentProfile;
import com.englishclass.teaching.Enrollment;
import com.englishclass.teaching.EnrollmentRate;
import com.englishclass.teaching.TeachingAccess;
import com.englishclass.teaching.TeachingGroup;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SchedulingService {

    private final CurrentUser currentUser;
    private final TeachingAccess teaching;
    private final ScheduleVersionRepository versions;
    private final ScheduleRuleRepository rules;
    private final GenerationBatchRepository batches;
    private final TeacherBlockRepository blocks;
    private final ClassSessionRepository sessions;
    private final SessionParticipationRepository participations;
    private final SessionAccess sessionAccess;
    private final ChargeWriter charges;
    private final ResourceLock locks;
    private final AuditService audit;
    private final IdempotencyService idempotency;
    private final ScheduleExpander expander = new ScheduleExpander();
    private final AppProperties properties;

    public SchedulingService(CurrentUser currentUser, TeachingAccess teaching, ScheduleVersionRepository versions,
                             ScheduleRuleRepository rules, GenerationBatchRepository batches, TeacherBlockRepository blocks,
                             ClassSessionRepository sessions, SessionParticipationRepository participations,
                             SessionAccess sessionAccess, ChargeWriter charges, ResourceLock locks, AuditService audit,
                             IdempotencyService idempotency, AppProperties properties) {
        this.currentUser = currentUser;
        this.teaching = teaching;
        this.versions = versions;
        this.rules = rules;
        this.batches = batches;
        this.blocks = blocks;
        this.sessions = sessions;
        this.participations = participations;
        this.sessionAccess = sessionAccess;
        this.charges = charges;
        this.locks = locks;
        this.audit = audit;
        this.idempotency = idempotency;
        this.properties = properties;
    }

    @Transactional
    public Map<String, Object> createSchedule(UUID groupId, LocalDate validFrom, String timezone, int noticeHours, List<RuleCommand> ruleCommands) {
        Access access = actor("schedule.manage");
        TeachingGroup group = teaching.requireGroup(groupId, access);
        if (ruleCommands == null || ruleCommands.isEmpty()) {
            throw ApiExceptions.bad("RULES_REQUIRED", "La versión de horario necesita al menos una regla.");
        }
        ZoneId zone = TimeSupport.zone(timezone == null ? group.getTimezone() : timezone);
        if (noticeHours < 0) {
            throw ApiExceptions.bad("INVALID_NOTICE", "Las horas de aviso no pueden ser negativas.");
        }
        locks.lock(ResourceLock.LockKey.group(groupId));
        versions.findByGroupIdOrderByValidFromAsc(groupId).stream()
                .filter(existing -> existing.getValidTo() == null)
                .forEach(existing -> {
                    if (!validFrom.isAfter(existing.getValidFrom())) {
                        throw ApiExceptions.conflict("OVERLAPPING_VALIDITY", "La nueva vigencia debe empezar después de la abierta.");
                    }
                    existing.setValidTo(validFrom);
                });
        versions.flush();
        ScheduleVersion version = new ScheduleVersion();
        version.setGroupId(groupId);
        version.setValidFrom(validFrom);
        version.setTimezone(zone.getId());
        version.setCancellationNoticeHours(noticeHours);
        version.setCreatedBy(access.userId());
        versions.save(version);
        List<Map<String, Object>> stored = new ArrayList<>();
        for (RuleCommand command : ruleCommands) {
            if (command.weekday() < 1 || command.weekday() > 7 || command.durationMinutes() < 1) {
                throw ApiExceptions.bad("INVALID_RULE", "La regla semanal no es válida.");
            }
            ScheduleRule rule = new ScheduleRule();
            rule.setId(UUID.randomUUID());
            rule.setScheduleVersionId(version.getId());
            rule.setWeekday(command.weekday());
            rule.setLocalStartTime(command.localStartTime());
            rule.setDurationMinutes(command.durationMinutes());
            rules.save(rule);
            stored.add(Map.of("id", rule.getId(), "weekday", rule.getWeekday(), "localStartTime", rule.getLocalStartTime().toString(),
                    "durationMinutes", rule.getDurationMinutes()));
        }
        audit.record(access.userId(), "SCHEDULE_CREATED", "schedule_version", version.getId(), null, null);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", version.getId());
        body.put("validFrom", version.getValidFrom());
        body.put("validTo", version.getValidTo());
        body.put("timezone", version.getTimezone());
        body.put("cancellationNoticeHours", version.getCancellationNoticeHours());
        body.put("version", version.getVersion());
        body.put("rules", stored);
        return body;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listSchedules(UUID groupId) {
        Access access = actor("schedule.manage");
        teaching.requireGroup(groupId, access);
        return versions.findByGroupIdOrderByValidFromAsc(groupId).stream().map(version -> {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", version.getId());
            body.put("validFrom", version.getValidFrom());
            body.put("validTo", version.getValidTo());
            body.put("timezone", version.getTimezone());
            body.put("cancellationNoticeHours", version.getCancellationNoticeHours());
            body.put("version", version.getVersion());
            body.put("rules", rules.findByScheduleVersionId(version.getId()).stream().map(rule -> Map.of(
                    "id", rule.getId(), "weekday", rule.getWeekday(), "localStartTime", rule.getLocalStartTime().toString(),
                    "durationMinutes", rule.getDurationMinutes())).toList());
            return body;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> scheduleImpact(UUID groupId, LocalDate from, LocalDate to) {
        Access access = actor("schedule.manage");
        teaching.requireGroup(groupId, access);
        Instant start = from.atStartOfDay().toInstant(ZoneOffset.UTC);
        return sessions.findByGroupIdAndStatusAndStartsAtGreaterThanEqualOrderByStartsAtAsc(groupId, "SCHEDULED", start).stream()
                .filter(session -> session.getStartsAt().isBefore(to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)))
                .map(session -> Map.<String, Object>of(
                        "sessionId", session.getId(),
                        "startsAt", session.getStartsAt(),
                        "endsAt", session.getEndsAt(),
                        "participantCount", participations.findBySessionId(session.getId()).size()))
                .toList();
    }

    @Transactional
    public Map<String, Object> createBlock(Instant startsAt, Instant endsAt, String reason) {
        Access access = actor("schedule.manage");
        var teacher = teaching.requireActingTeacher(access);
        if (!endsAt.isAfter(startsAt)) {
            throw ApiExceptions.bad("INVALID_RANGE", "El bloqueo debe terminar después de empezar.");
        }
        TeacherBlock block = new TeacherBlock();
        block.setId(UUID.randomUUID());
        block.setTeacherId(teacher.getId());
        block.setStartsAt(startsAt);
        block.setEndsAt(endsAt);
        block.setReason(Texts.reason(reason));
        block.setCreatedAt(ClockHolder.instant());
        block.setCreatedBy(access.userId());
        blocks.save(block);
        audit.record(access.userId(), "TEACHER_BLOCK_CREATED", "teacher_block", block.getId(), null, block.getReason());
        return Map.of("id", block.getId(), "startsAt", block.getStartsAt(), "endsAt", block.getEndsAt(), "reason", block.getReason());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBlocks() {
        Access access = actor("schedule.manage");
        return blocks.findByTeacherIdOrderByStartsAtAsc(teaching.requireActingTeacher(access).getId()).stream()
                .map(block -> Map.<String, Object>of("id", block.getId(), "startsAt", block.getStartsAt(), "endsAt", block.getEndsAt(), "reason", block.getReason()))
                .toList();
    }

    @Transactional
    public void deleteBlock(UUID id) {
        Access access = actor("schedule.manage");
        TeacherBlock block = blocks.findById(id).orElseThrow(ApiExceptions::notFound);
        if (!access.admin() && !block.getTeacherId().equals(access.teacherId())) {
            throw ApiExceptions.notFound();
        }
        if (!block.getStartsAt().isAfter(ClockHolder.instant())) {
            throw ApiExceptions.conflict("BLOCK_ALREADY_STARTED", "Solo se puede retirar un bloqueo futuro.");
        }
        blocks.delete(block);
        audit.record(access.userId(), "TEACHER_BLOCK_DELETED", "teacher_block", id, null, block.getReason());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> preview(UUID groupId, YearMonth period) {
        Access access = actor("schedule.manage");
        Prepared prepared = prepare(groupId, period, access);
        return view(period, prepared.fingerprint(), false, prepared.plan(), List.of());
    }

    @Transactional
    public Map<String, Object> generate(UUID groupId, YearMonth period, String fingerprint, String idempotencyKey) {
        Access access = actor("schedule.manage");
        return idempotency.execute(access.userId(), "POST /api/v1/groups/{id}/generate", idempotencyKey,
                Map.of("groupId", groupId, "period", period.toString(), "fingerprint", fingerprint), Map.class,
                () -> doGenerate(groupId, period, fingerprint, access));
    }

    private Map<String, Object> doGenerate(UUID groupId, YearMonth period, String fingerprint, Access access) {
        TeachingGroup group = teaching.requireGroup(groupId, access);
        locks.lock(ResourceLock.LockKey.group(groupId), ResourceLock.LockKey.teacher(group.getTeacherId()));
        Prepared prepared = prepare(groupId, period, access);
        if (!prepared.fingerprint().equals(fingerprint)) {
            throw ApiExceptions.conflict("FINGERPRINT_MISMATCH", "El horario, las matrículas, las tarifas o la disponibilidad cambiaron.");
        }
        var existing = batches.findByGroupIdAndPeriod(groupId, period.atDay(1));
        if (existing.isPresent()) {
            if (!existing.get().getInputFingerprint().equals(prepared.fingerprint())) {
                throw ApiExceptions.conflict("GENERATION_INPUT_CHANGED",
                        "Las reglas, matrículas o tarifas de este mes cambiaron. Ajusta las sesiones futuras de forma explícita.");
            }
            List<ClassSession> stored = sessions.generatedIn(groupId, period.atDay(1), period.atEndOfMonth());
            return view(period, prepared.fingerprint(), true, prepared.plan(), stored);
        }
        if (!prepared.plan().conflicts().isEmpty()) {
            throw ApiExceptions.conflict("GENERATION_BLOCKED", "Hay conflictos y no se creó ninguna clase: "
                    + prepared.plan().conflicts().stream().map(ScheduleExpander.Note::code).distinct().toList());
        }
        List<ClassSession> created = new ArrayList<>();
        for (ScheduleExpander.Occurrence occurrence : prepared.plan().occurrences()) {
            ClassSession session = newSession(group, occurrence.startsAt(), occurrence.endsAt(), occurrence.zone(),
                    occurrence.noticeHours(), occurrence.ruleId(), occurrence.localDate(), null);
            sessions.save(session);
            for (ScheduleExpander.Seat seat : occurrence.seats()) {
                SessionParticipation participation = regularParticipation(session.getId(), seat.enrollmentId(), seat.studentId());
                participations.save(participation);
                charges.createRegular(participation.getId(), group.getTeacherId(), seat.studentId(), period.atDay(1),
                        seat.hourly(), (int) Duration.between(occurrence.startsAt(), occurrence.endsAt()).toMinutes(), seat.currency());
            }
            created.add(session);
        }
        GenerationBatch batch = new GenerationBatch();
        batch.setId(UUID.randomUUID());
        batch.setGroupId(groupId);
        batch.setPeriod(period.atDay(1));
        batch.setInputFingerprint(prepared.fingerprint());
        batch.setConfirmedInputSnapshot(prepared.snapshot());
        batch.setConfirmedAt(ClockHolder.instant());
        batch.setCreatedBy(access.userId());
        batches.save(batch);
        audit.record(access.userId(), "MONTH_GENERATED", "generation_batch", batch.getId(), prepared.fingerprint(), null);
        return view(period, prepared.fingerprint(), false, prepared.plan(), created);
    }

    @Transactional
    public Map<String, Object> createManual(UUID groupId, Instant startsAt, int durationMinutes, List<UUID> enrollmentIds, String reason, String idempotencyKey) {
        Access access = actor("schedule.manage");
        return idempotency.execute(access.userId(), "POST /api/v1/sessions", idempotencyKey,
                Map.of("groupId", groupId, "startsAt", startsAt.toString(), "durationMinutes", durationMinutes,
                        "enrollmentIds", enrollmentIds == null ? List.of() : enrollmentIds, "reason", reason),
                Map.class, () -> {
                    TeachingGroup group = teaching.requireGroup(groupId, access);
                    if (durationMinutes < 1) {
                        throw ApiExceptions.bad("INVALID_DURATION", "La duración debe ser positiva.");
                    }
                    Instant endsAt = startsAt.plus(Duration.ofMinutes(durationMinutes));
                    locks.lock(ResourceLock.LockKey.teacher(group.getTeacherId()), ResourceLock.LockKey.group(groupId));
                    ensureTeacherFree(group.getTeacherId(), startsAt, endsAt, null);
                    ClassSession session = newSession(group, startsAt, endsAt, group.getTimezone(), noticeFor(groupId, startsAt, group.getTimezone()),
                            null, null, null);
                    sessions.save(session);
                    addRegulars(session, group, enrollmentIds == null ? List.of() : enrollmentIds, access);
                    sessionAccess.event(session.getId(), null, "MANUAL_SESSION", access.userId(), null, startsAt.toString(), Texts.reason(reason));
                    return staffSession(session, true);
                });
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> agenda(Instant from, Instant to, UUID groupId, UUID studentId, int page, int size) {
        Access access = currentUser.require();
        if (from == null || to == null || !to.isAfter(from)) {
            throw ApiExceptions.bad("INVALID_RANGE", "La agenda exige un rango from/to.");
        }
        if (Duration.between(from, to).toDays() > properties.getAgendaMaxDays()) {
            throw ApiExceptions.bad("RANGE_TOO_LARGE", "El rango máximo de agenda es de " + properties.getAgendaMaxDays() + " días.");
        }
        UUID forcedStudent = access.studentId() != null && !access.has("schedule.manage") ? access.studentId() : studentId;
        if (forcedStudent != null && access.studentId() == null) {
            teaching.requireStudent(forcedStudent, access);
        }
        List<ClassSession> found = sessions.between(from, to).stream()
                .filter(session -> groupId == null || groupId.equals(session.getGroupId()))
                .filter(session -> visible(session, access, forcedStudent))
                .toList();
        List<Map<String, Object>> views = found.stream().map(session -> sessionView(session, access)).toList();
        PageResponse<Map<String, Object>> paged = PageResponse.of(views, page, size);
        return paged;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSession(UUID id) {
        Access access = currentUser.require();
        ClassSession session = sessions.findById(id).orElseThrow(ApiExceptions::notFound);
        if (!visible(session, access, access.studentId())) {
            throw ApiExceptions.notFound();
        }
        return sessionView(session, access);
    }

    @Transactional
    public Map<String, Object> reschedule(UUID id, long version, Instant startsAt, String reason) {
        Access access = actor("schedule.manage");
        ClassSession session = sessionAccess.lock(id);
        teaching.requireGroup(session.getGroupId(), access);
        expectVersion(session.getVersion(), version);
        if (!"SCHEDULED".equals(session.getStatus())) {
            throw ApiExceptions.conflict("SESSION_NOT_SCHEDULED", "Solo se puede mover una clase programada.");
        }
        int minutes = session.durationMinutes();
        Instant endsAt = startsAt.plus(Duration.ofMinutes(minutes));
        List<SessionParticipation> people = participations.findBySessionId(id);
        List<ResourceLock.LockKey> keys = new ArrayList<>();
        keys.add(ResourceLock.LockKey.teacher(session.getTeacherId()));
        keys.add(ResourceLock.LockKey.session(id));
        people.forEach(person -> keys.add(ResourceLock.LockKey.student(person.getStudentId())));
        locks.lock(keys);
        ensureTeacherFree(session.getTeacherId(), startsAt, endsAt, session.getId());
        ensureNotBlocked(session.getTeacherId(), startsAt, endsAt);
        for (SessionParticipation person : people) {
            if (!person.activeSeat()) {
                continue;
            }
            if (studentOverlaps(person.getStudentId(), startsAt, endsAt, session.getId())) {
                throw ApiExceptions.conflict("STUDENT_OVERLAP", "Un alumno ya tiene otra clase en el horario nuevo.");
            }
        }
        String before = session.getStartsAt().toString();
        session.setStartsAt(startsAt);
        session.setEndsAt(endsAt);
        sessionAccess.event(id, null, "RESCHEDULED", access.userId(), before, startsAt.toString(), Texts.reason(reason));
        audit.record(access.userId(), "SESSION_RESCHEDULED", "session", id, before + "->" + startsAt, reason);
        return staffSession(session, true);
    }

    @Transactional
    public Map<String, Object> participantPreview(UUID sessionId, List<UUID> enrollmentIds) {
        Access access = actor("schedule.manage");
        ClassSession session = sessions.findById(sessionId).orElseThrow(ApiExceptions::notFound);
        TeachingGroup group = teaching.requireGroup(session.getGroupId(), access);
        String fingerprint = participantFingerprint(session, enrollmentIds);
        List<Map<String, Object>> seats = new ArrayList<>();
        for (UUID enrollmentId : enrollmentIds) {
            SeatDraft draft = draftSeat(session, group, enrollmentId);
            seats.add(Map.of("enrollmentId", enrollmentId, "studentId", draft.studentId(),
                    "amount", MoneyMath.plain(MoneyMath.classAmount(draft.hourly(), session.durationMinutes())),
                    "currency", draft.currency()));
        }
        return Map.of("fingerprint", fingerprint, "sessionVersion", session.getVersion(), "seats", seats,
                "activeParticipants", activeCount(sessionId), "capacity", session.getCapacitySnapshot());
    }

    @Transactional
    public Map<String, Object> addParticipants(UUID sessionId, long version, String fingerprint, List<UUID> enrollmentIds, String idempotencyKey) {
        Access access = actor("schedule.manage");
        return idempotency.execute(access.userId(), "POST /api/v1/sessions/{id}/participants", idempotencyKey,
                Map.of("sessionId", sessionId, "version", version, "fingerprint", fingerprint, "enrollmentIds", enrollmentIds),
                Map.class, () -> {
                    ClassSession session = sessionAccess.lock(sessionId);
                    TeachingGroup group = teaching.requireGroup(session.getGroupId(), access);
                    expectVersion(session.getVersion(), version);
                    if (!participantFingerprint(session, enrollmentIds).equals(fingerprint)) {
                        throw ApiExceptions.conflict("FINGERPRINT_MISMATCH", "La sesión, el cupo o las tarifas cambiaron.");
                    }
                    addRegulars(session, group, enrollmentIds, access);
                    return staffSession(session, true);
                });
    }

    public boolean visible(ClassSession session, Access access, UUID studentFilter) {
        if (access.admin() || (access.teacherId() != null && access.teacherId().equals(session.getTeacherId()))) {
            return studentFilter == null || participations.findBySessionId(session.getId()).stream()
                    .anyMatch(person -> person.getStudentId().equals(studentFilter));
        }
        if (access.studentId() == null) {
            return false;
        }
        return participations.findBySessionId(session.getId()).stream()
                .anyMatch(person -> person.getStudentId().equals(access.studentId()));
    }

    public Map<String, Object> sessionView(ClassSession session, Access access) {
        boolean staff = access.admin() || (access.teacherId() != null && access.teacherId().equals(session.getTeacherId()));
        return staff ? staffSession(session, true) : studentSession(session, access.studentId());
    }

    private void addRegulars(ClassSession session, TeachingGroup group, List<UUID> enrollmentIds, Access access) {
        locks.lock(ResourceLock.LockKey.session(session.getId()));
        for (UUID enrollmentId : enrollmentIds) {
            SeatDraft draft = draftSeat(session, group, enrollmentId);
            locks.lock(ResourceLock.LockKey.student(draft.studentId()));
            if (activeCount(session.getId()) >= session.getCapacitySnapshot()) {
                throw ApiExceptions.conflict("CAPACITY", "La clase no tiene cupo.");
            }
            if (studentOverlaps(draft.studentId(), session.getStartsAt(), session.getEndsAt(), session.getId())) {
                throw ApiExceptions.conflict("STUDENT_OVERLAP", "El alumno ya tiene otra clase en ese horario.");
            }
            SessionParticipation participation = regularParticipation(session.getId(), enrollmentId, draft.studentId());
            participations.save(participation);
            LocalDate period = session.getStartsAt().atZone(ZoneId.of(session.getTimezoneSnapshot())).toLocalDate().withDayOfMonth(1);
            charges.createRegular(participation.getId(), group.getTeacherId(), draft.studentId(), period,
                    draft.hourly(), session.durationMinutes(), draft.currency());
            audit.record(access.userId(), "PARTICIPANT_ADDED", "participation", participation.getId(), null, null);
        }
    }

    private SeatDraft draftSeat(ClassSession session, TeachingGroup group, UUID enrollmentId) {
        Enrollment enrollment = teaching.requireEnrollment(enrollmentId, currentUser.require());
        if (!enrollment.getGroupId().equals(group.getId())) {
            throw ApiExceptions.notFound();
        }
        LocalDate day = session.getStartsAt().atZone(ZoneId.of(session.getTimezoneSnapshot())).toLocalDate();
        if (!enrollment.covers(day)) {
            throw ApiExceptions.conflict("ENROLLMENT_NOT_ACTIVE", "La matrícula no está vigente en la fecha de la clase.");
        }
        EnrollmentRate rate = teaching.ratesOf(enrollmentId).stream().filter(item -> item.covers(day)).findFirst()
                .orElseThrow(() -> ApiExceptions.conflict("MISSING_RATE", "Falta la tarifa vigente."));
        return new SeatDraft(enrollment.getStudentId(), rate.getHourlyRate(), rate.getCurrency());
    }

    private int activeCount(UUID sessionId) {
        return (int) participations.findBySessionId(sessionId).stream().filter(SessionParticipation::activeSeat).count();
    }

    private boolean studentOverlaps(UUID studentId, Instant start, Instant end, UUID ignoreSession) {
        return participations.busy(studentId, start, end).stream()
                .anyMatch(person -> !person.getSessionId().equals(ignoreSession));
    }

    private void ensureTeacherFree(UUID teacherId, Instant start, Instant end, UUID ignoreSession) {
        boolean overlap = sessions.teacherBusy(teacherId, start, end).stream().anyMatch(session -> !session.getId().equals(ignoreSession));
        if (overlap) {
            throw ApiExceptions.conflict("SESSION_OVERLAP", "La profesora ya tiene una clase en ese horario.");
        }
    }

    private void ensureNotBlocked(UUID teacherId, Instant start, Instant end) {
        boolean blocked = blocks.overlapping(teacherId, start, end).stream()
                .anyMatch(block -> ScheduleExpander.overlaps(start, end, block.getStartsAt(), block.getEndsAt()));
        if (blocked) {
            throw ApiExceptions.conflict("TEACHER_BLOCK", "La profesora no está disponible en ese horario.");
        }
    }

    private int noticeFor(UUID groupId, Instant startsAt, String zone) {
        LocalDate day = startsAt.atZone(ZoneId.of(zone)).toLocalDate();
        return versions.findByGroupIdOrderByValidFromAsc(groupId).stream()
                .filter(version -> version.covers(day))
                .map(ScheduleVersion::getCancellationNoticeHours)
                .findFirst()
                .orElse(properties.getDefaultNoticeHours());
    }

    private ClassSession newSession(TeachingGroup group, Instant start, Instant end, String zone, int notice,
                                    UUID ruleId, LocalDate localDate, String meetingOverride) {
        ensureNotBlocked(group.getTeacherId(), start, end);
        ClassSession session = new ClassSession();
        session.setGroupId(group.getId());
        session.setTeacherId(group.getTeacherId());
        session.setStartsAt(start);
        session.setEndsAt(end);
        session.setTimezoneSnapshot(zone);
        session.setStatus("SCHEDULED");
        session.setCapacitySnapshot(group.getCapacity());
        session.setMeetingUrlOverride(meetingOverride);
        session.setSourceRuleId(ruleId);
        session.setSourceLocalDate(localDate);
        session.setCancellationNoticeHoursSnapshot(notice);
        return session;
    }

    private SessionParticipation regularParticipation(UUID sessionId, UUID enrollmentId, UUID studentId) {
        SessionParticipation participation = new SessionParticipation();
        participation.setSessionId(sessionId);
        participation.setEnrollmentId(enrollmentId);
        participation.setStudentId(studentId);
        participation.setAttendance("EXPECTED");
        participation.setBillingKind("REGULAR");
        return participation;
    }

    private Prepared prepare(UUID groupId, YearMonth period, Access access) {
        TeachingGroup group = teaching.requireGroup(groupId, access);
        List<ScheduleVersion> versionRows = versions.findByGroupIdOrderByValidFromAsc(groupId);
        List<ScheduleExpander.VersionInput> versionInputs = new ArrayList<>();
        StringBuilder canonical = new StringBuilder(period.toString()).append("|group=").append(groupId);
        for (ScheduleVersion version : versionRows) {
            if (version.getValidTo() != null && !version.getValidTo().isAfter(period.atDay(1))) {
                continue;
            }
            if (version.getValidFrom().isAfter(period.atEndOfMonth())) {
                continue;
            }
            List<ScheduleRule> ruleRows = rules.findByScheduleVersionId(version.getId()).stream()
                    .sorted(Comparator.comparingInt(ScheduleRule::getWeekday).thenComparing(ScheduleRule::getLocalStartTime))
                    .toList();
            versionInputs.add(new ScheduleExpander.VersionInput(version.getId(), version.getValidFrom(), version.getValidTo(),
                    ZoneId.of(version.getTimezone()), version.getCancellationNoticeHours(),
                    ruleRows.stream().map(rule -> new ScheduleExpander.RuleInput(rule.getId(), rule.getWeekday(), rule.getLocalStartTime(), rule.getDurationMinutes())).toList()));
            canonical.append("|v=").append(version.getId()).append('@').append(version.getValidFrom()).append('/').append(version.getValidTo())
                    .append('#').append(version.getCancellationNoticeHours());
            for (ScheduleRule rule : ruleRows) {
                canonical.append("|r=").append(rule.getId()).append(':').append(rule.getWeekday()).append('@').append(rule.getLocalStartTime())
                        .append('x').append(rule.getDurationMinutes());
            }
        }
        List<ScheduleExpander.Membership> memberships = new ArrayList<>();
        for (Enrollment enrollment : teaching.enrollmentsOfGroup(groupId)) {
            List<EnrollmentRate> rateRows = teaching.ratesOf(enrollment.getId());
            memberships.add(new ScheduleExpander.Membership(enrollment.getId(), enrollment.getStudentId(), enrollment.getValidFrom(),
                    enrollment.getValidTo(), "ACTIVE".equals(enrollment.getStatus()),
                    rateRows.stream().map(rate -> new ScheduleExpander.RateInput(rate.getValidFrom(), rate.getValidTo(), rate.getHourlyRate(), rate.getCurrency())).toList()));
            canonical.append("|e=").append(enrollment.getId()).append(':').append(enrollment.getStudentId()).append('@')
                    .append(enrollment.getValidFrom()).append('/').append(enrollment.getValidTo()).append('#').append(enrollment.getStatus());
            for (EnrollmentRate rate : rateRows) {
                canonical.append("|rate=").append(rate.getId()).append('@').append(rate.getValidFrom()).append('/').append(rate.getValidTo())
                        .append('=').append(rate.getHourlyRate().toPlainString()).append(rate.getCurrency());
            }
        }
        Instant windowStart = period.atDay(1).minusDays(1).atStartOfDay(ZoneId.of(group.getTimezone())).toInstant();
        Instant windowEnd = period.atEndOfMonth().plusDays(2).atStartOfDay(ZoneId.of(group.getTimezone())).toInstant();
        List<TeacherBlock> blockRows = blocks.overlapping(group.getTeacherId(), windowStart, windowEnd);
        List<ScheduleExpander.Interval> intervals = blockRows.stream()
                .map(block -> new ScheduleExpander.Interval(block.getStartsAt(), block.getEndsAt())).toList();
        for (TeacherBlock block : blockRows) {
            canonical.append("|b=").append(block.getId()).append('@').append(block.getStartsAt()).append('/').append(block.getEndsAt());
        }
        List<ScheduleExpander.Busy> teacherBusy = sessions.teacherBusy(group.getTeacherId(), windowStart, windowEnd).stream()
                .filter(session -> session.getSourceRuleId() == null || session.getSourceLocalDate() == null
                        || session.getSourceLocalDate().isBefore(period.atDay(1)) || session.getSourceLocalDate().isAfter(period.atEndOfMonth())
                        || !session.getGroupId().equals(groupId))
                .map(session -> new ScheduleExpander.Busy(null, session.getStartsAt(), session.getEndsAt()))
                .toList();
        List<ScheduleExpander.Busy> studentBusy = new ArrayList<>();
        for (ScheduleExpander.Membership membership : memberships) {
            participations.busy(membership.studentId(), windowStart, windowEnd).forEach(person -> {
                ClassSession other = sessions.findById(person.getSessionId()).orElseThrow();
                if (other.getGroupId().equals(groupId) && other.getSourceLocalDate() != null
                        && !other.getSourceLocalDate().isBefore(period.atDay(1)) && !other.getSourceLocalDate().isAfter(period.atEndOfMonth())) {
                    return;
                }
                studentBusy.add(new ScheduleExpander.Busy(membership.studentId(), other.getStartsAt(), other.getEndsAt()));
            });
        }
        ScheduleExpander.Plan plan = expander.expand(period, versionInputs, memberships, intervals, teacherBusy, studentBusy);
        return new Prepared(IdempotencyService.sha256(canonical.toString()), canonical.toString(), plan);
    }

    private Map<String, Object> view(YearMonth period, String fingerprint, boolean replayed, ScheduleExpander.Plan plan, List<ClassSession> stored) {
        Map<UUID, ClassSession> bySource = new LinkedHashMap<>();
        for (ClassSession session : stored) {
            if (session.getSourceRuleId() != null) {
                bySource.put(session.getSourceRuleId(), session);
            }
        }
        List<Map<String, Object>> occurrences = new ArrayList<>();
        if (!stored.isEmpty() && replayed) {
            for (ClassSession session : stored) {
                occurrences.add(occurrenceFromSession(session));
            }
        } else if (!stored.isEmpty()) {
            for (ClassSession session : stored) {
                occurrences.add(occurrenceFromSession(session));
            }
        } else {
            for (ScheduleExpander.Occurrence occurrence : plan.occurrences()) {
                occurrences.add(Map.of(
                        "localDate", occurrence.localDate().toString(),
                        "startsAt", occurrence.startsAt().toString(),
                        "endsAt", occurrence.endsAt().toString(),
                        "seats", occurrence.seats().stream().map(seat -> Map.of(
                                "studentId", seat.studentId(),
                                "amount", MoneyMath.plain(MoneyMath.classAmount(seat.hourly(), (int) Duration.between(occurrence.startsAt(), occurrence.endsAt()).toMinutes())),
                                "currency", seat.currency())).toList()));
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("period", period.toString());
        body.put("fingerprint", fingerprint);
        body.put("replayed", replayed);
        body.put("occurrences", occurrences);
        body.put("exclusions", plan.exclusions().stream().map(this::note).toList());
        body.put("conflicts", plan.conflicts().stream().map(this::note).toList());
        return body;
    }

    private Map<String, Object> occurrenceFromSession(ClassSession session) {
        return Map.of(
                "sessionId", session.getId(),
                "localDate", String.valueOf(session.getSourceLocalDate()),
                "startsAt", session.getStartsAt().toString(),
                "endsAt", session.getEndsAt().toString(),
                "status", session.getStatus());
    }

    private Map<String, Object> note(ScheduleExpander.Note note) {
        return Map.of("date", note.date().toString(), "code", note.code(), "detail", note.detail());
    }

    private Map<String, Object> staffSession(ClassSession session, boolean includePrivate) {
        TeachingGroup group = teaching.requireGroup(session.getGroupId(), currentUser.require());
        List<Map<String, Object>> people = participations.findBySessionId(session.getId()).stream().map(person -> {
            StudentProfile student = teaching.student(person.getStudentId());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", person.getId());
            body.put("studentId", person.getStudentId());
            body.put("studentName", student.getFullName());
            body.put("enrollmentId", person.getEnrollmentId());
            body.put("attendance", person.getAttendance());
            body.put("billingKind", person.getBillingKind());
            body.put("cancellationTiming", person.getCancellationTiming());
            body.put("cancellationReason", person.getCancellationReason());
            body.put("makeupEntitlementId", person.getMakeupEntitlementId());
            body.put("version", person.getVersion());
            return body;
        }).toList();
        Map<String, Object> body = baseSession(session, group);
        body.put("participants", people);
        if (includePrivate) {
            body.put("privateNotes", session.getPrivateNotes());
        }
        return body;
    }

    private Map<String, Object> studentSession(ClassSession session, UUID studentId) {
        TeachingGroup group = teaching.requireGroup(session.getGroupId(), staffBypass(session));
        SessionParticipation mine = participations.findBySessionId(session.getId()).stream()
                .filter(person -> person.getStudentId().equals(studentId)).findFirst().orElseThrow(ApiExceptions::notFound);
        Map<String, Object> body = baseSession(session, group);
        body.remove("privateNotes");
        Map<String, Object> participation = new LinkedHashMap<>();
        participation.put("id", mine.getId());
        participation.put("attendance", mine.getAttendance());
        participation.put("billingKind", mine.getBillingKind());
        participation.put("cancellationTiming", mine.getCancellationTiming());
        participation.put("version", mine.getVersion());
        body.put("myParticipation", participation);
        return body;
    }

    private Map<String, Object> baseSession(ClassSession session, TeachingGroup group) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", session.getId());
        body.put("groupId", session.getGroupId());
        body.put("startsAt", session.getStartsAt());
        body.put("endsAt", session.getEndsAt());
        body.put("status", session.getStatus());
        body.put("timezone", session.getTimezoneSnapshot());
        body.put("meetingUrl", session.getMeetingUrlOverride() != null ? session.getMeetingUrlOverride() : group.getMeetingUrl());
        body.put("sharedNotes", session.getSharedNotes());
        body.put("version", session.getVersion());
        return body;
    }

    private Access staffBypass(ClassSession session) {
        return new Access(session.getTeacherId(), null, 0, 0, java.util.Set.of("ADMIN"), java.util.Set.of(), session.getTeacherId(), null);
    }

    private String participantFingerprint(ClassSession session, List<UUID> enrollmentIds) {
        List<String> ids = enrollmentIds.stream().map(UUID::toString).sorted().toList();
        return IdempotencyService.sha256(session.getId() + ":" + session.getVersion() + ":" + session.getCapacitySnapshot() + ":" + ids);
    }

    private Access actor(String permission) {
        Access access = currentUser.require();
        teaching.requirePermission(access, permission);
        return access;
    }

    private void expectVersion(long actual, long expected) {
        if (actual != expected) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
    }

    public record RuleCommand(int weekday, LocalTime localStartTime, int durationMinutes) {
    }

    private record Prepared(String fingerprint, String snapshot, ScheduleExpander.Plan plan) {
    }

    private record SeatDraft(UUID studentId, java.math.BigDecimal hourly, String currency) {
    }
}
