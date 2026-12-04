package com.example.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.model.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, String> {

    /** Transfers where the account is either the sender or the receiver. */
    Page<Transaction> findByFromAccountOrToAccount(String fromAccount, String toAccount, Pageable pageable);
}
