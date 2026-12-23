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
@Tag(name = "Students")
@SecurityRequirement(name = "bearer")
public class StudentController {

    private final TeachingService teaching;
    private final UserAdminService users;

    public StudentController(TeachingService teaching, UserAdminService users) {
        this.teaching = teaching;
        this.users = users;
    }

    @GetMapping("/students")
    @Operation(summary = "Search students", description = "sort accepts fullName or createdAt. A student cannot see other student records.")
    PageResponse<Map<String, Object>> students(
            @Parameter(description = "Name or email.") @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "fullName or createdAt.") @RequestParam(required = false) String sort) {
        return teaching.listStudents(q, ApiPages.page(page), ApiPages.size(size), sort);
    }

    @PostMapping("/students")
    @Operation(summary = "Create a student record", description = "Does not create the login. The invitation is a separate operation.")
    Map<String, Object> createStudent(@RequestBody ApiRequests.StudentRequest request) {
        return teaching.createStudent(request.fullName(), request.contactEmail(), request.phone(), request.timezone());
    }

    @GetMapping("/students/{id}")
    @Operation(summary = "View a student")
    Map<String, Object> student(@PathVariable UUID id) {
        return teaching.getStudent(id);
    }

    @PatchMapping("/students/{id}")
    @Operation(summary = "Update a student", description = "Requires version. Omitted fields are left unchanged.")
    Map<String, Object> patchStudent(@PathVariable UUID id, @RequestBody ApiRequests.StudentPatch request) {
        return teaching.patchStudent(id, request.version(), request.fullName(), request.contactEmail(), request.phone(), request.timezone(), request.active());
    }

    @PostMapping("/students/{id}/invite")
    @Operation(summary = "Invite the student to the portal", description = "The role is fixed as STUDENT and the account is linked to this record.")
    Map<String, Object> inviteStudent(@PathVariable UUID id, @RequestBody ApiRequests.InviteStudentRequest request) {
        var student = teaching.getStudent(id);
        String email = request.email() == null ? String.valueOf(student.get("contactEmail")) : request.email();
        return users.invite(email, String.valueOf(student.get("fullName")), String.valueOf(student.get("timezone")), "STUDENT", id);
    }
}
