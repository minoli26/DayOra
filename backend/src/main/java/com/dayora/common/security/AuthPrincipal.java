package com.dayora.common.security;

import java.io.Serializable;
import java.util.UUID;

/** The authenticated user stored in the security context for the duration of a request. */
public record AuthPrincipal(UUID userId, String email, String role) implements Serializable {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
