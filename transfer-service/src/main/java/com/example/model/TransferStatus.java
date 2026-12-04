package com.example.model;

public enum TransferStatus {
    /** Recorded; money not moved yet. */
    PENDING,
    /** accounts-service moved the money. */
    COMPLETED,
    /** accounts-service refused; see failureReason. No money moved. */
    FAILED
}
