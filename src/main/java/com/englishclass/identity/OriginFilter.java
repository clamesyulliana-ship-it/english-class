package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.web.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class OriginFilter extends OncePerRequestFilter {

    private final AppProperties properties;
    private final ProblemWriter problems;

    public OriginFilter(AppProperties properties, ProblemWriter problems) {
        this.properties = properties;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean cookieAction = "POST".equals(request.getMethod())
                && (path.equals("/api/v1/auth/refresh") || path.equals("/api/v1/auth/logout"));
        if (cookieAction) {
            String origin = request.getHeader("Origin");
            if (origin == null || properties.getCors().getAllowedOrigins().stream().noneMatch(origin::equals)) {
                problems.write(request, response, ApiExceptions.forbidden());
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
