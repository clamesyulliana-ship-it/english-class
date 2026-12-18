package com.englishclass.identity;

import com.englishclass.shared.idempotency.IdempotencyService;
import java.security.SecureRandom;
import java.util.Base64;

public final class TokenHasher {

    private static final SecureRandom RANDOM = new SecureRandom();

    private TokenHasher() {
    }

    public static String rawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String raw) {
        return IdempotencyService.sha256(raw);
    }
}
