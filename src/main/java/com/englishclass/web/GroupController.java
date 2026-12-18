package com.englishclass.web;

import com.englishclass.teaching.TeachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Grupos")
@SecurityRequirement(name = "bearer")
public class GroupController {

    private final TeachingService teaching;

    public GroupController(TeachingService teaching) {
        this.teaching = teaching;
    }

    @GetMapping("/groups")
    @Operation(summary = "Listar grupos")
    List<Map<String, Object>> groups() {
        return teaching.listGroups();
    }

    @PostMapping("/groups")
    @Operation(summary = "Crear un grupo", description = "INDIVIDUAL admite un alumno. GROUP comparte la sesión y cobra por participación.")
    Map<String, Object> createGroup(@RequestBody ApiRequests.GroupRequest request) {
        return teaching.createGroup(request.name(), request.modality(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes());
    }

    @GetMapping("/groups/{id}")
    @Operation(summary = "Ver un grupo")
    Map<String, Object> group(@PathVariable UUID id) {
        return teaching.getGroup(id);
    }

    @PatchMapping("/groups/{id}")
    @Operation(summary = "Actualizar un grupo", description = "Cambiar el cupo no reescribe sesiones ya creadas: cada sesión guarda su cupo.")
    Map<String, Object> patchGroup(@PathVariable UUID id, @RequestBody ApiRequests.GroupPatch request) {
        return teaching.patchGroup(id, request.version(), request.name(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes(), request.active());
    }

    @GetMapping("/groups/{id}/enrollments")
    @Operation(summary = "Listar matrículas del grupo")
    List<Map<String, Object>> enrollments(@PathVariable UUID id) {
        return teaching.listEnrollments(id);
    }

    @PostMapping("/groups/{id}/enrollments")
    @Operation(summary = "Matricular un alumno", description = "Cada alumno tiene su propia tarifa. El cupo cuenta matrículas que se solapan.")
    Map<String, Object> enroll(@PathVariable UUID id, @RequestBody ApiRequests.EnrollmentRequest request) {
        return teaching.enroll(id, request.studentId(), request.validFrom(), request.validTo(), request.hourlyRate(), request.currency());
    }

    @PatchMapping("/enrollments/{id}")
    @Operation(summary = "Pausar o cerrar una matrícula", description = "No cancela sola las clases futuras; quedan marcadas para revisión.")
    Map<String, Object> patchEnrollment(@PathVariable UUID id, @RequestBody ApiRequests.EnrollmentPatch request) {
        return teaching.patchEnrollment(id, request.version(), request.status(), request.validTo(), request.privateNotes());
    }

    @GetMapping("/enrollments/{id}/rates")
    @Operation(summary = "Ver el historial de tarifas")
    List<Map<String, Object>> rates(@PathVariable UUID id) {
        return teaching.listRates(id);
    }

    @PostMapping("/enrollments/{id}/rates")
    @Operation(summary = "Cambiar la tarifa desde una fecha", description = "Cierra la vigencia anterior. Los cargos ya emitidos conservan el importe original.")
    Map<String, Object> addRate(@PathVariable UUID id, @RequestBody ApiRequests.RateRequest request) {
        return teaching.addRate(id, request.version(), request.validFrom(), request.hourlyRate(), request.currency());
    }
}
