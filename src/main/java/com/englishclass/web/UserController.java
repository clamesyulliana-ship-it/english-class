package com.englishclass.web;

import com.englishclass.identity.UserAdminService;
import com.englishclass.shared.page.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Users")
@SecurityRequirement(name = "bearer")
public class UserController {

    private final UserAdminService users;

    public UserController(UserAdminService users) {
        this.users = users;
    }

    @GetMapping("/users")
    @Operation(summary = "List accounts", description = "Page of users. page starts at 0 and size accepts 1 to 100.")
    PageResponse<Map<String, Object>> users(
            @Parameter(description = "Page, starting at 0.") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size, from 1 to 100.") @RequestParam(defaultValue = "20") int size) {
        return users.list(ApiPages.page(page), ApiPages.size(size));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "View an account")
    Map<String, Object> user(@Parameter(description = "Account identifier.") @PathVariable UUID id) {
        return users.get(id);
    }

    @GetMapping("/roles")
    @Operation(summary = "Role catalog", description = "ADMIN, TEACHER, and STUDENT, with their permissions.")
    List<Map<String, Object>> roles() {
        return users.roleCatalog();
    }

    @GetMapping("/permissions")
    @Operation(summary = "Permission catalog")
    List<Map<String, Object>> permissions() {
        return users.permissionCatalog();
    }

    @PostMapping("/users/invitations")
    @Operation(summary = "Invite an account", description = "This request sets the role. A teacher can also sign up at POST /auth/register.")
    Map<String, Object> invite(@RequestBody ApiRequests.InviteRequest request) {
        return users.invite(request.email(), request.displayName(), request.timezone(), request.role(), request.studentId());
    }

    @PostMapping("/users/{id}/resend-invitation")
    @Operation(summary = "Resend a pending invitation")
    Map<String, Object> resend(@PathVariable UUID id) {
        return users.resend(id);
    }

    @PutMapping("/users/{id}/roles")
    @Operation(summary = "Replace roles", description = "Requires version. The last administrator cannot lose the ADMIN role.")
    Map<String, Object> replaceRoles(@PathVariable UUID id, @RequestBody ApiRequests.RolesRequest request) {
        return users.replaceRoles(id, request.version(), request.roles());
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Activate or disable an account", description = "Disabling increments securityVersion and invalidates the access token.")
    Map<String, Object> status(@PathVariable UUID id, @RequestBody ApiRequests.StatusRequest request) {
        return users.updateStatus(id, request.version(), request.status());
    }
}
