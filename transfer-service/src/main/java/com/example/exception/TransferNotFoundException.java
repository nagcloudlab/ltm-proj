package com.example.exception;

import org.springframework.http.HttpStatus;

public class TransferNotFoundException extends ApiException {

    public TransferNotFoundException(String transactionId) {
        super(HttpStatus.NOT_FOUND, "TRANSFER_NOT_FOUND", "Transfer " + transactionId + " not found");
    }
}
