package com.uc.systemcheckin.api;

import org.springframework.http.HttpStatus;

/** Thrown by the REST controllers; turned into a JSON error by {@link ApiExceptionHandler}. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
