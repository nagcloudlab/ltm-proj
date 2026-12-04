package com.example.accounts.web.dto;

import java.math.BigDecimal;

import com.example.accounts.model.Account;

public record AccountResponse(String accountNumber, BigDecimal balance) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getAccountNumber(), account.getBalance());
    }
}
