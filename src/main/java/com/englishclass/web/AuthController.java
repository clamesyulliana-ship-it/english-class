package com.englishclass.web;

import com.englishclass.identity.AuthService;
import com.englishclass.shared.error.ApiException;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/auth/register")
    @Operation(summary = "Register a teacher", description = "Public signup. Creates the teacher profile and does not accept a role. The account stays pending until the email is confirmed.")
    @SecurityRequirements
    ResponseEntity<Map<String, String>> register(@RequestBody RegisterRequest request) {
        auth.register(request.email(), request.password(), request.displayName(), request.timezone());
        return ResponseEntity.accepted().body(Map.of("detail", "Te enviamos un correo para confirmar la cuenta."));
    }

    @GetMapping(value = "/auth/confirm-email", produces = MediaType.TEXT_HTML_VALUE)
    @Operation(summary = "Confirm the email from the link", description = "The email link opens this page and activates the account.")
    @SecurityRequirements
    ResponseEntity<String> confirmPage(@RequestParam(name = "token", required = false) String token) {
        try {
            auth.confirmEmail(token);
            return ResponseEntity.ok(confirmationPage("Correo confirmado", "Ya podés iniciar sesión."));
        } catch (ApiException exception) {
            return ResponseEntity.status(exception.status()).body(confirmationPage("El enlace no sirve", "Pedí otro correo de confirmación."));
        }
    }

    @PostMapping("/auth/confirm-email")
    @Operation(summary = "Confirm the email with the token")
    @SecurityRequirements
    ResponseEntity<Void> confirm(@RequestBody TokenRequest request) {
        auth.confirmEmail(request.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/resend-confirmation")
    @Operation(summary = "Resend the confirmation", description = "The response is the same when the email has no pending account.")
    @SecurityRequirements
    ResponseEntity<Map<String, String>> resend(@RequestBody EmailRequest request) {
        auth.resendConfirmation(request.email());
        return ResponseEntity.accepted().body(Map.of("detail", "Si la cuenta está pendiente, enviaremos otro correo."));
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Log in", description = "The access token lasts 10 minutes. The refresh token is sent in the HttpOnly cookie ec_refresh.")
    @SecurityRequirements
    ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request, HttpServletRequest http) {
        var result = auth.login(request.email(), request.password());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @GetMapping("/auth/csrf")
    @Operation(summary = "Get the CSRF token", description = "Required to refresh or close the session, because those two routes use the cookie.")
    @SecurityRequirements
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/auth/refresh")
    @Operation(summary = "Rotate the refresh token", description = "The previous token is invalidated. Reusing it revokes the whole family.")
    @SecurityRequirements
    ResponseEntity<Map<String, Object>> refresh(HttpServletRequest request) {
        var result = auth.refresh(cookie(request));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @PostMapping("/auth/logout")
    @Operation(summary = "Log out of this session", description = "Revokes the refresh family. The access token stays valid until it expires, at most 10 minutes.")
    @SecurityRequirements
    ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(cookie(request));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, auth.refreshCookie("", 0).toString()).build();
    }

    @PostMapping("/auth/logout-all")
    @Operation(summary = "Log out of every session", description = "Increments securityVersion and invalidates access tokens that were already issued.")
    @SecurityRequirement(name = "bearer")
    ResponseEntity<Void> logoutAll() {
        auth.logoutAll(currentUser.require());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/forgot-password")
    @Operation(summary = "Request a password reset", description = "The response is the same when the email does not exist.")
    @SecurityRequirements
    Map<String, String> forgot(@RequestBody EmailRequest request) {
        auth.forgotPassword(request.email());
        return Map.of("detail", "Si la cuenta existe, enviaremos instrucciones.");
    }

    @PostMapping("/auth/reset-password")
    @Operation(summary = "Set a new password with the received token")
    @SecurityRequirements
    ResponseEntity<Void> reset(@RequestBody ResetRequest request) {
        auth.resetPassword(request.token(), request.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/accept-invitation")
    @Operation(summary = "Accept an invitation", description = "The body does not accept a role field. An unknown field is rejected.")
    @SecurityRequirements
    ResponseEntity<Void> accept(@RequestBody AcceptInvitationRequest request) {
        auth.acceptInvitation(request.token(), request.password(), request.displayName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/change-password")
    @Operation(summary = "Change the password", description = "Invalidates open sessions.")
    @SecurityRequirement(name = "bearer")
    ResponseEntity<Void> change(@RequestBody ChangePasswordRequest request) {
        auth.changePassword(currentUser.require(), request.currentPassword(), request.newPassword(), request.version());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "View the authenticated profile")
    @SecurityRequirement(name = "bearer")
    Map<String, Object> me() {
        return auth.me(currentUser.require());
    }

    @PatchMapping("/me")
    @Operation(summary = "Update the name or time zone")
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

    private static String confirmationPage(String title, String detail) {
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="utf-8"><title>%s</title></head>
                <body style="font-family: sans-serif; margin: 4rem auto; max-width: 32rem;">
                <h1>%s</h1>
                <p>%s</p>
                </body>
                </html>
                """.formatted(title, title, detail);
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    @Schema(description = "Teacher signup. Time zone is optional and defaults to America/Montevideo. A role field is rejected.")
    public record RegisterRequest(
            @NotBlank @Schema(example = "ana.costa@example.com") String email,
            @NotBlank @Schema(description = "At least 12 characters.") String password,
            @NotBlank @Schema(example = "Ana Costa") String displayName,
            @Schema(example = "America/Montevideo") String timezone) {
    }

    public record TokenRequest(@NotBlank String token) {
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    @Schema(description = "Credentials. The email is compared without regard to case.")
    public record LoginRequest(
            @NotBlank @Schema(example = "profe@example.com") String email,
            @NotBlank @Schema(description = "At least 12 characters.") String password) {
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
