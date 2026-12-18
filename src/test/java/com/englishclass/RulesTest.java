package com.englishclass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.englishclass.billing.Ledger;
import com.englishclass.scheduling.ScheduleExpander;
import com.englishclass.shared.money.MoneyMath;
import com.englishclass.shared.time.TimeSupport;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RulesTest {

    @Test
    void classAmountUsesHalfUpAndThirtyMinutes() {
        assertEquals(new BigDecimal("7.25"), MoneyMath.classAmount(new BigDecimal("14.50"), 30));
        assertEquals(new BigDecimal("116.00"), MoneyMath.classAmount(new BigDecimal("14.50"), 60).multiply(new BigDecimal("8")));
    }

    @Test
    void exactNoticeIsEarlyAndOneNanosecondLaterIsLate() {
        Instant start = Instant.parse("2026-03-10T13:00:00Z");
        Instant exact = start.minus(java.time.Duration.ofHours(24));
        assertEquals("EARLY", TimeSupport.timing(exact, start, 24));
        assertEquals("LATE", TimeSupport.timing(exact.plusNanos(1), start, 24));
    }

    @Test
    void dueDateIsInclusiveThroughDayFive() {
        assertFalse(Ledger.overdue(LocalDate.of(2026, 2, 5), LocalDate.of(2026, 2, 5), new BigDecimal("1.00"), "ISSUED"));
        assertTrue(Ledger.overdue(LocalDate.of(2026, 2, 6), LocalDate.of(2026, 2, 5), new BigDecimal("1.00"), "ISSUED"));
    }

    @Test
    void februaryTuesdayThursdayHasEightRealDatesAndDstIsVisible() {
        UUID ruleA = UUID.randomUUID();
        UUID ruleB = UUID.randomUUID();
        var version = new ScheduleExpander.VersionInput(UUID.randomUUID(), LocalDate.of(2026, 2, 1), null,
                ZoneId.of("Europe/Madrid"), 24, List.of(
                new ScheduleExpander.RuleInput(ruleA, 2, LocalTime.of(10, 0), 60),
                new ScheduleExpander.RuleInput(ruleB, 4, LocalTime.of(10, 0), 60)));
        var membership = new ScheduleExpander.Membership(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 2, 1), null, true,
                List.of(new ScheduleExpander.RateInput(LocalDate.of(2026, 2, 1), null, new BigDecimal("14.50"), "EUR")));
        var february = new ScheduleExpander().expand(YearMonth.of(2026, 2), List.of(version), List.of(membership), List.of(), List.of(), List.of());
        assertEquals(8, february.occurrences().size());
        assertTrue(february.conflicts().isEmpty());

        var gapRule = new ScheduleExpander.RuleInput(UUID.randomUUID(), 7, LocalTime.of(2, 30), 60);
        var march = new ScheduleExpander.VersionInput(UUID.randomUUID(), LocalDate.of(2026, 3, 1), null,
                ZoneId.of("Europe/Madrid"), 24, List.of(gapRule));
        var gap = new ScheduleExpander().expand(YearMonth.of(2026, 3), List.of(march), List.of(membership), List.of(), List.of(), List.of());
        assertTrue(gap.conflicts().stream().anyMatch(note -> "DST_GAP".equals(note.code())));

        Instant end = Instant.parse("2026-02-03T10:00:00Z");
        assertFalse(ScheduleExpander.overlaps(end.minusSeconds(3600), end, end, end.plusSeconds(3600)));
        assertTrue(ScheduleExpander.overlaps(end.minusSeconds(3600), end.plusSeconds(60), end, end.plusSeconds(3600)));
    }

    @Test
    void midMonthVersionCountsOnlyRealOccurrences() {
        ZoneId zone = ZoneId.of("Europe/Madrid");
        var first = new ScheduleExpander.VersionInput(UUID.randomUUID(), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 16), zone, 24,
                List.of(new ScheduleExpander.RuleInput(UUID.randomUUID(), 2, LocalTime.of(10, 0), 60),
                        new ScheduleExpander.RuleInput(UUID.randomUUID(), 4, LocalTime.of(10, 0), 60)));
        var second = new ScheduleExpander.VersionInput(UUID.randomUUID(), LocalDate.of(2026, 2, 16), null, zone, 24,
                List.of(new ScheduleExpander.RuleInput(UUID.randomUUID(), 2, LocalTime.of(10, 0), 60)));
        var membership = new ScheduleExpander.Membership(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 2, 1), null, true,
                List.of(new ScheduleExpander.RateInput(LocalDate.of(2026, 2, 1), null, new BigDecimal("14.50"), "EUR")));
        var plan = new ScheduleExpander().expand(YearMonth.of(2026, 2), List.of(first, second), List.of(membership), List.of(), List.of(), List.of());
        long tuesdays = plan.occurrences().stream().filter(item -> item.localDate().getDayOfWeek().getValue() == 2).count();
        long thursdays = plan.occurrences().stream().filter(item -> item.localDate().getDayOfWeek().getValue() == 4).count();
        assertEquals(4, tuesdays);
        assertEquals(2, thursdays);
        assertTrue(plan.occurrences().stream().noneMatch(item -> item.localDate().isAfter(LocalDate.of(2026, 2, 28))
                || item.localDate().isBefore(LocalDate.of(2026, 2, 1))));
        assertEquals(ZoneOffset.ofHours(1), zone.getRules().getOffset(LocalDate.of(2026, 2, 3).atTime(10, 0).atZone(zone).toInstant()));
    }
}
