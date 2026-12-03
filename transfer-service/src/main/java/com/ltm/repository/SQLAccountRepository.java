package com.ltm.repository;

import com.ltm.model.Account;
import com.ltm.repository.AccountRepository;

/**
 * Author: diya
 */

public class SQLAccountRepository implements AccountRepository {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(SQLAccountRepository.class);

    public SQLAccountRepository() {
        logger.info("SQLAccountRepository initialized");
    }

    public Account findByAccountNumber(String accountNumber) {
        logger.info("Finding account by account number: " + accountNumber);
        return new Account(accountNumber, 1000.0);
    }

    public void update(Account account) {
        logger.info("Updating account: " + account.getAccountNumber() + " with balance: " + account.getBalance());
    }
}
