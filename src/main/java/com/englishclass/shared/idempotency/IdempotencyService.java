package com.englishclass.shared.idempotency;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.time.ClockHolder;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {

    private final EntityManager entityManager;
    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;

    public IdempotencyService(EntityManager entityManager, IdempotencyRepository repository,
                              ObjectMapper objectMapper, AppProperties properties) {
        this.entityManager = entityManager;
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public <T> T execute(UUID actorId, String route, String key, Object request, Class<T> type, Supplier<T> action) {
        if (key == null || key.isBlank() || key.length() > 200) {
            throw ApiExceptions.bad("IDEMPOTENCY_KEY_REQUIRED", "La cabecera Idempotency-Key es obligatoria.");
        }
        String hash = sha256(objectMapper.writeValueAsString(request));
        Instant now = ClockHolder.instant();
        entityManager.createNativeQuery("""
                insert into idempotency_records
                    (id, actor_id, route, idempotency_key, request_hash, response_status, response_body, created_at, expires_at)
                values (?1, ?2, ?3, ?4, ?5, null, null, ?6, ?7)
                on conflict (actor_id, route, idempotency_key) do nothing
                """)
                .setParameter(1, UUID.randomUUID())
                .setParameter(2, actorId)
                .setParameter(3, route)
                .setParameter(4, key)
                .setParameter(5, hash)
                .setParameter(6, now)
                .setParameter(7, now.plus(properties.getIdempotencyTtl()))
                .executeUpdate();
        IdempotencyRecord row = repository.lock(actorId, route, key)
                .orElseThrow(() -> ApiExceptions.conflict("IDEMPOTENCY_CONFLICT", "No se pudo reclamar la clave."));
        if (row.getResponseBody() != null) {
            if (!hash.equals(row.getRequestHash())) {
                throw ApiExceptions.conflict("IDEMPOTENCY_BODY_MISMATCH",
                        "La misma clave ya se usó con otra solicitud.");
            }
            return objectMapper.readValue(row.getResponseBody(), type);
        }
        if (!hash.equals(row.getRequestHash())) {
            throw ApiExceptions.conflict("IDEMPOTENCY_BODY_MISMATCH",
                    "La misma clave ya se usó con otra solicitud.");
        }
        T result = action.get();
        row.setResponseStatus(200);
        row.setResponseBody(objectMapper.writeValueAsString(result));
        return result;
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
