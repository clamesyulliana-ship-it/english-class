package com.englishclass.scheduling;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class ScheduleExpander {

    public Plan expand(YearMonth month, List<VersionInput> versions, List<Membership> memberships,
                       List<Interval> blocks, List<Busy> teacherBusy, List<Busy> studentBusy) {
        List<Occurrence> occurrences = new ArrayList<>();
        List<Note> exclusions = new ArrayList<>();
        List<Note> conflicts = new ArrayList<>();
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            for (VersionInput version : versions) {
                if (!version.covers(day)) {
                    continue;
                }
                for (RuleInput rule : version.rules()) {
                    if (rule.weekday() != day.getDayOfWeek().getValue()) {
                        continue;
                    }
                    LocalDateTime local = LocalDateTime.of(day, rule.start());
                    List<ZoneOffset> offsets = version.zone().getRules().getValidOffsets(local);
                    if (offsets.isEmpty()) {
                        conflicts.add(new Note(day, "DST_GAP", "La hora local no existe por el cambio de horario."));
                        continue;
                    }
                    if (offsets.size() > 1) {
                        conflicts.add(new Note(day, "DST_OVERLAP", "La hora local es ambigua por el cambio de horario."));
                        continue;
                    }
                    Instant starts = local.atOffset(offsets.getFirst()).toInstant();
                    Instant ends = starts.plusSeconds(rule.durationMinutes() * 60L);
                    if (blocks.stream().anyMatch(block -> overlaps(starts, ends, block.start(), block.end()))) {
                        exclusions.add(new Note(day, "TEACHER_BLOCK", "La profesora no está disponible."));
                        continue;
                    }
                    if (teacherBusy.stream().anyMatch(busy -> overlaps(starts, ends, busy.start(), busy.end()))) {
                        conflicts.add(new Note(day, "TEACHER_OVERLAP", "La profesora ya tiene otra clase en ese horario."));
                        continue;
                    }
                    if (occurrences.stream().anyMatch(existing -> overlaps(starts, ends, existing.startsAt(), existing.endsAt()))) {
                        conflicts.add(new Note(day, "TEACHER_OVERLAP", "Dos reglas del mes se superponen."));
                        continue;
                    }
                    List<Seat> seats = new ArrayList<>();
                    boolean missingRate = false;
                    for (Membership membership : memberships) {
                        if (!membership.covers(day)) {
                            continue;
                        }
                        RateInput rate = membership.rateOn(day);
                        if (rate == null) {
                            missingRate = true;
                            conflicts.add(new Note(day, "MISSING_RATE", "Falta la tarifa vigente de un alumno."));
                            break;
                        }
                        if (studentBusy.stream().anyMatch(busy -> busy.studentId().equals(membership.studentId())
                                && overlaps(starts, ends, busy.start(), busy.end()))
                                || occurrences.stream().anyMatch(existing -> existing.seats().stream()
                                .anyMatch(seat -> seat.studentId().equals(membership.studentId()))
                                && overlaps(starts, ends, existing.startsAt(), existing.endsAt()))) {
                            conflicts.add(new Note(day, "STUDENT_OVERLAP", "Un alumno ya tiene otra clase en ese horario."));
                            missingRate = true;
                            break;
                        }
                        seats.add(new Seat(membership.enrollmentId(), membership.studentId(), rate.hourly(), rate.currency()));
                    }
                    if (missingRate) {
                        continue;
                    }
                    if (seats.isEmpty()) {
                        exclusions.add(new Note(day, "NO_PARTICIPANTS", "No hay alumnos activos ese día."));
                        continue;
                    }
                    seats.sort(Comparator.comparing(Seat::studentId));
                    occurrences.add(new Occurrence(rule.id(), day, starts, ends, version.zone().getId(),
                            version.noticeHours(), seats));
                }
            }
        }
        return new Plan(occurrences, exclusions, conflicts);
    }

    public static boolean overlaps(Instant start, Instant end, Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end);
    }

    public record VersionInput(UUID id, LocalDate validFrom, LocalDate validTo, ZoneId zone, int noticeHours, List<RuleInput> rules) {
        boolean covers(LocalDate day) {
            return !day.isBefore(validFrom) && (validTo == null || day.isBefore(validTo));
        }
    }

    public record RuleInput(UUID id, int weekday, LocalTime start, int durationMinutes) {
    }

    public record Membership(UUID enrollmentId, UUID studentId, LocalDate validFrom, LocalDate validTo, boolean active, List<RateInput> rates) {
        boolean covers(LocalDate day) {
            return active && !day.isBefore(validFrom) && (validTo == null || day.isBefore(validTo));
        }

        RateInput rateOn(LocalDate day) {
            return rates.stream().filter(rate -> !day.isBefore(rate.validFrom()) && (rate.validTo() == null || day.isBefore(rate.validTo())))
                    .findFirst().orElse(null);
        }
    }

    public record RateInput(LocalDate validFrom, LocalDate validTo, BigDecimal hourly, String currency) {
    }

    public record Interval(Instant start, Instant end) {
    }

    public record Busy(UUID studentId, Instant start, Instant end) {
    }

    public record Seat(UUID enrollmentId, UUID studentId, BigDecimal hourly, String currency) {
    }

    public record Occurrence(UUID ruleId, LocalDate localDate, Instant startsAt, Instant endsAt, String zone, int noticeHours, List<Seat> seats) {
    }

    public record Note(LocalDate date, String code, String detail) {
    }

    public record Plan(List<Occurrence> occurrences, List<Note> exclusions, List<Note> conflicts) {
    }
}
