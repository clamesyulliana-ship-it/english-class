package com.englishclass.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> api(ApiException exception, HttpServletRequest request) {
        return problem(exception.status(), exception.code(), exception.title(), exception.getMessage(), request,
                exception.fieldErrors().isEmpty() ? null : exception.fieldErrors());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiException.FieldError> fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiException.FieldError(error.getField(), "El valor no es válido."))
                .toList();
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Solicitud inválida",
                "Revisa los campos indicados.", request, fields);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ProblemDetail> methodValidation(HandlerMethodValidationException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Solicitud inválida",
                "Revisa los parámetros indicados.", request, null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> version(ObjectOptimisticLockingFailureException exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "VERSION_CONFLICT", "Conflicto",
                "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.", request, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> integrity(DataIntegrityViolationException exception, HttpServletRequest request) {
        String message = String.valueOf(exception.getMostSpecificCause().getMessage());
        String code = "CONFLICT";
        String detail = "La operación entra en conflicto con datos existentes.";
        if (message.contains("class_sessions_teacher_no_overlap")) {
            code = "SESSION_OVERLAP";
            detail = "La profesora ya tiene una clase en ese horario.";
        } else if (message.contains("no_overlap")) {
            code = "OVERLAPPING_VALIDITY";
            detail = "Las vigencias se solapan.";
        } else if (message.contains("ux_session_source_occurrence")) {
            code = "DUPLICATE_OCCURRENCE";
            detail = "Esa ocurrencia del horario ya existe.";
        } else if (message.contains("ux_active_makeup_participation")) {
            code = "MAKEUP_ALREADY_RESERVED";
            detail = "Ese derecho de recuperación ya está en uso.";
        } else if (message.contains("class_charge_documents")) {
            code = "CHARGE_ALREADY_DOCUMENTED";
            detail = "Ese cargo ya está documentado en una liquidación o un ajuste.";
        } else if (message.contains("users_email_unique")) {
            code = "EMAIL_IN_USE";
            detail = "Ya existe una cuenta con ese correo.";
        } else if (message.contains("ux_payment_external_reference")) {
            code = "DUPLICATE_REFERENCE";
            detail = "Esa referencia externa ya fue registrada.";
        } else if (message.contains("statements_natural_unique")) {
            code = "STATEMENT_EXISTS";
            detail = "Ya existe una liquidación para ese alumno, período y moneda.";
        }
        log.info("Conflicto de integridad {}", code);
        return problem(HttpStatus.CONFLICT, code, "Conflicto", detail, request, null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> denied(AccessDeniedException exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Prohibido",
                "No tienes permiso para esta acción.", request, null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception exception, HttpServletRequest request) {
        log.error("Error no controlado", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Error interno",
                "No se pudo completar la operación.", request, null);
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String title, String detail,
                                                  HttpServletRequest request, Object fieldErrors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://english-class.local/problems/" + code));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code);
        problem.setProperty("traceId", MDC.get("correlationId"));
        if (fieldErrors != null) {
            problem.setProperty("fieldErrors", fieldErrors);
        }
        return ResponseEntity.status(status).body(problem);
    }
}
