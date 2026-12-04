package com.example.model;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One completed transfer between two accounts. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @Column(name = "transaction_id", length = 36)
    private String transactionId;

    @Column(name = "from_account", nullable = false, length = 12)
    private String fromAccount;

    @Column(name = "to_account", nullable = false, length = 12)
    private String toAccount;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransferStatus status;

    /** errorCode from accounts-service when status is FAILED, e.g. INSUFFICIENT_BALANCE. */
    @Column(name = "failure_reason", length = 40)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
