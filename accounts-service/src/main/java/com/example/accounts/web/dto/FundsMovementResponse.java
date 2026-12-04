package com.example.accounts.web.dto;

/** Balances of both accounts after the money moved. */
public record FundsMovementResponse(AccountResponse from, AccountResponse to) {
}
