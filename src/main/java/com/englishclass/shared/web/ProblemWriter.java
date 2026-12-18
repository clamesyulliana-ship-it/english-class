package com.englishclass.shared.web;

import com.englishclass.shared.error.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ProblemWriter {

    private final ObjectMapper objectMapper;

    public ProblemWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, ApiException exception) throws IOException {
        response.setStatus(exception.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://english-class.local/problems/" + exception.code());
        body.put("title", exception.title());
        body.put("status", exception.status().value());
        body.put("detail", exception.getMessage());
        body.put("instance", URI.create(request.getRequestURI()).toString());
        body.put("code", exception.code());
        body.put("traceId", MDC.get("correlationId"));
        if (!exception.fieldErrors().isEmpty()) {
            body.put("fieldErrors", exception.fieldErrors());
        }
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
