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
@Tag(name = "Asistencia")
@SecurityRequirement(name = "bearer")
public class AttendanceController {

    private final AttendanceService attendance;

    public AttendanceController(AttendanceService attendance) {
        this.attendance = attendance;
    }

    @PostMapping("/sessions/{id}/cancel")
    @Operation(summary = "Cancelar la clase para todos", description = "Cada participante recibe su propio resultado. Una cancelación tardía previa queda en revisión y no se convierte sola.")
    Map<String, Object> cancelSession(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return attendance.cancelSession(id, request.version(), request.reason());
    }

    @PostMapping("/sessions/{id}/complete")
    @Operation(summary = "Cerrar la asistencia", description = "Solo después de endsAt. Cada EXPECTED pasa a ATTENDED o NO_SHOW.")
    Map<String, Object> complete(@PathVariable UUID id, @RequestBody ApiRequests.CompleteRequest request) {
        return attendance.complete(id, request.version(), request.results().stream()
                .map(result -> new AttendanceService.ResultCommand(result.participationId(), result.attendance())).toList());
    }

    @PostMapping("/sessions/{id}/correct-attendance")
    @Operation(summary = "Corregir una asistencia ya cerrada")
    Map<String, Object> correct(@PathVariable UUID id, @RequestBody ApiRequests.CorrectRequest request) {
        return attendance.correct(id, request.version(), request.reason(), request.corrections().stream()
                .map(item -> new AttendanceService.CorrectionCommand(item.participationId(), item.attendance(), item.grantMakeup(), item.makeupEffect())).toList());
    }

    @PostMapping("/participations/{id}/cancel")
    @Operation(summary = "Cancelar a un alumno", description = "No cancela a sus compañeros. Aviso temprano, incluida la igualdad del umbral, conserva el pago y abre recuperación. Un aviso tardío conserva el pago y no la abre. Repetir la cancelación no duplica el derecho.")
    Map<String, Object> cancelParticipation(@PathVariable UUID id, @RequestBody ApiRequests.CancelParticipation request) {
        return attendance.cancelParticipation(id, request.version(), request.reason(), request.classification());
    }

    @GetMapping("/participations/{id}/change-requests")
    @Operation(summary = "Ver pedidos de cambio de una participación")
    List<Map<String, Object>> requests(@PathVariable UUID id) {
        return attendance.listRequests(id);
    }

    @PostMapping("/participations/{id}/change-requests")
    @Operation(summary = "Pedir un cambio", description = "Queda pendiente. No mueve ni cancela la clase.")
    Map<String, Object> requestChange(@PathVariable UUID id, @RequestBody ApiRequests.ChangeRequestBody request) {
        return attendance.requestChange(id, request.type(), request.proposedStartsAt(), request.reason());
    }

    @PostMapping("/change-requests/{id}/resolve")
    @Operation(summary = "Resolver un pedido", description = "GRANT_MAKEUP solo si la participación ya está cancelada y no tiene otro derecho.")
    Map<String, Object> resolve(@PathVariable UUID id, @RequestBody ApiRequests.ResolveRequest request) {
        return attendance.resolve(id, request.version(), request.decision(), request.effect(), request.reason());
    }

    @GetMapping("/makeup-entitlements")
    @Operation(summary = "Listar recuperaciones", description = "Un derecho no se puede consumir dos veces. El saldo de dinero no es una recuperación.")
    List<Map<String, Object>> makeups(
            @Parameter(description = "Si se omite, un alumno ve solo las suyas.") @RequestParam(required = false) UUID studentId,
            @Parameter(description = "OPEN, RESERVED, FULFILLED o FORFEITED.") @RequestParam(required = false) String status) {
        return attendance.listMakeups(studentId, status);
    }

    @PostMapping("/makeup-entitlements/{id}/assign")
    @Operation(summary = "Asignar una recuperación", description = "La clase destino es de la misma profesora y de la misma duración. No crea otro cargo.")
    Map<String, Object> assign(@PathVariable UUID id, @RequestBody ApiRequests.AssignRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return attendance.assign(id, request.entitlementVersion(), request.sessionId(), request.sessionVersion(), key);
    }

    @PostMapping("/makeup-entitlements/{id}/release")
    @Operation(summary = "Liberar una recuperación reservada", description = "El mismo derecho vuelve a OPEN.")
    Map<String, Object> release(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return attendance.release(id, request.version(), request.reason());
    }
}
