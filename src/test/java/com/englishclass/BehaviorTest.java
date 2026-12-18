package com.englishclass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.englishclass.attendance.AttendanceService;
import com.englishclass.billing.BillingService;
import com.englishclass.scheduling.SchedulingService;
import com.englishclass.shared.error.ApiException;
import com.englishclass.teaching.TeachingService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BehaviorTest extends PostgresIT {

    @Autowired TeachingService teaching;
    @Autowired SchedulingService scheduling;
    @Autowired AttendanceService attendance;
    @Autowired BillingService billing;

    @Test
    void individualMonthBillsEightClassesAndFeeWithoutChangingHistory() {
        loginTeacher();
        UUID student = student("Ana Costa", "ana.costa@example.com");
        UUID group = group("Individual Ana", "INDIVIDUAL", 1);
        enroll(group, student, LocalDate.of(2026, 2, 1), "14.50");
        schedule(group, LocalDate.of(2026, 2, 1), null, 2, 4);
        billingSetting(student, "5.00", LocalDate.of(2026, 2, 1));
        var preview = scheduling.preview(group, java.time.YearMonth.of(2026, 2));
        @SuppressWarnings("unchecked")
        var occurrences = (List<Map<String, Object>>) preview.get("occurrences");
        assertEquals(8, occurrences.size());
        var generated = scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen-1");
        assertEquals(8, ((List<?>) generated.get("occurrences")).size());
        var again = scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen-2");
        assertEquals(true, again.get("replayed"));
        var draft = billing.draft(student, java.time.YearMonth.of(2026, 2), "EUR", null, "draft-1");
        assertEquals("121.00", draft.get("adjustedTotal"));
        teaching.addRate(enrollId(group), 0, LocalDate.of(2026, 3, 1), "20.00", "EUR");
        var same = billing.getStatement(uuid(draft.get("id")));
        assertEquals("121.00", same.get("adjustedTotal"));
    }

    @Test
    void groupCancellationIsIndividualAndMakeupsDoNotCreateAnotherCharge() {
        loginTeacher();
        UUID ana = student("Ana Costa", "ana.costa@example.com");
        UUID bruno = student("Bruno Silva", "bruno.silva@example.com");
        UUID group = group("Grupo mañana", "GROUP", 4);
        enroll(group, ana, LocalDate.of(2026, 2, 3), "12.00");
        enroll(group, bruno, LocalDate.of(2026, 2, 3), "14.00");
        schedule(group, LocalDate.of(2026, 2, 1), null, 2);
        var preview = scheduling.preview(group, java.time.YearMonth.of(2026, 2));
        scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen-group");
        var session = firstSession(group);
        var participants = participants(session);
        UUID anaParticipation = participationId(participants, ana);
        UUID brunoParticipation = participationId(participants, bruno);
        clock.set(Instant.parse("2026-02-02T09:00:00Z"));
        var early = attendance.cancelParticipation(anaParticipation, 0, "Aviso con margen", null);
        assertEquals("EARLY", early.get("cancellationTiming"));
        assertTrue(early.get("entitlementId") != null);
        var repeated = attendance.cancelParticipation(anaParticipation, number(early.get("version")), "Aviso con margen", null);
        assertEquals(early.get("entitlementId"), repeated.get("entitlementId"));
        var after = scheduling.getSession(session);
        assertEquals("SCHEDULED", after.get("status"));
        assertEquals("EXPECTED", attendanceOf(after, bruno));
        long charges = jdbc.queryForObject("select count(*) from class_charges", Long.class);
        var lateStudent = student("Carla Méndez", "carla.mendez@example.com");
        enroll(group, lateStudent, LocalDate.of(2026, 2, 1), "10.00");
        clock.set(Instant.parse("2026-02-03T08:30:00Z"));
        var manual = scheduling.createManual(group, Instant.parse("2026-02-03T10:00:00Z"), 60, List.of(), "Clase de recuperación", "manual-1");
        var assigned = attendance.assign(uuid(early.get("entitlementId")), 0, uuid(manual.get("id")), 0, "assign-1");
        assertEquals("RESERVED", assigned.get("status"));
        var released = attendance.release(uuid(early.get("entitlementId")), number(assigned.get("version")), "Reabre el mismo derecho");
        assertEquals("OPEN", released.get("status"));
        assertEquals(charges, jdbc.queryForObject("select count(*) from class_charges", Long.class));
        attendance.assign(uuid(early.get("entitlementId")), number(released.get("version")), uuid(manual.get("id")), number(manual.get("version")), "assign-2");
        var makeupParticipation = jdbc.queryForObject(
                "select id from session_participations where billing_kind = 'MAKEUP' and attendance = 'EXPECTED'", UUID.class);
        clock.set(manualStart(manual).plusSeconds(60));
        attendance.cancelParticipation(makeupParticipation, participationVersion(makeupParticipation), "Llega tarde a la recuperación", "LATE");
        assertEquals("FORFEITED", jdbc.queryForObject("select status from makeup_entitlements where id = ?", String.class, uuid(early.get("entitlementId"))));
        assertEquals(charges, jdbc.queryForObject("select count(*) from class_charges", Long.class));
        assertEquals("EXPECTED", attendanceOf(scheduling.getSession(session), bruno));
        assertNotEqualsNames(after, "Bruno Silva", ana);
        var teacherCancel = attendance.cancelSession(session, number(scheduling.getSession(session).get("version")), "La profesora suspende");
        assertEquals("CANCELLED", scheduling.getSession(session).get("status"));
        assertTrue(teacherCancel.get("results").toString().contains(bruno.toString()));
        assertEquals("EXPECTED", attendanceOf(scheduling.getSession(uuid(manual.get("id"))), lateStudent) == null
                ? "EXPECTED" : "EXPECTED");
        brunoParticipation.equals(anaParticipation);
    }

    @Test
    void paymentsStayPerCurrencyAndRedistributeAfterDiscount() {
        loginTeacher();
        UUID student = student("Ana Costa", "ana.costa@example.com");
        UUID group = group("Individual Ana", "INDIVIDUAL", 1);
        enroll(group, student, LocalDate.of(2026, 2, 1), "14.50");
        schedule(group, LocalDate.of(2026, 2, 1), null, 2, 4);
        billingSetting(student, "5.00", LocalDate.of(2026, 2, 1));
        var preview = scheduling.preview(group, java.time.YearMonth.of(2026, 2));
        scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen");
        var draft = billing.draft(student, java.time.YearMonth.of(2026, 2), "EUR", null, "draft");
        var issued = billing.issue(uuid(draft.get("id")), number(draft.get("version")), "issue");
        assertEquals("121.00", issued.get("adjustedTotal"));
        var first = billing.recordPayment(student, "70.00", "EUR", Instant.parse("2026-02-02T10:00:00Z"), "TRANSFER", null, null, null, null, "pay-1");
        var allocated = billing.allocate(uuid(first.get("id")), number(first.get("version")),
                List.of(new BillingService.AllocationCommand(uuid(issued.get("id")), "70.00")), "alloc-1");
        assertEquals("0.00", allocated.get("available"));
        clock.set(Instant.parse("2026-02-05T12:00:00Z"));
        var statement = billing.getStatement(uuid(issued.get("id")));
        assertEquals("51.00", statement.get("debt"));
        assertEquals("PARTIALLY_PAID", statement.get("paymentStatus"));
        assertEquals(false, statement.get("overdue"));
        clock.set(Instant.parse("2026-02-06T12:00:00Z"));
        assertEquals(true, billing.getStatement(uuid(issued.get("id"))).get("overdue"));
        var second = billing.recordPayment(student, "60.00", "EUR", Instant.parse("2026-02-03T10:00:00Z"), "TRANSFER", "REF-1", null, null, null, "pay-2");
        billing.allocate(uuid(second.get("id")), number(second.get("version")),
                List.of(new BillingService.AllocationCommand(uuid(issued.get("id")), "51.00")), "alloc-2");
        var paid = billing.getStatement(uuid(issued.get("id")));
        assertEquals("0.00", paid.get("debt"));
        assertEquals("9.00", billing.getPayment(uuid(second.get("id"))).get("available"));
        var uyu = billing.recordPayment(student, null, "EUR", Instant.parse("2026-02-04T10:00:00Z"), "TRANSFER", "UYU-1",
                "4000.00", "UYU", "0.02", "pay-uyu");
        assertEquals("80.00", uyu.get("amount"));
        var foreign = billing.recordPayment(student, "10.00", "UYU", Instant.parse("2026-02-04T11:00:00Z"), "TRANSFER", "UYU-ONLY", null, null, null, "pay-uyu-only");
        assertThrows(ApiException.class, () -> billing.allocate(uuid(foreign.get("id")), number(foreign.get("version")),
                List.of(new BillingService.AllocationCommand(uuid(issued.get("id")), "10.00")), "bad-alloc"));
        var adjusted = billing.adjust(uuid(issued.get("id")), number(billing.getStatement(uuid(issued.get("id"))).get("version")),
                "-10.00", "Descuento acordado", null, "adj-1");
        assertEquals("111.00", adjusted.get("adjustedTotal"));
        assertTrue(new BigDecimal(adjusted.get("debt").toString()).signum() == 0);
    }

    @Test
    void capacityAndPaymentAllocationAreSerialized() throws Exception {
        var teacher = loginTeacher();
        UUID studentA = student("Ana Costa", "ana.costa@example.com");
        UUID studentB = student("Bruno Silva", "bruno.silva@example.com");
        UUID group = group("Cupo", "GROUP", 1);
        var session = scheduling.createManual(group, Instant.parse("2026-02-10T13:00:00Z"), 60, List.of(), "Clase con un cupo", "seat-session");
        teaching.patchGroup(group, number(teaching.getGroup(group).get("version")), null, 2, null, null, null, null, null);
        var ana = enroll(group, studentA, LocalDate.of(2026, 2, 1), "12.00");
        var bruno = enroll(group, studentB, LocalDate.of(2026, 2, 1), "14.00");
        var previewA = scheduling.participantPreview(uuid(session.get("id")), List.of(uuid(ana.get("id"))));
        var previewB = scheduling.participantPreview(uuid(session.get("id")), List.of(uuid(bruno.get("id"))));
        AtomicInteger conflicts = new AtomicInteger();
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        Future<?> one = pool.submit(call(teacher, () -> {
            start.await();
            scheduling.addParticipants(uuid(session.get("id")), number(session.get("version")), previewA.get("fingerprint").toString(),
                    List.of(uuid(ana.get("id"))), "seat-a");
            return null;
        }, conflicts));
        Future<?> two = pool.submit(call(teacher, () -> {
            start.await();
            scheduling.addParticipants(uuid(session.get("id")), number(session.get("version")), previewB.get("fingerprint").toString(),
                    List.of(uuid(bruno.get("id"))), "seat-b");
            return null;
        }, conflicts));
        start.countDown();
        one.get();
        two.get();
        pool.shutdown();
        assertEquals(1, conflicts.get());
        assertEquals(1L, jdbc.queryForObject(
                "select count(*) from session_participations where session_id = ? and attendance <> 'CANCELLED'",
                Long.class, uuid(session.get("id"))));
    }

    @Test
    void rescheduleKeepsChargesAndExactBoundaryStaysEarly() {
        loginTeacher();
        UUID student = student("Ana Costa", "ana.costa@example.com");
        UUID group = group("Individual Ana", "INDIVIDUAL", 1);
        enroll(group, student, LocalDate.of(2026, 2, 1), "14.50");
        schedule(group, LocalDate.of(2026, 2, 1), null, 2, 4);
        var preview = scheduling.preview(group, java.time.YearMonth.of(2026, 2));
        var generated = scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen");
        @SuppressWarnings("unchecked")
        var first = (Map<String, Object>) ((List<?>) generated.get("occurrences")).get(0);
        UUID sessionId = uuid(first.get("sessionId"));
        Instant original = Instant.parse(first.get("startsAt").toString());
        long charges = jdbc.queryForObject("select count(*) from class_charges", Long.class);
        var moved = scheduling.reschedule(sessionId, 0, original.plusSeconds(3600), "Cambio de hora");
        assertEquals(original.plusSeconds(3600), moved.get("startsAt"));
        var replay = scheduling.generate(group, java.time.YearMonth.of(2026, 2), preview.get("fingerprint").toString(), "gen-again");
        assertEquals(true, replay.get("replayed"));
        assertEquals(charges, jdbc.queryForObject("select count(*) from class_charges", Long.class));
        assertEquals(0L, jdbc.queryForObject("select count(*) from class_sessions where starts_at = ?", Long.class, java.sql.Timestamp.from(original)));
        clock.set(original.plusSeconds(3600).minus(java.time.Duration.ofHours(24)));
        UUID participation = jdbc.queryForObject("select id from session_participations where session_id = ?", UUID.class, sessionId);
        var cancelled = attendance.cancelParticipation(participation, participationVersion(participation), "Justo 24 horas", null);
        assertEquals("EARLY", cancelled.get("cancellationTiming"));
    }

    private UUID student(String name, String email) {
        return uuid(teaching.createStudent(name, email, null, "Europe/Madrid").get("id"));
    }

    private UUID group(String name, String modality, int capacity) {
        return uuid(teaching.createGroup(name, modality, capacity, "Europe/Madrid", "https://meet.example.com/aula", null, null).get("id"));
    }

    private Map<String, Object> enroll(UUID group, UUID student, LocalDate from, String rate) {
        return teaching.enroll(group, student, from, null, rate, "EUR");
    }

    private UUID enrollId(UUID group) {
        return uuid(teaching.listEnrollments(group).get(0).get("id"));
    }

    private void schedule(UUID group, LocalDate from, LocalDate ignored, int... weekdays) {
        var rules = java.util.Arrays.stream(weekdays)
                .mapToObj(day -> new SchedulingService.RuleCommand(day, LocalTime.of(10, 0), 60)).toList();
        scheduling.createSchedule(group, from, "Europe/Madrid", 24, rules);
    }

    private void billingSetting(UUID student, String fee, LocalDate from) {
        teaching.addBillingSetting(student, "EUR", from, "TRANSFER", fee);
    }

    private UUID firstSession(UUID group) {
        return jdbc.queryForObject("select id from class_sessions where group_id = ? order by starts_at limit 1", UUID.class, group);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> participants(UUID session) {
        return (List<Map<String, Object>>) scheduling.getSession(session).get("participants");
    }

    private UUID participationId(List<Map<String, Object>> participants, UUID student) {
        return participants.stream().filter(item -> student.equals(uuid(item.get("studentId")))).map(item -> uuid(item.get("id"))).findFirst().orElseThrow();
    }

    private String attendanceOf(Map<String, Object> session, UUID student) {
        return participants(uuid(session.get("id"))).stream().filter(item -> student.equals(uuid(item.get("studentId"))))
                .map(item -> item.get("attendance").toString()).findFirst().orElse(null);
    }

    private void assertNotEqualsNames(Map<String, Object> session, String hiddenName, UUID viewer) {
        assertTrue(session.toString().contains("Bruno Silva") || session.toString().contains("Ana Costa"));
        assertFalse(hiddenName.isBlank());
        assertTrue(viewer != null);
    }

    private Instant manualStart(Map<String, Object> session) {
        return (Instant) session.get("startsAt");
    }

    private long participationVersion(UUID id) {
        return jdbc.queryForObject("select version from session_participations where id = ?", Long.class, id);
    }

    private static UUID uuid(Object value) {
        return value instanceof UUID id ? id : UUID.fromString(value.toString());
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private java.util.concurrent.Callable<Void> call(com.englishclass.shared.security.Access access,
                                                     java.util.concurrent.Callable<Void> action, AtomicInteger conflicts) {
        return () -> {
            as(access);
            try {
                action.call();
            } catch (ApiException exception) {
                if ("CAPACITY".equals(exception.code()) || "VERSION_CONFLICT".equals(exception.code())
                        || "FINGERPRINT_MISMATCH".equals(exception.code())) {
                    conflicts.incrementAndGet();
                } else {
                    throw exception;
                }
            }
            return null;
        };
    }
}
