package com.dayora.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Standard error body returned by every endpoint (E00-06).
 *
 * @param code        machine-readable error code, e.g. {@code VALIDATION_FAILED}
 * @param message     human-readable message, safe to show to the user
 * @param status      HTTP status code
 * @param path        request path
 * @param timestamp   when the error happened
 * @param fieldErrors validation errors per field (only for validation failures)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(String code, String message, int status, String path, Instant timestamp,
                       List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
