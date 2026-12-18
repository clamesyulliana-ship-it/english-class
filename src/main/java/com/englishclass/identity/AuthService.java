package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.mail.AccountMailer;
import com.englishclass.shared.mail.LocalMailbox;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.time.ClockHolder;
import com.englishclass.shared.time.TimeSupport;
import com.englishclass.students.StudentProfile;
import com.englishclass.students.StudentRepository;
import com.englishclass.teaching.TeacherProfile;
import com.englishclass.teaching.TeacherRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final UserRoleRepository userRoles;
    private final RefreshSessionRepository refreshSessions;
    private final AccountTokenRepository accountTokens;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final JwtEncoder jwtEncoder;
    private final AppProperties properties;
    private final LocalMailbox mailbox;
    private final AccountMailer mailer;
    private final AuditService audit;

    public AuthService(UserAccountRepository users, RoleRepository roles, PermissionRepository permissions,
                       UserRoleRepository userRoles, RefreshSessionRepository refreshSessions,
                       AccountTokenRepository accountTokens, TeacherRepository teachers, StudentRepository students,
                       PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy, JwtEncoder jwtEncoder,
                       AppProperties properties, LocalMailbox mailbox, AccountMailer mailer, AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.permissions = permissions;
        this.userRoles = userRoles;
        this.refreshSessions = refreshSessions;
        this.accountTokens = accountTokens;
        this.teachers = teachers;
        this.students = students;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.mailbox = mailbox;
        this.mailer = mailer;
        this.audit = audit;
    }

    @Transactional
    public LoginResult login(String email, String password) {
        UserAccount user = users.findByNormalizedEmail(normalize(email)).orElse(null);
        if (user == null || user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiExceptions.unauthenticated();
        }
        if ("UNCONFIRMED".equals(user.getStatus())) {
            throw ApiExceptions.forbidden("EMAIL_NOT_CONFIRMED", "Confirmá el correo antes de iniciar sesión.");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw ApiExceptions.unauthenticated();
        }
        return issue(user, UUID.randomUUID());
    }

    @Transactional
    public LoginResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiExceptions.unauthenticated();
        }
        RefreshSession current = refreshSessions.lockByHash(TokenHasher.hash(rawToken)).orElse(null);
        Instant now = ClockHolder.instant();
        if (current == null) {
            throw ApiExceptions.unauthenticated();
        }
        if (current.getRevokedAt() != null || current.getConsumedAt() != null || !current.getExpiresAt().isAfter(now)) {
            refreshSessions.revokeFamily(current.getFamilyId(), now);
            throw ApiExceptions.unauthenticated();
        }
        UserAccount user = users.findById(current.getUserId()).orElseThrow(ApiExceptions::unauthenticated);
        if (!"ACTIVE".equals(user.getStatus())) {
            refreshSessions.revokeFamily(current.getFamilyId(), now);
            throw ApiExceptions.unauthenticated();
        }
        current.setConsumedAt(now);
        LoginResult result = issue(user, current.getFamilyId());
        current.setReplacementId(result.refreshId());
        return result;
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        RefreshSession current = refreshSessions.lockByHash(TokenHasher.hash(rawToken)).orElse(null);
        if (current != null && current.getRevokedAt() == null) {
            refreshSessions.revokeFamily(current.getFamilyId(), ClockHolder.instant());
        }
    }

    @Transactional
    public void logoutAll(Access access) {
        Instant now = ClockHolder.instant();
        refreshSessions.revokeUser(access.userId(), now);
        UserAccount user = users.lock(access.userId()).orElseThrow(ApiExceptions::notFound);
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        audit.record(access.userId(), "LOGOUT_ALL", "user", user.getId(), null, null);
    }

    @Transactional
    public void register(String email, String password, String displayName, String timezone) {
        mailer.requireOutbound();
        String normalized = normalize(email);
        passwordPolicy.check(password);
        String name = Texts.requiredName(displayName, 200);
        String zone = timezone == null || timezone.isBlank() ? "America/Montevideo" : timezone;
        TimeSupport.zone(zone);
        UserAccount existing = users.findByNormalizedEmail(normalized).orElse(null);
        if (existing != null) {
            if ("UNCONFIRMED".equals(existing.getStatus())) {
                issueAccountToken(existing, "EMAIL_CONFIRMATION", properties.getSecurity().getConfirmationTtl(), null);
                return;
            }
            throw ApiExceptions.conflict("EMAIL_IN_USE", "Ya existe una cuenta con ese correo.");
        }
        TeacherProfile teacher = teachers.findFirstByOrderByCreatedAtAsc()
                .orElseThrow(() -> ApiExceptions.conflict("NO_TEACHER", "Todavía no hay una profesora para asociar el alta."));
        UserAccount user = new UserAccount();
        user.setNormalizedEmail(normalized);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(name);
        user.setTimezone(zone);
        user.setStatus("UNCONFIRMED");
        user.setSecurityVersion(0);
        users.saveAndFlush(user);
        grant(user.getId(), "STUDENT");
        StudentProfile student = new StudentProfile();
        student.setUserId(user.getId());
        student.setCreatedByTeacherId(teacher.getId());
        student.setFullName(name);
        student.setContactEmail(normalized);
        student.setTimezone(zone);
        student.setActive(true);
        students.save(student);
        issueAccountToken(user, "EMAIL_CONFIRMATION", properties.getSecurity().getConfirmationTtl(), null);
        audit.record(user.getId(), "USER_REGISTERED", "user", user.getId(), null, null);
    }

    @Transactional
    public void confirmEmail(String rawToken) {
        AccountToken token = consumeToken(rawToken, "EMAIL_CONFIRMATION");
        UserAccount user = users.lock(token.getUserId())
                .orElseThrow(() -> ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció."));
        if (!"UNCONFIRMED".equals(user.getStatus())) {
            throw ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció.");
        }
        user.setStatus("ACTIVE");
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        audit.record(user.getId(), "EMAIL_CONFIRMED", "user", user.getId(), null, null);
    }

    @Transactional
    public void resendConfirmation(String email) {
        UserAccount user = users.findByNormalizedEmail(normalize(email)).orElse(null);
        if (user == null || !"UNCONFIRMED".equals(user.getStatus())) {
            return;
        }
        mailer.requireOutbound();
        issueAccountToken(user, "EMAIL_CONFIRMATION", properties.getSecurity().getConfirmationTtl(), null);
    }

    @Transactional
    public void forgotPassword(String email) {
        UserAccount user = users.findByNormalizedEmail(normalize(email)).orElse(null);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            return;
        }
        issueAccountToken(user, "PASSWORD_RESET", properties.getSecurity().getResetTtl(), null);
    }

    @Transactional
    public void resetPassword(String rawToken, String password) {
        AccountToken token = consumeToken(rawToken, "PASSWORD_RESET");
        passwordPolicy.check(password);
        UserAccount user = users.lock(token.getUserId()).orElseThrow(() -> ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció."));
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        refreshSessions.revokeUser(user.getId(), ClockHolder.instant());
        audit.record(user.getId(), "PASSWORD_RESET", "user", user.getId(), null, null);
    }

    @Transactional
    public void acceptInvitation(String rawToken, String password, String displayName) {
        AccountToken token = consumeToken(rawToken, "INVITATION");
        passwordPolicy.check(password);
        UserAccount user = users.lock(token.getUserId()).orElseThrow(() -> ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció."));
        if (!"INVITED".equals(user.getStatus())) {
            throw ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció.");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus("ACTIVE");
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        if (displayName != null && !displayName.isBlank()) {
            user.setDisplayName(displayName.trim());
        }
        audit.record(user.getId(), "INVITATION_ACCEPTED", "user", user.getId(), null, null);
    }

    @Transactional
    public void changePassword(Access access, String currentPassword, String newPassword, long version) {
        UserAccount user = users.lock(access.userId()).orElseThrow(ApiExceptions::notFound);
        if (user.getVersion() != version) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiExceptions.bad("INVALID_PASSWORD", "La contraseña actual no coincide.");
        }
        passwordPolicy.check(newPassword);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setSecurityVersion(user.getSecurityVersion() + 1);
        refreshSessions.revokeUser(user.getId(), ClockHolder.instant());
        audit.record(user.getId(), "PASSWORD_CHANGED", "user", user.getId(), null, null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> me(Access access) {
        UserAccount user = users.findById(access.userId()).orElseThrow(ApiExceptions::notFound);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.getId());
        body.put("email", user.getNormalizedEmail());
        body.put("displayName", user.getDisplayName());
        body.put("timezone", user.getTimezone());
        body.put("status", user.getStatus());
        body.put("version", user.getVersion());
        body.put("roles", access.roles());
        body.put("permissions", access.permissions());
        body.put("teacherId", access.teacherId());
        body.put("studentId", access.studentId());
        return body;
    }

    @Transactional
    public Map<String, Object> patchMe(Access access, String displayName, String timezone, long version) {
        UserAccount user = users.lock(access.userId()).orElseThrow(ApiExceptions::notFound);
        if (user.getVersion() != version) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
        if (displayName != null && !displayName.isBlank()) {
            user.setDisplayName(displayName.trim());
        }
        if (timezone != null && !timezone.isBlank()) {
            TimeSupport.zone(timezone);
            user.setTimezone(timezone);
        }
        teachers.findByUserId(user.getId()).ifPresent(teacher -> {
            if (displayName != null && !displayName.isBlank()) {
                teacher.setDisplayName(displayName.trim());
            }
            if (timezone != null && !timezone.isBlank()) {
                teacher.setTimezone(timezone);
            }
        });
        return me(reload(user.getId()));
    }

    @Transactional
    public UserAccount bootstrapTeacher(String email, String password, String displayName, String timezone) {
        if (users.countActiveAdmins() > 0) {
            return users.findByNormalizedEmail(normalize(email)).orElseThrow();
        }
        passwordPolicy.check(password);
        TimeSupport.zone(timezone);
        UserAccount user = new UserAccount();
        user.setNormalizedEmail(normalize(email));
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName.trim());
        user.setTimezone(timezone);
        user.setStatus("ACTIVE");
        user.setSecurityVersion(0);
        users.save(user);
        grant(user.getId(), "ADMIN");
        grant(user.getId(), "TEACHER");
        TeacherProfile teacher = new TeacherProfile();
        teacher.setUserId(user.getId());
        teacher.setDisplayName(displayName.trim());
        teacher.setTimezone(timezone);
        teacher.setActive(true);
        teachers.save(teacher);
        audit.record(user.getId(), "BOOTSTRAP", "user", user.getId(), null, "Administrador inicial");
        return user;
    }

    public Access accessFor(UserAccount user) {
        return new Access(user.getId(), user.getNormalizedEmail(), user.getSecurityVersion(), user.getVersion(),
                set(userRoles.codesForUser(user.getId())), set(permissions.codesForUser(user.getId())),
                teachers.findByUserId(user.getId()).map(TeacherProfile::getId).orElse(null),
                students.findByUserId(user.getId()).map(StudentProfile::getId).orElse(null));
    }

    public ResponseCookie refreshCookie(String raw, long maxAgeSeconds) {
        return ResponseCookie.from(properties.getCookie().getName(), raw == null ? "" : raw)
                .httpOnly(true)
                .secure(properties.getCookie().isSecure())
                .sameSite(properties.getCookie().getSameSite())
                .path(properties.getCookie().getPath())
                .maxAge(maxAgeSeconds)
                .build();
    }

    public HttpHeaders cookieHeader(ResponseCookie cookie) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, cookie.toString());
        return headers;
    }

    private LoginResult issue(UserAccount user, UUID familyId) {
        Instant now = ClockHolder.instant();
        String rawRefresh = TokenHasher.rawToken();
        RefreshSession session = new RefreshSession();
        session.setId(UUID.randomUUID());
        session.setUserId(user.getId());
        session.setFamilyId(familyId);
        session.setTokenHash(TokenHasher.hash(rawRefresh));
        session.setExpiresAt(now.plus(properties.getJwt().getRefreshTtl()));
        session.setCreatedAt(now);
        refreshSessions.save(session);
        String access = accessToken(user, now);
        return new LoginResult(access, properties.getJwt().getAccessTtl().toSeconds(), rawRefresh, session.getId());
    }

    private String accessToken(UserAccount user, Instant now) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.getJwt().getIssuer())
                .audience(List.of(properties.getJwt().getAudience()))
                .subject(user.getId().toString())
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plus(properties.getJwt().getAccessTtl()))
                .id(UUID.randomUUID().toString())
                .claim("securityVersion", user.getSecurityVersion())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(properties.getJwt().getKeyId()).build();
        Jwt jwt = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
        return jwt.getTokenValue();
    }

    private void issueAccountToken(UserAccount user, String purpose, java.time.Duration ttl, UUID createdBy) {
        Instant now = ClockHolder.instant();
        accountTokens.invalidateUnused(user.getId(), purpose, now);
        String raw = TokenHasher.rawToken();
        AccountToken token = new AccountToken();
        token.setId(UUID.randomUUID());
        token.setUserId(user.getId());
        token.setPurpose(purpose);
        token.setTokenHash(TokenHasher.hash(raw));
        token.setExpiresAt(now.plus(ttl));
        token.setCreatedBy(createdBy);
        token.setCreatedAt(now);
        accountTokens.save(token);
        mailbox.store(user.getId(), user.getNormalizedEmail(), purpose, raw, now);
        mailer.deliver(user, purpose, raw);
    }

    public void sendInvitation(UserAccount user, UUID createdBy) {
        issueAccountToken(user, "INVITATION", properties.getSecurity().getInvitationTtl(), createdBy);
    }

    private AccountToken consumeToken(String raw, String purpose) {
        if (raw == null || raw.isBlank()) {
            throw ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció.");
        }
        AccountToken token = accountTokens.lockByHash(TokenHasher.hash(raw)).orElse(null);
        Instant now = ClockHolder.instant();
        if (token == null || token.getUsedAt() != null || !purpose.equals(token.getPurpose()) || !token.getExpiresAt().isAfter(now)) {
            throw ApiExceptions.bad("INVALID_TOKEN", "El token no es válido o venció.");
        }
        token.setUsedAt(now);
        return token;
    }

    private void grant(UUID userId, String role) {
        RoleEntity entity = roles.findByCode(role).orElseThrow(() -> ApiExceptions.conflict("ROLE_MISSING", "Falta el catálogo de roles."));
        userRoles.grant(userId, entity.getId());
    }

    private Access reload(UUID userId) {
        return accessFor(users.findById(userId).orElseThrow());
    }

    public static String normalize(String email) {
        if (email == null || !email.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw ApiExceptions.bad("INVALID_EMAIL", "El correo no es válido.");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static java.util.Set<String> set(List<String> values) {
        return java.util.Set.copyOf(values);
    }

    public record LoginResult(String accessToken, long expiresIn, String refreshToken, UUID refreshId) {
    }
}
