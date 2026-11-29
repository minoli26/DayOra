package com.dayora.auth.event;

import java.util.UUID;

/**
 * Published (synchronously, inside the registration transaction) when a new account is created. Other modules
 * listen to set up per-user data, e.g. the finance module creates the default category tree and a cash wallet.
 */
public record UserRegisteredEvent(UUID userId, String email, String name) {
}
