package com.dayora.common.security;

import com.dayora.common.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/** Static access to the logged-in user. Every service call filters data by {@link #id()} (E01-08). */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static AuthPrincipal principal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Please log in");
        }
        return principal;
    }

    public static UUID id() {
        return principal().userId();
    }
}
