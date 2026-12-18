package com.englishclass.attendance;

import com.englishclass.scheduling.ClassSession;
import com.englishclass.scheduling.SessionAccess;
import com.englishclass.scheduling.SessionParticipation;
import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.idempotency.IdempotencyService;
import com.englishclass.shared.persistence.ResourceLock;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.ClockHolder;
import com.englishclass.shared.time.TimeSupport;
import com.englishclass.teaching.TeachingAccess;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceService {

    private final CurrentUser currentUser;
    private final TeachingAccess teaching;
    private final SessionAccess sessions;
    private final MakeupRepository makeups;
    private final ChangeRequestRepository requests;
    private final ResourceLock locks;
    private final AuditService audit;
    private final IdempotencyService idempotency;

    public AttendanceService(CurrentUser currentUser, TeachingAccess teaching, SessionAccess sessions,
                             MakeupRepository makeups, ChangeRequestRepository requests, ResourceLock locks,
                             AuditService audit, IdempotencyService idempotency) {
        this.currentUser = currentUser;
        this.teaching = teaching;
        this.sessions = sessions;
        this.makeups = makeups;
        this.requests = requests;
        this.locks = locks;
        this.audit = audit;
        this.idempotency = idempotency;
    }

    @Transactional
    public Map<String, Object> cancelParticipation(UUID id, long version, String reason, String classification) {
        Access access = currentUser.require();
        SessionParticipation participation = sessions.participation(id);
        ClassSession session = sessions.lock(participation.getSessionId());
        authorizeParticipation(access, participation, session);
        expectVersion(participation.getVersion(), version);
        locks.lock(ResourceLock.LockKey.teacher(session.getTeacherId()), ResourceLock.LockKey.student(participation.getStudentId()),
                ResourceLock.LockKey.session(session.getId()));
        if ("CANCELLED".equals(participation.getAttendance())) {
            return participationView(participation, entitlementId(participation));
        }
        boolean staff = staff(access, session);
        if (!staff && TimeSupport.past(ClockHolder.instant(), session.getStartsAt())) {
            throw ApiExceptions.conflict("PAST_SESSION", "Un alumno no puede cancelar una clase que ya comenzó.");
        }
        if (!staff && !access.has("participation.cancel.own")) {
            throw ApiExceptions.forbidden();
        }
        if (staff && !access.has("attendance.manage") && !access.admin()) {
            throw ApiExceptions.forbidden();
        }
        String timing = TimeSupport.timing(ClockHolder.instant(), session.getStartsAt(), session.getCancellationNoticeHoursSnapshot());
        if (staff && classification != null) {
            if (!"EARLY".equals(classification) && !"LATE".equals(classification) && !"TEACHER".equals(classification)) {
                throw ApiExceptions.bad("INVALID_CLASSIFICATION", "La clasificación debe ser EARLY, LATE o TEACHER.");
            }
            timing = "TEACHER".equals(classification) ? timing : classification;
        }
        boolean grant = !staff ? "EARLY".equals(timing) : classification == null || "TEACHER".equals(classification) || "EARLY".equals(classification);
        applyCancellation(participation, session, access.userId(), timing, Texts.reason(reason), grant);
        audit.record(access.userId(), "PARTICIPATION_CANCELLED", "participation", participation.getId(), timing, reason);
        makeups.flush();
        return participationView(participation, entitlementId(participation));
    }

    @Transactional
    public Map<String, Object> cancelSession(UUID sessionId, long version, String reason) {
        Access access = actorAttendance();
        ClassSession session = sessions.lock(sessionId);
        teaching.requireGroup(session.getGroupId(), access);
        expectVersion(session.getVersion(), version);
        if ("CANCELLED".equals(session.getStatus())) {
            return Map.of("sessionId", sessionId, "results", resultsOf(session));
        }
        List<ResourceLock.LockKey> keys = new ArrayList<>();
        keys.add(ResourceLock.LockKey.teacher(session.getTeacherId()));
        keys.add(ResourceLock.LockKey.session(sessionId));
        List<SessionParticipation> people = sessions.participations(sessionId);
        people.forEach(person -> keys.add(ResourceLock.LockKey.student(person.getStudentId())));
        locks.lock(keys);
        List<Map<String, Object>> results = new ArrayList<>();
        for (SessionParticipation person : people) {
            results.add(cancelOneForTeacher(session, person, access.userId(), Texts.reason(reason)));
        }
        session.setStatus("CANCELLED");
        sessions.event(sessionId, null, "SESSION_CANCELLED", access.userId(), "SCHEDULED", "CANCELLED", reason);
        audit.record(access.userId(), "SESSION_CANCELLED", "session", sessionId, null, reason);
        return Map.of("sessionId", sessionId, "results", results);
    }

    @Transactional
    public Map<String, Object> complete(UUID sessionId, long version, List<ResultCommand> results) {
        Access access = actorAttendance();
        ClassSession session = sessions.lock(sessionId);
        teaching.requireGroup(session.getGroupId(), access);
        expectVersion(session.getVersion(), version);
        if (!ClockHolder.instant().isBefore(session.getStartsAt()) && ClockHolder.instant().isBefore(session.getEndsAt())) {
            throw ApiExceptions.conflict("SESSION_NOT_FINISHED", "La clase todavía no terminó.");
        }
        if (ClockHolder.instant().isBefore(session.getEndsAt())) {
            throw ApiExceptions.conflict("SESSION_NOT_FINISHED", "La clase todavía no terminó.");
        }
        List<SessionParticipation> people = sessions.participations(sessionId);
        List<SessionParticipation> expected = people.stream().filter(person -> "EXPECTED".equals(person.getAttendance())).toList();
        if (results.size() != expected.size()) {
            throw ApiExceptions.bad("INCOMPLETE_RESULTS", "Hay que informar el resultado de cada participación activa.");
        }
        for (SessionParticipation person : expected) {
            ResultCommand result = results.stream().filter(item -> item.participationId().equals(person.getId())).findFirst()
                    .orElseThrow(() -> ApiExceptions.bad("INCOMPLETE_RESULTS", "Falta el resultado de una participación."));
            if (!"ATTENDED".equals(result.attendance()) && !"NO_SHOW".equals(result.attendance())) {
                throw ApiExceptions.bad("INVALID_ATTENDANCE", "Al completar solo se admite ATTENDED o NO_SHOW.");
            }
            person.setAttendance(result.attendance());
            if ("MAKEUP".equals(person.getBillingKind())) {
                MakeupEntitlement entitlement = makeups.lock(person.getMakeupEntitlementId()).orElseThrow(ApiExceptions::notFound);
                entitlement.setStatus("ATTENDED".equals(result.attendance()) ? "FULFILLED" : "FORFEITED");
                entitlement.setResolvedAt(ClockHolder.instant());
            }
        }
        session.setStatus("COMPLETED");
        audit.record(access.userId(), "SESSION_COMPLETED", "session", sessionId, null, null);
        return Map.of("sessionId", sessionId, "status", session.getStatus());
    }

    @Transactional
    public Map<String, Object> correct(UUID sessionId, long version, String reason, List<CorrectionCommand> corrections) {
        Access access = actorAttendance();
        ClassSession session = sessions.lock(sessionId);
        teaching.requireGroup(session.getGroupId(), access);
        expectVersion(session.getVersion(), version);
        Texts.reason(reason);
        for (CorrectionCommand correction : corrections) {
            SessionParticipation participation = sessions.participation(correction.participationId());
            if (!participation.getSessionId().equals(sessionId)) {
                throw ApiExceptions.notFound();
            }
            if ("MAKEUP".equals(participation.getBillingKind())) {
                applyMakeupEffect(participation, correction.makeupEffect(), reason);
            } else {
                if (!List.of("ATTENDED", "NO_SHOW", "CANCELLED").contains(correction.attendance())) {
                    throw ApiExceptions.bad("INVALID_ATTENDANCE", "La asistencia corregida no es válida.");
                }
                participation.setAttendance(correction.attendance());
                if ("CANCELLED".equals(correction.attendance())) {
                    boolean grant = Boolean.TRUE.equals(correction.grantMakeup());
                    participation.setCancellationAt(ClockHolder.instant());
                    participation.setCancellationActor(access.userId());
                    participation.setCancellationTiming(grant ? "EARLY" : "LATE");
                    participation.setCancellationReason(reason);
                    if (grant) {
                        ensureEntitlement(participation, session, reason);
                    }
                }
            }
            sessions.event(sessionId, participation.getId(), "ATTENDANCE_CORRECTED", access.userId(), null, participation.getAttendance(), reason);
        }
        audit.record(access.userId(), "ATTENDANCE_CORRECTED", "session", sessionId, null, reason);
        return Map.of("sessionId", sessionId, "corrected", corrections.size());
    }

    @Transactional
    public Map<String, Object> requestChange(UUID participationId, String type, Instant proposedStartsAt, String reason) {
        Access access = currentUser.require();
        SessionParticipation participation = sessions.participation(participationId);
        ClassSession session = sessions.get(participation.getSessionId());
        authorizeParticipation(access, participation, session);
        if (!access.has("change_requests.create.own") && !access.has("attendance.manage") && !access.admin()) {
            throw ApiExceptions.forbidden();
        }
        if (!"RESCHEDULE".equals(type) && !"EMERGENCY".equals(type)) {
            throw ApiExceptions.bad("INVALID_TYPE", "El tipo debe ser RESCHEDULE o EMERGENCY.");
        }
        ChangeRequest request = new ChangeRequest();
        request.setParticipationId(participationId);
        request.setRequestedBy(access.userId());
        request.setType(type);
        request.setProposedStartsAt(proposedStartsAt);
        request.setStatus("OPEN");
        request.setReason(Texts.reason(reason));
        requests.save(request);
        return requestView(request);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRequests(UUID participationId) {
        Access access = currentUser.require();
        SessionParticipation participation = sessions.participation(participationId);
        ClassSession session = sessions.get(participation.getSessionId());
        authorizeParticipation(access, participation, session);
        return requests.findByParticipationIdOrderByCreatedAtAsc(participationId).stream().map(this::requestView).toList();
    }

    @Transactional
    public Map<String, Object> resolve(UUID id, long version, String decision, String effect, String reason) {
        Access access = currentUser.require();
        ChangeRequest request = requests.lock(id).orElseThrow(ApiExceptions::notFound);
        SessionParticipation participation = sessions.participation(request.getParticipationId());
        ClassSession session = sessions.lock(participation.getSessionId());
        expectVersion(request.getVersion(), version);
        if (!"OPEN".equals(request.getStatus())) {
            throw ApiExceptions.conflict("REQUEST_CLOSED", "La solicitud ya fue resuelta.");
        }
        if ("WITHDRAWN".equals(decision)) {
            if (!request.getRequestedBy().equals(access.userId()) && !access.admin()) {
                throw ApiExceptions.forbidden();
            }
            request.setStatus("WITHDRAWN");
        } else {
            if (!staff(access, session)) {
                throw ApiExceptions.forbidden();
            }
            if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
                throw ApiExceptions.bad("INVALID_DECISION", "La decisión debe ser APPROVED, REJECTED o WITHDRAWN.");
            }
            request.setStatus(decision);
            if ("APPROVED".equals(decision) && "GRANT_MAKEUP".equals(effect)) {
                if (!"CANCELLED".equals(participation.getAttendance())) {
                    throw ApiExceptions.conflict("MUST_BE_CANCELLED", "La excepción se concede sobre una participación ya cancelada.");
                }
                ensureEntitlement(participation, session, reason);
            }
        }
        request.setDecidedBy(access.userId());
        request.setDecidedAt(ClockHolder.instant());
        request.setDecisionReason(Texts.reason(reason));
        audit.record(access.userId(), "CHANGE_REQUEST_RESOLVED", "change_request", id, decision, reason);
        return requestView(request);
    }

    @Transactional(readOnly = true)
    public List<MakeupEntitlement> entitlementsForTeacher(UUID teacherId) {
        return makeups.findByTeacherId(teacherId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMakeups(UUID studentId, String status) {
        Access access = currentUser.require();
        UUID target = resolveStudent(access, studentId);
        return makeups.findByStudentIdOrderByCreatedAtAsc(target).stream()
                .filter(item -> status == null || status.isBlank() || status.equals(item.getStatus()))
                .map(this::makeupView).toList();
    }

    @Transactional
    public Map<String, Object> assign(UUID entitlementId, long entitlementVersion, UUID sessionId, long sessionVersion, String idempotencyKey) {
        Access access = actorAttendance();
        return idempotency.execute(access.userId(), "POST /api/v1/makeup-entitlements/{id}/assign", idempotencyKey,
                Map.of("entitlementId", entitlementId, "sessionId", sessionId, "entitlementVersion", entitlementVersion, "sessionVersion", sessionVersion),
                Map.class, () -> {
                    MakeupEntitlement entitlement = makeups.lock(entitlementId).orElseThrow(ApiExceptions::notFound);
                    expectVersion(entitlement.getVersion(), entitlementVersion);
                    if (!"OPEN".equals(entitlement.getStatus())) {
                        throw ApiExceptions.conflict("MAKEUP_NOT_OPEN", "El derecho no está disponible.");
                    }
                    ClassSession session = sessions.lock(sessionId);
                    teaching.requireGroup(session.getGroupId(), access);
                    expectVersion(session.getVersion(), sessionVersion);
                    if (!entitlement.getTeacherId().equals(session.getTeacherId()) || "CANCELLED".equals(session.getStatus())) {
                        throw ApiExceptions.conflict("INCOMPATIBLE_SESSION", "La clase destino no pertenece a la misma profesora o está cancelada.");
                    }
                    if (session.durationMinutes() != entitlement.getDurationMinutes()) {
                        throw ApiExceptions.conflict("DURATION_MISMATCH", "La recuperación debe usar la duración original.");
                    }
                    locks.lock(ResourceLock.LockKey.student(entitlement.getStudentId()), ResourceLock.LockKey.session(sessionId),
                            ResourceLock.LockKey.entitlement(entitlementId));
                    long active = sessions.participations(sessionId).stream().filter(SessionParticipation::activeSeat).count();
                    if (active >= session.getCapacitySnapshot()) {
                        throw ApiExceptions.conflict("CAPACITY", "La clase no tiene cupo.");
                    }
                    SessionParticipation existing = sessions.findBySessionAndStudent(sessionId, entitlement.getStudentId()).orElse(null);
                    if (existing != null && existing.activeSeat()) {
                        throw ApiExceptions.conflict("ALREADY_PARTICIPATING", "El alumno ya participa en esa clase.");
                    }
                    if (existing != null && "REGULAR".equals(existing.getBillingKind())) {
                        throw ApiExceptions.conflict("ALREADY_PARTICIPATING", "Una clase ya pagada no puede consumir además una recuperación.");
                    }
                    if (sessions.studentBusy(entitlement.getStudentId(), session.getStartsAt(), session.getEndsAt()).stream()
                            .anyMatch(person -> !person.getSessionId().equals(sessionId))) {
                        throw ApiExceptions.conflict("STUDENT_OVERLAP", "El alumno ya tiene otra clase en ese horario.");
                    }
                    SessionParticipation participation = existing == null ? new SessionParticipation() : existing;
                    participation.setSessionId(sessionId);
                    participation.setStudentId(entitlement.getStudentId());
                    participation.setEnrollmentId(null);
                    participation.setBillingKind("MAKEUP");
                    participation.setMakeupEntitlementId(entitlement.getId());
                    participation.setAttendance("EXPECTED");
                    participation.setCancellationAt(null);
                    participation.setCancellationActor(null);
                    participation.setCancellationTiming(null);
                    participation.setCancellationReason(null);
                    sessions.save(participation);
                    entitlement.setStatus("RESERVED");
                    entitlement.setResolvedAt(null);
                    audit.record(access.userId(), "MAKEUP_ASSIGNED", "makeup_entitlement", entitlementId, sessionId.toString(), null);
                    makeups.flush();
                    return makeupView(entitlement);
                });
    }

    @Transactional
    public Map<String, Object> release(UUID entitlementId, long version, String reason) {
        Access access = actorAttendance();
        MakeupEntitlement entitlement = makeups.lock(entitlementId).orElseThrow(ApiExceptions::notFound);
        expectVersion(entitlement.getVersion(), version);
        if (!"RESERVED".equals(entitlement.getStatus())) {
            throw ApiExceptions.conflict("MAKEUP_NOT_RESERVED", "El derecho no está reservado.");
        }
        sessions.participationsOfStudent(entitlement.getStudentId()).stream()
                .filter(person -> entitlement.getId().equals(person.getMakeupEntitlementId()) && person.activeSeat())
                .forEach(person -> {
                    person.setAttendance("CANCELLED");
                    person.setCancellationAt(ClockHolder.instant());
                    person.setCancellationActor(access.userId());
                    person.setCancellationTiming("EARLY");
                    person.setCancellationReason(Texts.reason(reason));
                });
        entitlement.setStatus("OPEN");
        entitlement.setResolutionReason(reason);
        audit.record(access.userId(), "MAKEUP_RELEASED", "makeup_entitlement", entitlementId, null, reason);
        makeups.flush();
        return makeupView(entitlement);
    }

    private Map<String, Object> cancelOneForTeacher(ClassSession session, SessionParticipation person, UUID actor, String reason) {
        if ("CANCELLED".equals(person.getAttendance())) {
            MakeupEntitlement existing = makeups.findBySourceParticipationId(person.getId()).orElse(null);
            if ("MAKEUP".equals(person.getBillingKind())) {
                reopen(person);
                return Map.of("studentId", person.getStudentId(), "outcome", "REOPENED");
            }
            if (existing != null) {
                return Map.of("studentId", person.getStudentId(), "outcome", "ENTITLEMENT_REUSED", "entitlementId", existing.getId());
            }
            return Map.of("studentId", person.getStudentId(), "outcome", "MANUAL_REVIEW", "reason", "LATE_CANCELLATION_ALREADY_RECORDED");
        }
        if (!"EXPECTED".equals(person.getAttendance())) {
            return Map.of("studentId", person.getStudentId(), "outcome", "UNCHANGED");
        }
        if ("MAKEUP".equals(person.getBillingKind())) {
            reopen(person);
            person.setCancellationAt(ClockHolder.instant());
            person.setCancellationActor(actor);
            person.setCancellationReason(reason);
            return Map.of("studentId", person.getStudentId(), "outcome", "REOPENED");
        }
        String timing = TimeSupport.timing(ClockHolder.instant(), session.getStartsAt(), session.getCancellationNoticeHoursSnapshot());
        applyCancellation(person, session, actor, timing, reason, true);
        return Map.of("studentId", person.getStudentId(), "outcome", "ENTITLEMENT_CREATED", "entitlementId", entitlementId(person));
    }

    private void applyCancellation(SessionParticipation participation, ClassSession session, UUID actor, String timing, String reason, boolean grant) {
        participation.setAttendance("CANCELLED");
        participation.setCancellationAt(ClockHolder.instant());
        participation.setCancellationActor(actor);
        participation.setCancellationTiming("TEACHER".equals(timing) ? TimeSupport.timing(ClockHolder.instant(), session.getStartsAt(), session.getCancellationNoticeHoursSnapshot()) : timing);
        participation.setCancellationReason(reason);
        if ("MAKEUP".equals(participation.getBillingKind())) {
            MakeupEntitlement entitlement = makeups.lock(participation.getMakeupEntitlementId()).orElseThrow(ApiExceptions::notFound);
            boolean early = "EARLY".equals(participation.getCancellationTiming());
            entitlement.setStatus(early || grant ? "OPEN" : "FORFEITED");
            entitlement.setResolvedAt(early || grant ? null : ClockHolder.instant());
            entitlement.setResolutionReason(reason);
            return;
        }
        if (grant) {
            ensureEntitlement(participation, session, reason);
        }
    }

    private void reopen(SessionParticipation participation) {
        participation.setAttendance("CANCELLED");
        MakeupEntitlement entitlement = makeups.lock(participation.getMakeupEntitlementId()).orElseThrow(ApiExceptions::notFound);
        entitlement.setStatus("OPEN");
        entitlement.setResolvedAt(null);
    }

    private void ensureEntitlement(SessionParticipation participation, ClassSession session, String reason) {
        if (!"REGULAR".equals(participation.getBillingKind())) {
            return;
        }
        if (makeups.findBySourceParticipationId(participation.getId()).isPresent()) {
            return;
        }
        MakeupEntitlement entitlement = new MakeupEntitlement();
        entitlement.setSourceParticipationId(participation.getId());
        entitlement.setStudentId(participation.getStudentId());
        entitlement.setTeacherId(session.getTeacherId());
        entitlement.setDurationMinutes(session.durationMinutes());
        entitlement.setStatus("OPEN");
        entitlement.setResolutionReason(reason);
        makeups.saveAndFlush(entitlement);
    }

    private void applyMakeupEffect(SessionParticipation participation, String effect, String reason) {
        MakeupEntitlement entitlement = makeups.lock(participation.getMakeupEntitlementId()).orElseThrow(ApiExceptions::notFound);
        if ("FULFILL".equals(effect)) {
            participation.setAttendance("ATTENDED");
            entitlement.setStatus("FULFILLED");
            entitlement.setResolvedAt(ClockHolder.instant());
        } else if ("FORFEIT".equals(effect)) {
            participation.setAttendance("NO_SHOW");
            entitlement.setStatus("FORFEITED");
            entitlement.setResolvedAt(ClockHolder.instant());
        } else if ("REOPEN".equals(effect)) {
            participation.setAttendance("CANCELLED");
            entitlement.setStatus("OPEN");
            entitlement.setResolvedAt(null);
        } else {
            throw ApiExceptions.bad("MAKEUP_EFFECT_REQUIRED", "Indica FULFILL, FORFEIT o REOPEN.");
        }
        entitlement.setResolutionReason(reason);
    }

    private void authorizeParticipation(Access access, SessionParticipation participation, ClassSession session) {
        if (access.admin() || (access.teacherId() != null && access.teacherId().equals(session.getTeacherId()))) {
            return;
        }
        if (access.studentId() != null && access.studentId().equals(participation.getStudentId())) {
            return;
        }
        throw ApiExceptions.notFound();
    }

    private boolean staff(Access access, ClassSession session) {
        return access.admin() || (access.teacherId() != null && access.teacherId().equals(session.getTeacherId()));
    }

    private Access actorAttendance() {
        Access access = currentUser.require();
        teaching.requirePermission(access, "attendance.manage");
        return access;
    }

    private UUID resolveStudent(Access access, UUID requested) {
        if (access.studentId() != null && !access.has("attendance.manage") && !access.admin()) {
            return access.studentId();
        }
        teaching.requirePermission(access, "attendance.manage");
        if (requested == null) {
            throw ApiExceptions.bad("STUDENT_REQUIRED", "Indica el alumno.");
        }
        teaching.requireStudent(requested, access);
        return requested;
    }

    private UUID entitlementId(SessionParticipation participation) {
        return makeups.findBySourceParticipationId(participation.getId()).map(MakeupEntitlement::getId).orElse(participation.getMakeupEntitlementId());
    }

    private Map<String, Object> participationView(SessionParticipation participation, UUID entitlement) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", participation.getId());
        body.put("attendance", participation.getAttendance());
        body.put("cancellationTiming", participation.getCancellationTiming());
        body.put("entitlementId", entitlement);
        body.put("version", participation.getVersion());
        return body;
    }

    private List<Map<String, Object>> resultsOf(ClassSession session) {
        return sessions.participations(session.getId()).stream()
                .map(person -> Map.<String, Object>of("studentId", person.getStudentId(), "outcome", "UNCHANGED"))
                .toList();
    }

    private Map<String, Object> requestView(ChangeRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", request.getId());
        body.put("participationId", request.getParticipationId());
        body.put("type", request.getType());
        body.put("status", request.getStatus());
        body.put("reason", request.getReason());
        body.put("proposedStartsAt", request.getProposedStartsAt());
        body.put("version", request.getVersion());
        return body;
    }

    private Map<String, Object> makeupView(MakeupEntitlement entitlement) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", entitlement.getId());
        body.put("studentId", entitlement.getStudentId());
        body.put("teacherId", entitlement.getTeacherId());
        body.put("sourceParticipationId", entitlement.getSourceParticipationId());
        body.put("durationMinutes", entitlement.getDurationMinutes());
        body.put("status", entitlement.getStatus());
        body.put("version", entitlement.getVersion());
        return body;
    }

    private void expectVersion(long actual, long expected) {
        if (actual != expected) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
    }

    public record ResultCommand(UUID participationId, String attendance) {
    }

    public record CorrectionCommand(UUID participationId, String attendance, Boolean grantMakeup, String makeupEffect) {
    }
}

interface MakeupRepository extends org.springframework.data.jpa.repository.JpaRepository<MakeupEntitlement, UUID> {
    java.util.Optional<MakeupEntitlement> findBySourceParticipationId(UUID sourceParticipationId);
    java.util.List<MakeupEntitlement> findByStudentIdOrderByCreatedAtAsc(UUID studentId);
    java.util.List<MakeupEntitlement> findByTeacherId(UUID teacherId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select m from MakeupEntitlement m where m.id = :id")
    java.util.Optional<MakeupEntitlement> lock(UUID id);
}

interface ChangeRequestRepository extends org.springframework.data.jpa.repository.JpaRepository<ChangeRequest, UUID> {
    java.util.List<ChangeRequest> findByParticipationIdOrderByCreatedAtAsc(UUID participationId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from ChangeRequest c where c.id = :id")
    java.util.Optional<ChangeRequest> lock(UUID id);
}
