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
@Tag(name = "Usuarios")
@SecurityRequirement(name = "bearer")
public class UserController {

    private final UserAdminService users;

    public UserController(UserAdminService users) {
        this.users = users;
    }

    @GetMapping("/users")
    @Operation(summary = "Listar cuentas", description = "Página de usuarios. page empieza en 0 y size admite de 1 a 100.")
    PageResponse<Map<String, Object>> users(
            @Parameter(description = "Página, desde 0.") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página, de 1 a 100.") @RequestParam(defaultValue = "20") int size) {
        return users.list(ApiPages.page(page), ApiPages.size(size));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Ver una cuenta")
    Map<String, Object> user(@Parameter(description = "Identificador de la cuenta.") @PathVariable UUID id) {
        return users.get(id);
    }

    @GetMapping("/roles")
    @Operation(summary = "Catálogo de roles", description = "ADMIN, TEACHER y STUDENT, con sus permisos.")
    List<Map<String, Object>> roles() {
        return users.roleCatalog();
    }

    @GetMapping("/permissions")
    @Operation(summary = "Catálogo de permisos")
    List<Map<String, Object>> permissions() {
        return users.permissionCatalog();
    }

    @PostMapping("/users/invitations")
    @Operation(summary = "Invitar una cuenta", description = "El rol lo fija esta petición. Una docente también puede registrarse sola en POST /auth/register.")
    Map<String, Object> invite(@RequestBody ApiRequests.InviteRequest request) {
        return users.invite(request.email(), request.displayName(), request.timezone(), request.role(), request.studentId());
    }

    @PostMapping("/users/{id}/resend-invitation")
    @Operation(summary = "Reenviar una invitación pendiente")
    Map<String, Object> resend(@PathVariable UUID id) {
        return users.resend(id);
    }

    @PutMapping("/users/{id}/roles")
    @Operation(summary = "Reemplazar roles", description = "Exige version. El último administrador no puede quedar sin el rol ADMIN.")
    Map<String, Object> replaceRoles(@PathVariable UUID id, @RequestBody ApiRequests.RolesRequest request) {
        return users.replaceRoles(id, request.version(), request.roles());
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Activar o desactivar una cuenta", description = "Desactivar invalida el access token al subir securityVersion.")
    Map<String, Object> status(@PathVariable UUID id, @RequestBody ApiRequests.StatusRequest request) {
        return users.updateStatus(id, request.version(), request.status());
    }
}
