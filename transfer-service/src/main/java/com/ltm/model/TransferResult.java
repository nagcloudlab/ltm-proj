package com.ltm.model;

import java.time.LocalDateTime;
import java.util.UUID;

/** Outcome of a transfer, shown on the status page. */
public record TransferResult(
        String transactionId,
        LocalDateTime timestamp,
        double amount,
        String fromAccountNumber,
        double fromBalance,
        String toAccountNumber,
        double toBalance) {

    public static TransferResult success(double amount, Account from, Account to) {
        return new TransferResult(UUID.randomUUID().toString(), LocalDateTime.now(), amount,
                from.getAccountNumber(), from.getBalance(),
                to.getAccountNumber(), to.getBalance());
    }
}
