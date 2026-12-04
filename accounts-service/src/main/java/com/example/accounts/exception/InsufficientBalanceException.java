package com.example.accounts.exception;

import org.springframework.http.HttpStatus;

public class InsufficientBalanceException extends ApiException {

    public InsufficientBalanceException(String accountNumber) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "INSUFFICIENT_BALANCE",
                "Insufficient balance in account " + accountNumber);
    }
}
