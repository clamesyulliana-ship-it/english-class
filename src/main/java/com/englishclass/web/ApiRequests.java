package com.englishclass.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class ApiRequests {

    private ApiRequests() {
    }

    @Schema(description = "Account invitation. The inviter chooses the role, not the person who accepts.")
    public record InviteRequest(
            @Schema(example = "ana.costa@example.com") String email,
            @Schema(example = "Ana Costa") String displayName,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(allowableValues = {"ADMIN", "TEACHER", "STUDENT"}) String role,
            @Schema(description = "Required when the role is STUDENT.") UUID studentId) {
    }

    @Schema(description = "Invitation email. If omitted, the student contact email is used.")
    public record InviteStudentRequest(@Schema(example = "ana.costa@example.com") String email) {
    }

    @Schema(description = "Replaces every role on the account.")
    public record RolesRequest(long version, @Schema(example = "[\"TEACHER\"]") List<String> roles) {
    }

    @Schema(description = "ACTIVE or DISABLED. The last administrator cannot be disabled.")
    public record StatusRequest(long version, @Schema(allowableValues = {"ACTIVE", "DISABLED"}) String status) {
    }

    @Schema(description = "Creates the student record. It does not create the login.")
    public record StudentRequest(
            @Schema(example = "Ana Costa") String fullName,
            @Schema(example = "ana.costa@example.com") String contactEmail,
            String phone,
            @Schema(example = "America/Montevideo") String timezone) {
    }

    public record StudentPatch(long version, String fullName, String contactEmail, String phone, String timezone, Boolean active) {
    }

    @Schema(description = "INDIVIDUAL requires capacity 1. GROUP uses the given capacity.")
    public record GroupRequest(
            @Schema(example = "Morning group") String name,
            @Schema(allowableValues = {"INDIVIDUAL", "GROUP"}) String modality,
            @Schema(example = "4") int capacity,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(example = "https://meet.example.com/aula") String meetingUrl,
            String sharedNotice,
            String privateNotes) {
    }

    public record GroupPatch(long version, String name, Integer capacity, String timezone, String meetingUrl, String sharedNotice, String privateNotes, Boolean active) {
    }

    @Schema(description = "The period is half-open: validTo does not include that day. The rate stays in the history.")
    public record EnrollmentRequest(
            UUID studentId,
            @Schema(example = "2026-02-01") LocalDate validFrom,
            LocalDate validTo,
            @Schema(example = "14.50") String hourlyRate,
            @Schema(allowableValues = {"EUR", "USD", "UYU"}) String currency) {
    }

    @Schema(description = "PAUSED or ENDED does not delete classes that were already generated. Ending requires validTo.")
    public record EnrollmentPatch(
            long version,
            @Schema(allowableValues = {"ACTIVE", "PAUSED", "ENDED"}) String status,
            LocalDate validTo,
            String privateNotes) {
    }

    @Schema(description = "Closes the open rate and starts another. It does not change charges that already exist.")
    public record RateRequest(long version, LocalDate validFrom, @Schema(example = "16.00") String hourlyRate, String currency) {
    }

    @Schema(description = "Monthly fee and payment method in effect from validFrom.")
    public record BillingSettingRequest(
            @Schema(allowableValues = {"EUR", "USD", "UYU"}) String currency,
            LocalDate validFrom,
            @Schema(example = "TRANSFER") String paymentMethod,
            @Schema(example = "5.00") String monthlyFee) {
    }

    public record ScheduleRequest(
            LocalDate validFrom,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(description = "Notice hours. A notice exactly at the threshold counts as early.", example = "24") int cancellationNoticeHours,
            List<RuleBody> rules) {
    }

    @Schema(description = "weekday uses 1 = Monday through 7 = Sunday.")
    public record RuleBody(int weekday, @Schema(example = "10:00") LocalTime localStartTime, @Schema(example = "60") int durationMinutes) {
    }

    public record BlockRequest(Instant startsAt, Instant endsAt, @Schema(description = "Between 3 and 500 characters.") String reason) {
    }

    @Schema(description = "Calendar month, for example 2026-02.")
    public record PeriodRequest(@Schema(example = "2026-02") String period) {
    }

    public record GenerateRequest(@Schema(example = "2026-02") String period, @Schema(description = "Fingerprint returned by the preview.") String fingerprint) {
    }

    public record ManualSessionRequest(UUID groupId, Instant startsAt, @Schema(example = "60") int durationMinutes, List<UUID> enrollmentIds, String reason) {
    }

    public record ParticipantsRequest(List<UUID> enrollmentIds) {
    }

    public record ParticipantsConfirm(long version, String fingerprint, List<UUID> enrollmentIds) {
    }

    public record RescheduleRequest(long version, Instant startsAt, String reason) {
    }

    public record VersionReason(long version, @Schema(description = "Between 3 and 500 characters.") String reason) {
    }

    public record VersionRequest(long version) {
    }

    public record CompleteRequest(long version, List<ResultBody> results) {
    }

    @Schema(description = "attendance is ATTENDED or NO_SHOW. Every EXPECTED participant must be included.")
    public record ResultBody(UUID participationId, @Schema(allowableValues = {"ATTENDED", "NO_SHOW"}) String attendance) {
    }

    public record CorrectRequest(long version, String reason, List<CorrectionBody> corrections) {
    }

    public record CorrectionBody(UUID participationId, String attendance, Boolean grantMakeup, @Schema(allowableValues = {"REOPEN", "FORFEIT"}) String makeupEffect) {
    }

    @Schema(description = "Only the teacher sends classification: EARLY, LATE, or TEACHER. The student does not send it.")
    public record CancelParticipation(long version, String reason, @Schema(allowableValues = {"EARLY", "LATE", "TEACHER"}) String classification) {
    }

    @Schema(description = "The request does not move or cancel the class.")
    public record ChangeRequestBody(
            @Schema(allowableValues = {"RESCHEDULE", "CANCEL"}) String type,
            Instant proposedStartsAt,
            String reason) {
    }

    public record ResolveRequest(
            long version,
            @Schema(allowableValues = {"GRANT_MAKEUP", "REJECT"}) String decision,
            String effect,
            String reason) {
    }

    public record AssignRequest(long entitlementVersion, UUID sessionId, long sessionVersion) {
    }

    public record StatementQuery(UUID studentId, @Schema(example = "2026-02") String period, @Schema(allowableValues = {"EUR", "USD", "UYU"}) String currency) {
    }

    public record DraftRequest(UUID studentId, String period, String currency, @Schema(description = "Required when the statement is created after day 5.") LocalDate dueDate) {
    }

    public record DraftPatch(long version, LocalDate dueDate, List<AdjustmentBody> adjustments) {
    }

    public record AdjustmentBody(@Schema(example = "-10.00") String amount, String reason) {
    }

    public record AdjustmentRequest(long version, @Schema(example = "-10.00") String amount, String reason, UUID classChargeId) {
    }

    @Schema(description = "Without conversion, amount and currency are the payment. With conversion, originalAmount, originalCurrency, and exchangeRate are sent together.")
    public record PaymentRequest(
            UUID studentId,
            @Schema(example = "70.00") String amount,
            String currency,
            Instant paidAt,
            @Schema(example = "TRANSFER") String method,
            String externalReference,
            String originalAmount,
            String originalCurrency,
            @Schema(example = "0.02") String exchangeRate) {
    }

    public record AllocateRequest(long version, List<AllocationBody> allocations) {
    }

    public record AllocationBody(UUID statementId, @Schema(example = "70.00") String amount) {
    }

    public record ReasonRequest(String reason) {
    }
}
