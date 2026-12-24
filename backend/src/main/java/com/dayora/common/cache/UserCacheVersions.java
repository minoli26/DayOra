package com.dayora.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * A version per user and cache that is part of the cache key. {@link #bump} makes everything cached for that user
 * unreachable (the old entries expire by themselves). Unlike eviction this is also safe when a slow request that
 * started before the change stores its old result afterwards: it stores it under the old version.
 */
@Component("userCacheVersions")
public class UserCacheVersions {

    static final String CACHE = "user-versions";
    private static final Logger log = LoggerFactory.getLogger(UserCacheVersions.class);

    private final CacheManager caches;

    public UserCacheVersions(CacheManager caches) {
        this.caches = caches;
    }

    public String of(String cacheName, UUID userId) {
        Cache cache = caches.getCache(CACHE);
        String fresh = UUID.randomUUID().toString();
        if (cache == null) {
            return fresh;
        }
        try {
            Cache.ValueWrapper known = cache.putIfAbsent(key(cacheName, userId), fresh);
            return known == null || known.get() == null ? fresh : known.get().toString();
        } catch (RuntimeException e) {
            log.warn("Cache version not available, reading from the database: {}", e.getMessage());
            return fresh;
        }
    }

    /** Call after the change is committed. */
    public void bump(String cacheName, UUID userId) {
        Cache cache = caches.getCache(CACHE);
        if (cache == null) {
            return;
        }
        try {
            cache.put(key(cacheName, userId), UUID.randomUUID().toString());
        } catch (RuntimeException e) {
            log.warn("Could not renew the cache version of {}: {}", cacheName, e.getMessage());
        }
    }

    private static String key(String cacheName, UUID userId) {
        return cacheName + ":" + userId;
    }
}
