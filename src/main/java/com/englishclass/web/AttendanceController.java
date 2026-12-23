package com.englishclass.web;

import com.englishclass.attendance.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
@Tag(name = "Attendance")
@SecurityRequirement(name = "bearer")
public class AttendanceController {

    private final AttendanceService attendance;

    public AttendanceController(AttendanceService attendance) {
        this.attendance = attendance;
    }

    @PostMapping("/sessions/{id}/cancel")
    @Operation(summary = "Cancel the class for everyone", description = "Each participant gets their own result. An earlier late cancellation stays under review and is not converted automatically.")
    Map<String, Object> cancelSession(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return attendance.cancelSession(id, request.version(), request.reason());
    }

    @PostMapping("/sessions/{id}/complete")
    @Operation(summary = "Close attendance", description = "Only after endsAt. Each EXPECTED participant becomes ATTENDED or NO_SHOW.")
    Map<String, Object> complete(@PathVariable UUID id, @RequestBody ApiRequests.CompleteRequest request) {
        return attendance.complete(id, request.version(), request.results().stream()
                .map(result -> new AttendanceService.ResultCommand(result.participationId(), result.attendance())).toList());
    }

    @PostMapping("/sessions/{id}/correct-attendance")
    @Operation(summary = "Correct attendance that is already closed")
    Map<String, Object> correct(@PathVariable UUID id, @RequestBody ApiRequests.CorrectRequest request) {
        return attendance.correct(id, request.version(), request.reason(), request.corrections().stream()
                .map(item -> new AttendanceService.CorrectionCommand(item.participationId(), item.attendance(), item.grantMakeup(), item.makeupEffect())).toList());
    }

    @PostMapping("/participations/{id}/cancel")
    @Operation(summary = "Cancel one student", description = "Does not cancel classmates. An early notice, including a notice exactly at the threshold, keeps the payment and opens a make-up. A late notice keeps the payment and does not open one. Repeating the cancellation does not duplicate the entitlement.")
    Map<String, Object> cancelParticipation(@PathVariable UUID id, @RequestBody ApiRequests.CancelParticipation request) {
        return attendance.cancelParticipation(id, request.version(), request.reason(), request.classification());
    }

    @GetMapping("/participations/{id}/change-requests")
    @Operation(summary = "View change requests for a participation")
    List<Map<String, Object>> requests(@PathVariable UUID id) {
        return attendance.listRequests(id);
    }

    @PostMapping("/participations/{id}/change-requests")
    @Operation(summary = "Request a change", description = "It stays pending. It does not move or cancel the class.")
    Map<String, Object> requestChange(@PathVariable UUID id, @RequestBody ApiRequests.ChangeRequestBody request) {
        return attendance.requestChange(id, request.type(), request.proposedStartsAt(), request.reason());
    }

    @PostMapping("/change-requests/{id}/resolve")
    @Operation(summary = "Resolve a request", description = "GRANT_MAKEUP only when the participation is already cancelled and has no other entitlement.")
    Map<String, Object> resolve(@PathVariable UUID id, @RequestBody ApiRequests.ResolveRequest request) {
        return attendance.resolve(id, request.version(), request.decision(), request.effect(), request.reason());
    }

    @GetMapping("/makeup-entitlements")
    @Operation(summary = "List make-up entitlements", description = "An entitlement cannot be used twice. A money balance is not a make-up class.")
    List<Map<String, Object>> makeups(
            @Parameter(description = "If omitted, a student sees only their own.") @RequestParam(required = false) UUID studentId,
            @Parameter(description = "OPEN, RESERVED, FULFILLED, or FORFEITED.") @RequestParam(required = false) String status) {
        return attendance.listMakeups(studentId, status);
    }

    @PostMapping("/makeup-entitlements/{id}/assign")
    @Operation(summary = "Assign a make-up class", description = "The target class belongs to the same teacher and has the same duration. It does not create another charge.")
    Map<String, Object> assign(@PathVariable UUID id, @RequestBody ApiRequests.AssignRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return attendance.assign(id, request.entitlementVersion(), request.sessionId(), request.sessionVersion(), key);
    }

    @PostMapping("/makeup-entitlements/{id}/release")
    @Operation(summary = "Release a reserved make-up class", description = "The same entitlement returns to OPEN.")
    Map<String, Object> release(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return attendance.release(id, request.version(), request.reason());
    }
}
