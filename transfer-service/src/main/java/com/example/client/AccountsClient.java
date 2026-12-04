package com.example.client;

import java.math.BigDecimal;
import java.util.List;

/** What transfer-service needs from accounts-service. */
public interface AccountsClient {

    AccountInfo getAccount(String accountNumber);

    List<AccountInfo> listAccounts();

    /** Debit one account and credit the other, atomically, in accounts-service. */
    void moveFunds(String fromAccount, String toAccount, BigDecimal amount);
}
