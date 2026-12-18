package com.englishclass.identity;

import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.TimeSupport;
import com.englishclass.students.StudentProfile;
import com.englishclass.students.StudentRepository;
import com.englishclass.teaching.TeachingAccess;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final CurrentUser currentUser;
    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final UserRoleRepository userRoles;
    private final RefreshSessionRepository refreshSessions;
    private final StudentRepository students;
    private final TeachingAccess teaching;
    private final AuthService auth;
    private final AuditService audit;

    public UserAdminService(CurrentUser currentUser, UserAccountRepository users, RoleRepository roles,
                            PermissionRepository permissions, UserRoleRepository userRoles,
                            RefreshSessionRepository refreshSessions, StudentRepository students,
                            TeachingAccess teaching, AuthService auth, AuditService audit) {
        this.currentUser = currentUser;
        this.users = users;
        this.roles = roles;
        this.permissions = permissions;
        this.userRoles = userRoles;
        this.refreshSessions = refreshSessions;
        this.students = students;
        this.teaching = teaching;
        this.auth = auth;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(int page, int size) {
        requireAdmin();
        List<Map<String, Object>> all = users.findAll().stream()
                .sorted(Comparator.comparing(UserAccount::getDisplayName))
                .map(this::view).toList();
        return PageResponse.of(all, page, size);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(UUID id) {
        requireAdmin();
        return view(users.findById(id).orElseThrow(ApiExceptions::notFound));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> roleCatalog() {
        requireAdmin();
        return roles.findAllByOrderByCodeAsc().stream()
                .map(role -> Map.<String, Object>of("code", role.getCode(), "description", role.getDescription()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> permissionCatalog() {
        requireAdmin();
        return permissions.findAllByOrderByCodeAsc().stream()
                .map(permission -> Map.<String, Object>of("code", permission.getCode(), "description", permission.getDescription()))
                .toList();
    }

    @Transactional
    public Map<String, Object> invite(String email, String displayName, String timezone, String role, UUID studentId) {
        Access access = currentUser.require();
        String normalized = AuthService.normalize(email);
        if (users.findByNormalizedEmail(normalized).isPresent()) {
            throw ApiExceptions.conflict("EMAIL_IN_USE", "Ya existe una cuenta con ese correo.");
        }
        if (!access.admin()) {
            teaching.requirePermission(access, "students.manage");
            if (!"STUDENT".equals(role)) {
                throw ApiExceptions.forbidden();
            }
        }
        if (!Set.of("ADMIN", "TEACHER", "STUDENT").contains(role)) {
            throw ApiExceptions.bad("INVALID_ROLE", "El rol no existe.");
        }
        TimeSupport.zone(timezone);
        UserAccount user = new UserAccount();
        user.setNormalizedEmail(normalized);
        user.setDisplayName(Texts.requiredName(displayName, 200));
        user.setTimezone(timezone);
        user.setStatus("INVITED");
        user.setSecurityVersion(0);
        users.saveAndFlush(user);
        userRoles.grant(user.getId(), roles.findByCode(role).orElseThrow().getId());
        if ("STUDENT".equals(role)) {
            if (studentId == null) {
                throw ApiExceptions.bad("STUDENT_REQUIRED", "La invitación de alumno debe vincular una ficha existente.");
            }
            StudentProfile student = teaching.requireStudent(studentId, access);
            if (student.getUserId() != null) {
                throw ApiExceptions.conflict("ALREADY_LINKED", "La ficha ya tiene una cuenta.");
            }
            if (student.getContactEmail() != null && !AuthService.normalize(student.getContactEmail()).equals(normalized)) {
                throw ApiExceptions.bad("EMAIL_MISMATCH", "El correo de la invitación debe coincidir con el de la ficha.");
            }
            student.setUserId(user.getId());
            students.save(student);
        }
        auth.sendInvitation(user, access.userId());
        audit.record(access.userId(), "USER_INVITED", "user", user.getId(), role, null);
        return view(user);
    }

    @Transactional
    public Map<String, Object> resend(UUID id) {
        Access access = currentUser.require();
        UserAccount user = users.findById(id).orElseThrow(ApiExceptions::notFound);
        if (!"INVITED".equals(user.getStatus())) {
            throw ApiExceptions.conflict("NOT_INVITED", "La cuenta ya no está pendiente de invitación.");
        }
        List<String> roleCodes = userRoles.codesForUser(id);
        if (!access.admin()) {
            teaching.requirePermission(access, "students.manage");
            if (!roleCodes.equals(List.of("STUDENT")) && !(roleCodes.size() == 1 && roleCodes.contains("STUDENT"))) {
                throw ApiExceptions.forbidden();
            }
            StudentProfile student = students.findByUserId(id).orElseThrow(ApiExceptions::notFound);
            teaching.requireStudent(student.getId(), access);
        }
        auth.sendInvitation(user, access.userId());
        return view(user);
    }

    @Transactional
    public Map<String, Object> replaceRoles(UUID id, long version, List<String> roleCodes) {
        Access access = requireAdmin();
        UserAccount user = users.lock(id).orElseThrow(ApiExceptions::notFound);
        if (user.getVersion() != version) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
        if (roleCodes == null || roleCodes.isEmpty() || !Set.of("ADMIN", "TEACHER", "STUDENT").containsAll(roleCodes)) {
            throw ApiExceptions.bad("INVALID_ROLE", "Los roles no son válidos.");
        }
        boolean wasLastAdmin = "ACTIVE".equals(user.getStatus()) && userRoles.codesForUser(id).contains("ADMIN")
                && users.countActiveAdmins() == 1;
        if (wasLastAdmin && !roleCodes.contains("ADMIN")) {
            throw ApiExceptions.conflict("LAST_ADMIN", "No se puede quitar el rol al último administrador activo.");
        }
        userRoles.deleteForUser(id);
        for (String code : roleCodes) {
            userRoles.grant(id, roles.findByCode(code).orElseThrow().getId());
        }
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        refreshSessions.revokeUser(id, com.englishclass.shared.time.ClockHolder.instant());
        audit.record(access.userId(), "ROLES_REPLACED", "user", id, String.join(",", roleCodes), null);
        return view(user);
    }

    @Transactional
    public Map<String, Object> updateStatus(UUID id, long version, String status) {
        Access access = requireAdmin();
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) {
            throw ApiExceptions.bad("INVALID_STATUS", "El estado debe ser ACTIVE o DISABLED.");
        }
        UserAccount user = users.lock(id).orElseThrow(ApiExceptions::notFound);
        if (user.getVersion() != version) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
        if ("DISABLED".equals(status) && "ACTIVE".equals(user.getStatus()) && userRoles.codesForUser(id).contains("ADMIN")
                && users.countActiveAdmins() == 1) {
            throw ApiExceptions.conflict("LAST_ADMIN", "No se puede desactivar al último administrador activo.");
        }
        user.setStatus(status);
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        refreshSessions.revokeUser(id, com.englishclass.shared.time.ClockHolder.instant());
        audit.record(access.userId(), "USER_STATUS", "user", id, status, null);
        return view(user);
    }

    private Access requireAdmin() {
        Access access = currentUser.require();
        if (!access.admin() || !access.has("users.manage")) {
            throw ApiExceptions.forbidden();
        }
        return access;
    }

    private Map<String, Object> view(UserAccount user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.getId());
        body.put("email", user.getNormalizedEmail());
        body.put("displayName", user.getDisplayName());
        body.put("timezone", user.getTimezone());
        body.put("status", user.getStatus());
        body.put("roles", userRoles.codesForUser(user.getId()));
        body.put("version", user.getVersion());
        return body;
    }
}
