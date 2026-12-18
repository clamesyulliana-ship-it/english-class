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

    @Schema(description = "Invitación a una cuenta. El rol lo elige quien invita, no quien acepta.")
    public record InviteRequest(
            @Schema(example = "ana.costa@example.com") String email,
            @Schema(example = "Ana Costa") String displayName,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(allowableValues = {"ADMIN", "TEACHER", "STUDENT"}) String role,
            @Schema(description = "Obligatorio cuando el rol es STUDENT.") UUID studentId) {
    }

    @Schema(description = "Correo de la invitación. Si se omite, se usa el correo de contacto del alumno.")
    public record InviteStudentRequest(@Schema(example = "ana.costa@example.com") String email) {
    }

    @Schema(description = "Reemplaza todos los roles de la cuenta.")
    public record RolesRequest(long version, @Schema(example = "[\"TEACHER\"]") List<String> roles) {
    }

    @Schema(description = "ACTIVE o DISABLED. No se puede desactivar al último administrador.")
    public record StatusRequest(long version, @Schema(allowableValues = {"ACTIVE", "DISABLED"}) String status) {
    }

    @Schema(description = "Alta de la ficha. No crea la cuenta de acceso.")
    public record StudentRequest(
            @Schema(example = "Ana Costa") String fullName,
            @Schema(example = "ana.costa@example.com") String contactEmail,
            String phone,
            @Schema(example = "America/Montevideo") String timezone) {
    }

    public record StudentPatch(long version, String fullName, String contactEmail, String phone, String timezone, Boolean active) {
    }

    @Schema(description = "INDIVIDUAL exige capacidad 1. GROUP admite el cupo indicado.")
    public record GroupRequest(
            @Schema(example = "Grupo mañana") String name,
            @Schema(allowableValues = {"INDIVIDUAL", "GROUP"}) String modality,
            @Schema(example = "4") int capacity,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(example = "https://meet.example.com/aula") String meetingUrl,
            String sharedNotice,
            String privateNotes) {
    }

    public record GroupPatch(long version, String name, Integer capacity, String timezone, String meetingUrl, String sharedNotice, String privateNotes, Boolean active) {
    }

    @Schema(description = "La vigencia es semiabierta: validTo no incluye ese día. La tarifa queda histórica.")
    public record EnrollmentRequest(
            UUID studentId,
            @Schema(example = "2026-02-01") LocalDate validFrom,
            LocalDate validTo,
            @Schema(example = "14.50") String hourlyRate,
            @Schema(allowableValues = {"EUR", "USD", "UYU"}) String currency) {
    }

    @Schema(description = "PAUSED o ENDED no borra clases ya generadas. Cerrar exige validTo.")
    public record EnrollmentPatch(
            long version,
            @Schema(allowableValues = {"ACTIVE", "PAUSED", "ENDED"}) String status,
            LocalDate validTo,
            String privateNotes) {
    }

    @Schema(description = "Cierra la tarifa abierta y empieza otra. No cambia cargos ya creados.")
    public record RateRequest(long version, LocalDate validFrom, @Schema(example = "16.00") String hourlyRate, String currency) {
    }

    @Schema(description = "Comisión mensual y medio de pago vigentes desde validFrom.")
    public record BillingSettingRequest(
            @Schema(allowableValues = {"EUR", "USD", "UYU"}) String currency,
            LocalDate validFrom,
            @Schema(example = "TRANSFER") String paymentMethod,
            @Schema(example = "5.00") String monthlyFee) {
    }

    public record ScheduleRequest(
            LocalDate validFrom,
            @Schema(example = "America/Montevideo") String timezone,
            @Schema(description = "Horas de aviso. La igualdad cuenta como aviso temprano.", example = "24") int cancellationNoticeHours,
            List<RuleBody> rules) {
    }

    @Schema(description = "weekday usa 1 = lunes … 7 = domingo.")
    public record RuleBody(int weekday, @Schema(example = "10:00") LocalTime localStartTime, @Schema(example = "60") int durationMinutes) {
    }

    public record BlockRequest(Instant startsAt, Instant endsAt, @Schema(description = "Entre 3 y 500 caracteres.") String reason) {
    }

    @Schema(description = "Mes calendario, por ejemplo 2026-02.")
    public record PeriodRequest(@Schema(example = "2026-02") String period) {
    }

    public record GenerateRequest(@Schema(example = "2026-02") String period, @Schema(description = "Huella devuelta por la vista previa.") String fingerprint) {
    }

    public record ManualSessionRequest(UUID groupId, Instant startsAt, @Schema(example = "60") int durationMinutes, List<UUID> enrollmentIds, String reason) {
    }

    public record ParticipantsRequest(List<UUID> enrollmentIds) {
    }

    public record ParticipantsConfirm(long version, String fingerprint, List<UUID> enrollmentIds) {
    }

    public record RescheduleRequest(long version, Instant startsAt, String reason) {
    }

    public record VersionReason(long version, @Schema(description = "Entre 3 y 500 caracteres.") String reason) {
    }

    public record VersionRequest(long version) {
    }

    public record CompleteRequest(long version, List<ResultBody> results) {
    }

    @Schema(description = "attendance es ATTENDED o NO_SHOW. Hay que informar a cada participante EXPECTED.")
    public record ResultBody(UUID participationId, @Schema(allowableValues = {"ATTENDED", "NO_SHOW"}) String attendance) {
    }

    public record CorrectRequest(long version, String reason, List<CorrectionBody> corrections) {
    }

    public record CorrectionBody(UUID participationId, String attendance, Boolean grantMakeup, @Schema(allowableValues = {"REOPEN", "FORFEIT"}) String makeupEffect) {
    }

    @Schema(description = "classification solo la usa la profesora: EARLY, LATE o TEACHER. El alumno no la envía.")
    public record CancelParticipation(long version, String reason, @Schema(allowableValues = {"EARLY", "LATE", "TEACHER"}) String classification) {
    }

    @Schema(description = "El pedido no mueve ni cancela la clase.")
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

    public record DraftRequest(UUID studentId, String period, String currency, @Schema(description = "Obligatoria si el alta es posterior al día 5.") LocalDate dueDate) {
    }

    public record DraftPatch(long version, LocalDate dueDate, List<AdjustmentBody> adjustments) {
    }

    public record AdjustmentBody(@Schema(example = "-10.00") String amount, String reason) {
    }

    public record AdjustmentRequest(long version, @Schema(example = "-10.00") String amount, String reason, UUID classChargeId) {
    }

    @Schema(description = "Sin conversión, amount y currency son el pago. Con conversión, originalAmount, originalCurrency y exchangeRate van juntos.")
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
