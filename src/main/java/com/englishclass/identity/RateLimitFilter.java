package com.englishclass.identity;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.web.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final AppProperties properties;
    private final ProblemWriter problems;
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimitFilter(AppProperties properties, ProblemWriter problems) {
        this.properties = properties;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Integer limit = limitFor(request);
        if (limit != null && !allow(request.getRemoteAddr() + " " + request.getRequestURI(), limit)) {
            problems.write(request, response, ApiExceptions.tooMany());
            return;
        }
        filterChain.doFilter(request, response);
    }

    private Integer limitFor(HttpServletRequest request) {
        if ("GET".equals(request.getMethod()) && "/api/v1/auth/confirm-email".equals(request.getRequestURI())) {
            return properties.getSecurity().getRegisterPerMinute();
        }
        if (!"POST".equals(request.getMethod())) {
            return null;
        }
        return switch (request.getRequestURI()) {
            case "/api/v1/auth/login" -> properties.getSecurity().getLoginPerMinute();
            case "/api/v1/auth/refresh" -> properties.getSecurity().getRefreshPerMinute();
            case "/api/v1/auth/forgot-password", "/api/v1/auth/resend-confirmation" -> properties.getSecurity().getForgotPerMinute();
            case "/api/v1/auth/register", "/api/v1/auth/confirm-email" -> properties.getSecurity().getRegisterPerMinute();
            case "/api/v1/users/invitations", "/api/v1/auth/accept-invitation" -> properties.getSecurity().getInvitationPerMinute();
            default -> null;
        };
    }

    private boolean allow(String key, int limit) {
        long now = System.currentTimeMillis();
        Deque<Long> window = hits.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000) {
                window.removeFirst();
            }
            if (window.size() >= limit) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
