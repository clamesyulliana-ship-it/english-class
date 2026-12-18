package com.englishclass.shared.security;

import java.util.Set;
import java.util.UUID;

public record Access(
        UUID userId,
        String email,
        long securityVersion,
        long accountVersion,
        Set<String> roles,
        Set<String> permissions,
        UUID teacherId,
        UUID studentId
) {
    public boolean admin() {
        return roles.contains("ADMIN");
    }

    public boolean has(String permission) {
        return permissions.contains(permission);
    }
}
