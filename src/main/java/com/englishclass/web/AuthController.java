package com.englishclass.web;

import com.englishclass.identity.AuthService;
import com.englishclass.shared.security.CurrentUser;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Iniciar sesión", description = "El access token dura 10 minutos. El refresh viaja en la cookie HttpOnly ec_refresh.")
    @SecurityRequirements
    ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request, HttpServletRequest http) {
        var result = auth.login(request.email(), request.password());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @GetMapping("/auth/csrf")
    @Operation(summary = "Obtener el token CSRF", description = "Hace falta para refrescar la sesión y para cerrarla, porque esas dos rutas usan la cookie.")
    @SecurityRequirements
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/auth/refresh")
    @Operation(summary = "Rotar el refresh", description = "El token anterior queda invalidado. Reutilizarlo revoca toda la familia.")
    @SecurityRequirements
    ResponseEntity<Map<String, Object>> refresh(HttpServletRequest request) {
        var result = auth.refresh(cookie(request));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @PostMapping("/auth/logout")
    @Operation(summary = "Cerrar esta sesión", description = "Revoca la familia del refresh. El access token sigue válido hasta que venza, como máximo 10 minutos.")
    @SecurityRequirements
    ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(cookie(request));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, auth.refreshCookie("", 0).toString()).build();
    }

    @PostMapping("/auth/logout-all")
    @Operation(summary = "Cerrar todas las sesiones", description = "Sube securityVersion e invalida los access tokens ya emitidos.")
    @SecurityRequirement(name = "bearer")
    ResponseEntity<Void> logoutAll() {
        auth.logoutAll(currentUser.require());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/forgot-password")
    @Operation(summary = "Pedir un restablecimiento", description = "La respuesta es la misma si el correo no existe.")
    @SecurityRequirements
    Map<String, String> forgot(@RequestBody EmailRequest request) {
        auth.forgotPassword(request.email());
        return Map.of("detail", "Si la cuenta existe, enviaremos instrucciones.");
    }

    @PostMapping("/auth/reset-password")
    @Operation(summary = "Elegir una contraseña nueva con el token recibido")
    @SecurityRequirements
    ResponseEntity<Void> reset(@RequestBody ResetRequest request) {
        auth.resetPassword(request.token(), request.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/accept-invitation")
    @Operation(summary = "Aceptar una invitación", description = "El cuerpo no admite un campo role. Un campo desconocido se rechaza.")
    @SecurityRequirements
    ResponseEntity<Void> accept(@RequestBody AcceptInvitationRequest request) {
        auth.acceptInvitation(request.token(), request.password(), request.displayName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/change-password")
    @Operation(summary = "Cambiar la contraseña", description = "Invalida las sesiones abiertas.")
    @SecurityRequirement(name = "bearer")
    ResponseEntity<Void> change(@RequestBody ChangePasswordRequest request) {
        auth.changePassword(currentUser.require(), request.currentPassword(), request.newPassword(), request.version());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Ver el perfil autenticado")
    @SecurityRequirement(name = "bearer")
    Map<String, Object> me() {
        return auth.me(currentUser.require());
    }

    @PatchMapping("/me")
    @Operation(summary = "Actualizar nombre o zona horaria")
    @SecurityRequirement(name = "bearer")
    Map<String, Object> patchMe(@RequestBody PatchMeRequest request) {
        return auth.patchMe(currentUser.require(), request.displayName(), request.timezone(), request.version());
    }

    private String cookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (var cookie : request.getCookies()) {
            if ("ec_refresh".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    @Schema(description = "Credenciales. El correo se compara sin distinguir mayúsculas.")
    public record LoginRequest(
            @NotBlank @Schema(example = "profe@example.com") String email,
            @NotBlank @Schema(description = "Mínimo 12 caracteres.") String password) {
    }

    public record EmailRequest(@Schema(example = "profe@example.com") String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public record AcceptInvitationRequest(@NotBlank String token, @NotBlank String password, String displayName) {
    }

    public record ResetRequest(String token, String password) {
    }

    public record ChangePasswordRequest(long version, String currentPassword, String newPassword) {
    }

    public record PatchMeRequest(long version, String displayName, String timezone) {
    }
}
