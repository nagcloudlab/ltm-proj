package com.example.accounts.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for business errors the client can act on.
 * Each subclass fixes its HTTP status and a stable, machine-readable error code;
 * GlobalExceptionHandler turns it into a ProblemDetail response.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    protected ApiException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
