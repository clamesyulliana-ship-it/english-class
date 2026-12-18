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
@Tag(name = "Agenda")
@SecurityRequirement(name = "bearer")
public class ScheduleController {

    private final SchedulingService scheduling;

    public ScheduleController(SchedulingService scheduling) {
        this.scheduling = scheduling;
    }

    @GetMapping("/groups/{id}/schedule-versions")
    @Operation(summary = "Listar versiones de horario")
    List<Map<String, Object>> schedules(@PathVariable UUID id) {
        return scheduling.listSchedules(id);
    }

    @PostMapping("/groups/{id}/schedule-versions")
    @Operation(summary = "Publicar una versión de horario", description = "Cierra la versión abierta. No mueve las clases ya generadas.")
    Map<String, Object> createSchedule(@PathVariable UUID id, @RequestBody ApiRequests.ScheduleRequest request) {
        var rules = request.rules().stream()
                .map(rule -> new SchedulingService.RuleCommand(rule.weekday(), rule.localStartTime(), rule.durationMinutes()))
                .toList();
        return scheduling.createSchedule(id, request.validFrom(), request.timezone(), request.cancellationNoticeHours(), rules);
    }

    @GetMapping("/groups/{id}/schedule-impact")
    @Operation(summary = "Ver clases futuras afectadas por un cambio de horario")
    List<Map<String, Object>> impact(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return scheduling.scheduleImpact(id, from, to);
    }

    @GetMapping("/teacher-blocks")
    @Operation(summary = "Listar bloqueos de la profesora")
    List<Map<String, Object>> blocks() {
        return scheduling.listBlocks();
    }

    @PostMapping("/teacher-blocks")
    @Operation(summary = "Bloquear un intervalo", description = "Esos días se excluyen al generar el mes; no abortan la confirmación.")
    Map<String, Object> createBlock(@RequestBody ApiRequests.BlockRequest request) {
        return scheduling.createBlock(request.startsAt(), request.endsAt(), request.reason());
    }

    @DeleteMapping("/teacher-blocks/{id}")
    @Operation(summary = "Quitar un bloqueo futuro")
    ResponseEntity<Void> deleteBlock(@PathVariable UUID id) {
        scheduling.deleteBlock(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/groups/{id}/generation-preview")
    @Operation(summary = "Previsualizar el mes", description = "Devuelve la huella, las clases, las exclusiones y los conflictos. No escribe nada.")
    Map<String, Object> preview(@PathVariable UUID id, @RequestBody ApiRequests.PeriodRequest request) {
        return scheduling.preview(id, YearMonth.parse(request.period()));
    }

    @PostMapping("/groups/{id}/generate")
    @Operation(summary = "Confirmar el mes", description = "Exige la huella de la vista previa. Repetir la misma huella devuelve las sesiones existentes. Un conflicto aborta todo el mes.")
    Map<String, Object> generate(@PathVariable UUID id, @RequestBody ApiRequests.GenerateRequest request,
                                @Parameter(description = "Misma clave y mismo cuerpo devuelven la respuesta ya guardada.")
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.generate(id, YearMonth.parse(request.period()), request.fingerprint(), key);
    }

    @GetMapping("/sessions")
    @Operation(summary = "Agenda entre dos instantes", description = "from y to son obligatorios. El rango máximo es 366 días.")
    PageResponse<Map<String, Object>> sessions(
            @Parameter(description = "Inicio inclusive, en UTC.") @RequestParam Instant from,
            @Parameter(description = "Fin exclusive, en UTC.") @RequestParam Instant to,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) UUID studentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return scheduling.agenda(from, to, groupId, studentId, ApiPages.page(page), ApiPages.size(size));
    }

    @PostMapping("/sessions")
    @Operation(summary = "Crear una clase manual")
    Map<String, Object> createSession(@RequestBody ApiRequests.ManualSessionRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.createManual(request.groupId(), request.startsAt(), request.durationMinutes(), request.enrollmentIds(), request.reason(), key);
    }

    @GetMapping("/sessions/{id}")
    @Operation(summary = "Ver una clase", description = "La profesora ve a todos los participantes. El alumno solo ve su participación.")
    Map<String, Object> session(@PathVariable UUID id) {
        return scheduling.getSession(id);
    }

    @PostMapping("/sessions/{id}/participants/preview")
    @Operation(summary = "Previsualizar altas en una clase", description = "Calcula importe y huella. No ocupa el cupo.")
    Map<String, Object> participantPreview(@PathVariable UUID id, @RequestBody ApiRequests.ParticipantsRequest request) {
        return scheduling.participantPreview(id, request.enrollmentIds());
    }

    @PostMapping("/sessions/{id}/participants")
    @Operation(summary = "Agregar participantes", description = "Exige la huella de la vista previa y respeta el cupo congelado de la sesión.")
    Map<String, Object> addParticipants(@PathVariable UUID id, @RequestBody ApiRequests.ParticipantsConfirm request,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.addParticipants(id, request.version(), request.fingerprint(), request.enrollmentIds(), key);
    }

    @PostMapping("/sessions/{id}/reschedule")
    @Operation(summary = "Mover una clase", description = "Conserva la duración y los cargos. El mes de cobro no cambia.")
    Map<String, Object> reschedule(@PathVariable UUID id, @RequestBody ApiRequests.RescheduleRequest request) {
        return scheduling.reschedule(id, request.version(), request.startsAt(), request.reason());
    }
}
