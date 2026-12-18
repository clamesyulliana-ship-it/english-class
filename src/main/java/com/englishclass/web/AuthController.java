package com.englishclass.web;

import com.englishclass.identity.AuthService;
import com.englishclass.shared.security.CurrentUser;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/auth/login")
    ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request, HttpServletRequest http) {
        var result = auth.login(request.email(), request.password());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @GetMapping("/auth/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/auth/refresh")
    ResponseEntity<Map<String, Object>> refresh(HttpServletRequest request) {
        var result = auth.refresh(cookie(request));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, auth.refreshCookie(result.refreshToken(), 60L * 60 * 24 * 7).toString())
                .body(Map.of("accessToken", result.accessToken(), "expiresIn", result.expiresIn(), "tokenType", "Bearer"));
    }

    @PostMapping("/auth/logout")
    ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(cookie(request));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, auth.refreshCookie("", 0).toString()).build();
    }

    @PostMapping("/auth/logout-all")
    ResponseEntity<Void> logoutAll() {
        auth.logoutAll(currentUser.require());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/forgot-password")
    Map<String, String> forgot(@RequestBody EmailRequest request) {
        auth.forgotPassword(request.email());
        return Map.of("detail", "Si la cuenta existe, enviaremos instrucciones.");
    }

    @PostMapping("/auth/reset-password")
    ResponseEntity<Void> reset(@RequestBody ResetRequest request) {
        auth.resetPassword(request.token(), request.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/accept-invitation")
    ResponseEntity<Void> accept(@RequestBody AcceptInvitationRequest request) {
        auth.acceptInvitation(request.token(), request.password(), request.displayName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/change-password")
    ResponseEntity<Void> change(@RequestBody ChangePasswordRequest request) {
        auth.changePassword(currentUser.require(), request.currentPassword(), request.newPassword(), request.version());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    Map<String, Object> me() {
        return auth.me(currentUser.require());
    }

    @PatchMapping("/me")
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
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record EmailRequest(String email) {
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
