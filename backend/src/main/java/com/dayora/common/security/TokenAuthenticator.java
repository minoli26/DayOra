package com.dayora.common.security;

import java.util.Optional;

/**
 * Extension point used by {@link SecurityConfig}: a module that issues tokens (the auth module, E01) provides an
 * implementation that turns a bearer token into an {@link AuthPrincipal}. Keeping this as an interface lets the
 * platform security config live in {@code common} without depending on the auth module.
 */
public interface TokenAuthenticator {

    /** @return the principal if the token is valid, otherwise empty */
    Optional<AuthPrincipal> authenticate(String bearerToken);
}
