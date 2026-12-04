package com.example.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.example.client.AccountInfo;
import com.example.model.Transaction;

public interface TransferService {

    Transaction transfer(String fromAccount, String toAccount, BigDecimal amount);

    Transaction getTransfer(String transactionId);

    AccountInfo getAccount(String accountNumber);

    List<AccountInfo> listAccounts();

    /** Transfer history, newest first; account is optional (null or blank = all accounts). */
    Page<Transaction> history(String account, Pageable pageable);
}
