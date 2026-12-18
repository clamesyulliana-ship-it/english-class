package com.englishclass;

import com.englishclass.identity.AuthService;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.time.MutableClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@ActiveProfiles("test")
public abstract class PostgresIT {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");
    static final Path KEY_DIR;

    static {
        POSTGRES.start();
        try {
            KEY_DIR = Files.createTempDirectory("english-class-jwt");
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            var pair = generator.generateKeyPair();
            Files.writeString(KEY_DIR.resolve("private.pem"), pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
            Files.writeString(KEY_DIR.resolve("public.pem"), pem("PUBLIC KEY", pair.getPublic().getEncoded()));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.jwt.private-key-location", () -> KEY_DIR.resolve("private.pem").toString());
        registry.add("app.jwt.public-key-location", () -> KEY_DIR.resolve("public.pem").toString());
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    @Autowired AuthService auth;

    @BeforeEach
    void resetDatabase() {
        SecurityContextHolder.clearContext();
        clock.set(Instant.parse("2026-02-01T12:00:00Z"));
        jdbc.execute("""
                TRUNCATE TABLE
                    payment_allocations, payments, statement_adjustments, statement_items, class_charge_documents,
                    class_charges, monthly_statements, change_requests, session_events, session_participations,
                    makeup_entitlements, class_sessions, generation_batches, teacher_blocks, schedule_rules,
                    schedule_versions, enrollment_rates, enrollments, student_billing_settings, teaching_groups,
                    students, teachers, account_tokens, refresh_sessions, user_roles, audit_events,
                    idempotency_records, users
                RESTART IDENTITY CASCADE
                """);
    }

    protected Access loginTeacher() {
        var user = auth.bootstrapTeacher("profe@example.com", "frase-secreta-larga", "Profe Demo", "Europe/Madrid");
        Access access = auth.accessFor(user);
        as(access);
        return access;
    }

    protected void as(Access access) {
        var authentication = new UsernamePasswordAuthenticationToken(access, "n/a",
                access.permissions().stream().map(SimpleGrantedAuthority::new).toList());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private static String pem(String type, byte[] encoded) {
        String body = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
    }
}
