package com.ltm.repository;
import com.ltm.model.Account;

public interface AccountRepository {
    Account findByAccountNumber(String accountNumber);
    void update(Account account);
}
