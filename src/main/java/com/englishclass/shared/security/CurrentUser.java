package com.englishclass.shared.security;

import com.englishclass.shared.error.ApiExceptions;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {

    public Access require() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw ApiExceptions.unauthenticated();
        }
        if (authentication.getPrincipal() instanceof Access access) {
            return access;
        }
        if (authentication instanceof JwtAuthenticationToken token && token.getDetails() instanceof Access access) {
            return access;
        }
        throw ApiExceptions.unauthenticated();
    }
}
