package com.englishclass.web;

import com.englishclass.identity.UserAdminService;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.teaching.TeachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Alumnos")
@SecurityRequirement(name = "bearer")
public class StudentController {

    private final TeachingService teaching;
    private final UserAdminService users;

    public StudentController(TeachingService teaching, UserAdminService users) {
        this.teaching = teaching;
        this.users = users;
    }

    @GetMapping("/students")
    @Operation(summary = "Buscar alumnos", description = "sort admite fullName o createdAt. Un alumno no ve fichas ajenas.")
    PageResponse<Map<String, Object>> students(
            @Parameter(description = "Nombre o correo.") @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "fullName o createdAt.") @RequestParam(required = false) String sort) {
        return teaching.listStudents(q, ApiPages.page(page), ApiPages.size(size), sort);
    }

    @PostMapping("/students")
    @Operation(summary = "Crear la ficha de un alumno", description = "No crea el usuario. La invitación es otra operación.")
    Map<String, Object> createStudent(@RequestBody ApiRequests.StudentRequest request) {
        return teaching.createStudent(request.fullName(), request.contactEmail(), request.phone(), request.timezone());
    }

    @GetMapping("/students/{id}")
    @Operation(summary = "Ver un alumno")
    Map<String, Object> student(@PathVariable UUID id) {
        return teaching.getStudent(id);
    }

    @PatchMapping("/students/{id}")
    @Operation(summary = "Actualizar un alumno", description = "Exige version. Los campos omitidos no se cambian.")
    Map<String, Object> patchStudent(@PathVariable UUID id, @RequestBody ApiRequests.StudentPatch request) {
        return teaching.patchStudent(id, request.version(), request.fullName(), request.contactEmail(), request.phone(), request.timezone(), request.active());
    }

    @PostMapping("/students/{id}/invite")
    @Operation(summary = "Invitar al alumno al portal", description = "El rol queda fijado en STUDENT y la cuenta se vincula a esta ficha.")
    Map<String, Object> inviteStudent(@PathVariable UUID id, @RequestBody ApiRequests.InviteStudentRequest request) {
        var student = teaching.getStudent(id);
        String email = request.email() == null ? String.valueOf(student.get("contactEmail")) : request.email();
        return users.invite(email, String.valueOf(student.get("fullName")), String.valueOf(student.get("timezone")), "STUDENT", id);
    }
}
