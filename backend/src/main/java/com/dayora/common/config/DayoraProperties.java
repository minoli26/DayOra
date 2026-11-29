package com.dayora.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/** Typed application settings under the {@code dayora.*} prefix. */
@ConfigurationProperties(prefix = "dayora")
public record DayoraProperties(
        @DefaultValue("Asia/Colombo") String timezone,
        @DefaultValue("http://localhost:5173") String frontendUrl,
        @DefaultValue({"http://localhost:5173", "http://localhost:3000"}) List<String> corsAllowedOrigins,
        @DefaultValue Jwt jwt,
        @DefaultValue Storage storage,
        @DefaultValue Cache cache,
        @DefaultValue Mail mail) {

    public record Jwt(
            @DefaultValue("dev-only-secret-change-me-dev-only-secret-change-me-0123456789") String secret,
            @DefaultValue("15") long accessTokenMinutes,
            @DefaultValue("14") long refreshTokenDays) {
    }

    public record Storage(
            @DefaultValue("dayora") String bucket,
            @DefaultValue("http://localhost:9000") String endpoint,
            @DefaultValue("http://localhost:9000") String publicEndpoint,
            @DefaultValue("us-east-1") String region,
            @DefaultValue("dayora") String accessKey,
            @DefaultValue("dayora-secret") String secretKey,
            @DefaultValue("true") boolean pathStyle,
            @DefaultValue("true") boolean createBucket,
            @DefaultValue("10") long presignMinutes,
            @DefaultValue("5242880") long maxFileBytes,
            @DefaultValue({"image/jpeg", "image/png", "image/webp", "application/pdf"}) List<String> allowedTypes) {
    }

    public record Cache(@DefaultValue("10") long ttlMinutes) {
    }

    public record Mail(@DefaultValue("DayOra <no-reply@dayora.local>") String from) {
    }
}
