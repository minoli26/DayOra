package com.dayora.common.security;

import java.util.Set;
import java.util.UUID;

/** Published when sessions end before their access tokens expire: logout, password change or reset, deleted account. */
public record SessionsRevoked(Set<UUID> sessionIds) {
}
