package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {

    private final AppProperties properties;

    public PasswordPolicy(AppProperties properties) {
        this.properties = properties;
    }

    public void check(String password) {
        if (password == null || password.length() < properties.getSecurity().getPasswordMinLength()) {
            throw ApiExceptions.bad("WEAK_PASSWORD", "La contraseña debe tener al menos "
                    + properties.getSecurity().getPasswordMinLength() + " caracteres.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiExceptions.bad("PASSWORD_TOO_LONG",
                    "BCrypt admite hasta 72 bytes. Acorta la contraseña; no se trunca.");
        }
    }
}
