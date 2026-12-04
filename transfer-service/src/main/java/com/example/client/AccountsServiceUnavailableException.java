package com.example.client;

import org.springframework.http.HttpStatus;

import com.example.exception.ApiException;

/** accounts-service is down, timed out, or answered 5xx: we answer 503. */
public class AccountsServiceUnavailableException extends ApiException {

    public AccountsServiceUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "ACCOUNTS_SERVICE_UNAVAILABLE", message);
        initCause(cause);
    }
}
