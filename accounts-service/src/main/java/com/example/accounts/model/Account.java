package com.example.accounts.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @Column(name = "account_number", length = 12)
    private String accountNumber;

    // Money is BigDecimal, never double: 0.1 + 0.2 != 0.3 in floating point.
    @Column(name = "account_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    // Optimistic locking: two concurrent transfers on the same account cannot
    // both win; the loser gets ObjectOptimisticLockingFailureException (-> 409).
    @Version
    private Long version;

    public void debit(BigDecimal amount) {
        this.balance = this.balance.subtract(amount);
    }

    public void credit(BigDecimal amount) {
        this.balance = this.balance.add(amount);
    }
}
