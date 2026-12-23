package com.englishclass.web;

import com.englishclass.scheduling.SchedulingService;
import com.englishclass.shared.page.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Schedule")
@SecurityRequirement(name = "bearer")
public class ScheduleController {

    private final SchedulingService scheduling;

    public ScheduleController(SchedulingService scheduling) {
        this.scheduling = scheduling;
    }

    @GetMapping("/groups/{id}/schedule-versions")
    @Operation(summary = "List schedule versions")
    List<Map<String, Object>> schedules(@PathVariable UUID id) {
        return scheduling.listSchedules(id);
    }

    @PostMapping("/groups/{id}/schedule-versions")
    @Operation(summary = "Publish a schedule version", description = "Closes the open version. It does not move classes that were already generated.")
    Map<String, Object> createSchedule(@PathVariable UUID id, @RequestBody ApiRequests.ScheduleRequest request) {
        var rules = request.rules().stream()
                .map(rule -> new SchedulingService.RuleCommand(rule.weekday(), rule.localStartTime(), rule.durationMinutes()))
                .toList();
        return scheduling.createSchedule(id, request.validFrom(), request.timezone(), request.cancellationNoticeHours(), rules);
    }

    @GetMapping("/groups/{id}/schedule-impact")
    @Operation(summary = "View future classes affected by a schedule change")
    List<Map<String, Object>> impact(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return scheduling.scheduleImpact(id, from, to);
    }

    @GetMapping("/teacher-blocks")
    @Operation(summary = "List teacher blocks")
    List<Map<String, Object>> blocks() {
        return scheduling.listBlocks();
    }

    @PostMapping("/teacher-blocks")
    @Operation(summary = "Block a time range", description = "Those days are excluded when the month is generated. They do not abort the confirmation.")
    Map<String, Object> createBlock(@RequestBody ApiRequests.BlockRequest request) {
        return scheduling.createBlock(request.startsAt(), request.endsAt(), request.reason());
    }

    @DeleteMapping("/teacher-blocks/{id}")
    @Operation(summary = "Remove a future block")
    ResponseEntity<Void> deleteBlock(@PathVariable UUID id) {
        scheduling.deleteBlock(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/groups/{id}/generation-preview")
    @Operation(summary = "Preview the month", description = "Returns the fingerprint, classes, exclusions, and conflicts. It writes nothing.")
    Map<String, Object> preview(@PathVariable UUID id, @RequestBody ApiRequests.PeriodRequest request) {
        return scheduling.preview(id, YearMonth.parse(request.period()));
    }

    @PostMapping("/groups/{id}/generate")
    @Operation(summary = "Confirm the month", description = "Requires the preview fingerprint. Repeating the same fingerprint returns the existing sessions. A conflict aborts the whole month.")
    Map<String, Object> generate(@PathVariable UUID id, @RequestBody ApiRequests.GenerateRequest request,
                                @Parameter(description = "The same key and the same body return the stored response.")
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.generate(id, YearMonth.parse(request.period()), request.fingerprint(), key);
    }

    @GetMapping("/sessions")
    @Operation(summary = "Schedule between two instants", description = "from and to are required. The maximum range is 366 days.")
    PageResponse<Map<String, Object>> sessions(
            @Parameter(description = "Inclusive start, in UTC.") @RequestParam Instant from,
            @Parameter(description = "Exclusive end, in UTC.") @RequestParam Instant to,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) UUID studentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return scheduling.agenda(from, to, groupId, studentId, ApiPages.page(page), ApiPages.size(size));
    }

    @PostMapping("/sessions")
    @Operation(summary = "Create a manual class")
    Map<String, Object> createSession(@RequestBody ApiRequests.ManualSessionRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.createManual(request.groupId(), request.startsAt(), request.durationMinutes(), request.enrollmentIds(), request.reason(), key);
    }

    @GetMapping("/sessions/{id}")
    @Operation(summary = "View a class", description = "The teacher sees every participant. The student sees only their own participation.")
    Map<String, Object> session(@PathVariable UUID id) {
        return scheduling.getSession(id);
    }

    @PostMapping("/sessions/{id}/participants/preview")
    @Operation(summary = "Preview adding students to a class", description = "Calculates the amount and fingerprint. It does not take a seat.")
    Map<String, Object> participantPreview(@PathVariable UUID id, @RequestBody ApiRequests.ParticipantsRequest request) {
        return scheduling.participantPreview(id, request.enrollmentIds());
    }

    @PostMapping("/sessions/{id}/participants")
    @Operation(summary = "Add participants", description = "Requires the preview fingerprint and respects the seat count frozen on the session.")
    Map<String, Object> addParticipants(@PathVariable UUID id, @RequestBody ApiRequests.ParticipantsConfirm request,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.addParticipants(id, request.version(), request.fingerprint(), request.enrollmentIds(), key);
    }

    @PostMapping("/sessions/{id}/reschedule")
    @Operation(summary = "Move a class", description = "Keeps the duration and the charges. The billing month does not change.")
    Map<String, Object> reschedule(@PathVariable UUID id, @RequestBody ApiRequests.RescheduleRequest request) {
        return scheduling.reschedule(id, request.version(), request.startsAt(), request.reason());
    }
}
