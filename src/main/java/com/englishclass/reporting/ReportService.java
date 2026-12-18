package com.englishclass.reporting;

import com.englishclass.attendance.AttendanceService;
import com.englishclass.attendance.MakeupEntitlement;
import com.englishclass.billing.BillingService;
import com.englishclass.scheduling.ClassSession;
import com.englishclass.scheduling.SessionAccess;
import com.englishclass.scheduling.SessionParticipation;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.ClockHolder;
import com.englishclass.teaching.TeachingAccess;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final CurrentUser currentUser;
    private final TeachingAccess teaching;
    private final SessionAccess sessions;
    private final BillingService billing;
    private final AttendanceService attendance;

    public ReportService(CurrentUser currentUser, TeachingAccess teaching, SessionAccess sessions,
                         BillingService billing, AttendanceService attendance) {
        this.currentUser = currentUser;
        this.teaching = teaching;
        this.sessions = sessions;
        this.billing = billing;
        this.attendance = attendance;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> monthly(YearMonth period) {
        var access = currentUser.require();
        teaching.requirePermission(access, "reports.read");
        var teacher = teaching.requireActingTeacher(access);
        ZoneId zone = ZoneId.of(teacher.getTimezone());
        Instant from = period.atDay(1).atStartOfDay(zone).toInstant();
        Instant to = period.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
        List<ClassSession> monthSessions = sessions.between(from, to).stream()
                .filter(session -> session.getTeacherId().equals(teacher.getId())).toList();
        long held = monthSessions.stream().filter(session -> "COMPLETED".equals(session.getStatus())).count();
        Map<UUID, Map<String, Long>> byStudent = new LinkedHashMap<>();
        for (ClassSession session : monthSessions) {
            for (SessionParticipation participation : sessions.participations(session.getId())) {
                if (!"REGULAR".equals(participation.getBillingKind())) {
                    continue;
                }
                Map<String, Long> stats = byStudent.computeIfAbsent(participation.getStudentId(), ignored -> new LinkedHashMap<>());
                increment(stats, "planned");
                increment(stats, switch (participation.getAttendance()) {
                    case "ATTENDED" -> "attended";
                    case "NO_SHOW" -> "noShow";
                    case "CANCELLED" -> "EARLY".equals(participation.getCancellationTiming()) ? "cancelledEarly" : "cancelledLate";
                    default -> "expected";
                });
            }
        }
        List<MakeupEntitlement> entitlements = attendance.entitlementsForTeacher(teacher.getId());
        long generated = entitlements.stream().filter(item -> !item.getCreatedAt().isBefore(from) && item.getCreatedAt().isBefore(to)).count();
        Map<String, Object> makeups = Map.of(
                "generated", generated,
                "open", entitlements.stream().filter(item -> "OPEN".equals(item.getStatus())).count(),
                "reserved", entitlements.stream().filter(item -> "RESERVED".equals(item.getStatus())).count(),
                "fulfilled", entitlements.stream().filter(item -> "FULFILLED".equals(item.getStatus())).count(),
                "minutesOpen", entitlements.stream().filter(item -> "OPEN".equals(item.getStatus()) || "RESERVED".equals(item.getStatus()))
                        .mapToInt(MakeupEntitlement::getDurationMinutes).sum());
        List<Map<String, Object>> currencies = billing.currencyRows(teacher.getId(), period, zone);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("period", period.toString());
        body.put("sessionsHeld", held);
        body.put("sessionsScheduled", monthSessions.stream().filter(session -> "SCHEDULED".equals(session.getStatus())).count());
        body.put("students", byStudent);
        body.put("makeups", makeups);
        body.put("currencies", currencies);
        body.put("queriedAt", ClockHolder.instant());
        return body;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> annual(int year) {
        var access = currentUser.require();
        teaching.requirePermission(access, "reports.read");
        List<Map<String, Object>> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            months.add(monthly(YearMonth.of(year, month)));
        }
        return Map.of("year", year, "months", months);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> portalSummary() {
        var access = currentUser.require();
        if (!access.has("portal.read")) {
            throw ApiExceptions.forbidden();
        }
        if (access.studentId() == null) {
            return Map.of("currencies", List.of(), "makeups", List.of());
        }
        Map<String, Object> summary = billing.accountSummary(access.studentId(), null, null);
        summary = new LinkedHashMap<>(summary);
        summary.put("makeups", attendance.listMakeups(access.studentId(), null));
        return summary;
    }

    private static void increment(Map<String, Long> stats, String key) {
        stats.merge(key, 1L, Long::sum);
    }
}
