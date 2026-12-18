package com.englishclass.shared.error;

import org.springframework.http.HttpStatus;

public final class ApiExceptions {

    private ApiExceptions() {
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "No encontrado",
                "El recurso no existe o no está disponible.");
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Prohibido",
                "No tienes permiso para esta acción.");
    }

    public static ApiException forbidden(String code, String detail) {
        return new ApiException(HttpStatus.FORBIDDEN, code, "Prohibido", detail);
    }

    public static ApiException unauthenticated() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "No autenticado",
                "Debes iniciar sesión.");
    }

    public static ApiException bad(String code, String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, "Solicitud inválida", detail);
    }

    public static ApiException conflict(String code, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, "Conflicto", detail);
    }

    public static ApiException unavailable(String code, String detail) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code, "Servicio no disponible", detail);
    }

    public static ApiException tooMany() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Demasiadas solicitudes",
                "Espera un momento antes de volver a intentarlo.");
    }
}
