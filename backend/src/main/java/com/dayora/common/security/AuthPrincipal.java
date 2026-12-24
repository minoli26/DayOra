package com.dayora.common.security;

import java.io.Serializable;
import java.util.UUID;

/**
 * The authenticated user stored in the security context for the duration of a request.
 *
 * @param sessionId the login this request belongs to; null for tokens issued before sessions had an id
 */
public record AuthPrincipal(UUID userId, String email, String role, UUID sessionId) implements Serializable {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
