package com.englishclass.shared;

import com.englishclass.shared.error.ApiExceptions;

public final class Texts {

    private Texts() {
    }

    public static String reason(String value) {
        if (value == null || value.isBlank() || value.trim().length() < 3 || value.trim().length() > 500) {
            throw ApiExceptions.bad("REASON_REQUIRED", "El motivo debe tener entre 3 y 500 caracteres.");
        }
        return value.trim();
    }

    public static String requiredName(String value, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max) {
            throw ApiExceptions.bad("INVALID_NAME", "El nombre es obligatorio.");
        }
        return value.trim();
    }
}
