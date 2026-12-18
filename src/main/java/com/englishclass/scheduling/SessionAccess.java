package com.englishclass.scheduling;

import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.time.ClockHolder;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SessionAccess {

    private final ClassSessionRepository sessions;
    private final SessionParticipationRepository participations;
    private final SessionEventRepository events;

    public SessionAccess(ClassSessionRepository sessions, SessionParticipationRepository participations,
                         SessionEventRepository events) {
        this.sessions = sessions;
        this.participations = participations;
        this.events = events;
    }

    public ClassSession lock(UUID id) {
        return sessions.lock(id).orElseThrow(ApiExceptions::notFound);
    }

    public ClassSession get(UUID id) {
        return sessions.findById(id).orElseThrow(ApiExceptions::notFound);
    }

    public ClassSession save(ClassSession session) {
        return sessions.save(session);
    }

    public List<SessionParticipation> participations(UUID sessionId) {
        return participations.findBySessionId(sessionId);
    }

    public List<SessionParticipation> participationsOfStudent(UUID studentId) {
        return participations.findByStudentId(studentId);
    }

    public SessionParticipation participation(UUID id) {
        return participations.findById(id).orElseThrow(ApiExceptions::notFound);
    }

    public SessionParticipation save(SessionParticipation participation) {
        return participations.save(participation);
    }

    public java.util.Optional<SessionParticipation> findBySessionAndStudent(UUID sessionId, UUID studentId) {
        return participations.findBySessionIdAndStudentId(sessionId, studentId);
    }

    public List<ClassSession> between(Instant from, Instant to) {
        return sessions.between(from, to);
    }

    public List<ClassSession> teacherBusy(UUID teacherId, Instant from, Instant to) {
        return sessions.teacherBusy(teacherId, from, to);
    }

    public List<SessionParticipation> studentBusy(UUID studentId, Instant from, Instant to) {
        return participations.busy(studentId, from, to);
    }

    public ClassSession sessionOf(SessionParticipation participation) {
        return get(participation.getSessionId());
    }

    public void event(UUID sessionId, UUID participationId, String type, UUID actorId, String before, String after, String reason) {
        events.save(SessionEvent.of(sessionId, participationId, type, actorId, ClockHolder.instant(), before, after, reason));
    }
}
