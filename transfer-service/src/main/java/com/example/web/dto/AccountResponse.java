package com.example.web.dto;

import java.math.BigDecimal;

import com.example.client.AccountInfo;

/** Returned by GET /api/v1/accounts/{accountNumber}. */
public record AccountResponse(String accountNumber, BigDecimal balance) {

    public static AccountResponse from(AccountInfo account) {
        return new AccountResponse(account.accountNumber(), account.balance());
    }
}
