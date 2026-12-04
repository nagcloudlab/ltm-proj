package com.example.client;

import org.springframework.http.HttpStatus;

import com.example.exception.ApiException;

/**
 * accounts-service rejected the call with a 4xx problem (404 ACCOUNT_NOT_FOUND,
 * 422 INSUFFICIENT_BALANCE, 409 CONCURRENT_UPDATE, ...). We pass its status,
 * errorCode and message straight through to our own caller.
 */
public class DownstreamApiException extends ApiException {

    public DownstreamApiException(HttpStatus status, String errorCode, String message) {
        super(status, errorCode, message);
    }
}
