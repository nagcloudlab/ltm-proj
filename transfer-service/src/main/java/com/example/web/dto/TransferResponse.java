package com.example.web.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.model.Transaction;
import com.example.model.TransferStatus;

/** Returned by POST /api/v1/transfers (201) and GET /api/v1/transfers/{id} (200). */
public record TransferResponse(
        String transactionId,
        TransferStatus status,
        String fromAccount,
        String toAccount,
        BigDecimal amount,
        Instant createdAt) {

    public static TransferResponse from(Transaction tx) {
        return new TransferResponse(tx.getTransactionId(), tx.getStatus(), tx.getFromAccount(),
                tx.getToAccount(), tx.getAmount(), tx.getCreatedAt());
    }
}
