package com.dayora.common.exception;

import org.springframework.http.HttpStatus;

/** Thrown when a resource does not exist <em>or does not belong to the current user</em>. */
public class NotFoundException extends ApiException {

    public NotFoundException(String resource) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", resource + " not found");
    }
}
