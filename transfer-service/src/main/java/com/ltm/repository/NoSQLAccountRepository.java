package com.ltm.repository;
import com.ltm.repository.AccountRepository;
import com.ltm.model.Account;
import org.springframework.stereotype.Repository;

/**
 * Author: diya
 */

@Repository("noSqlAccountRepository")
public class NoSQLAccountRepository implements AccountRepository {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(NoSQLAccountRepository.class);

    public NoSQLAccountRepository() {
        logger.info("NoSQLAccountRepository initialized");
    }

    public Account findByAccountNumber(String accountNumber) {
        logger.info("Finding account by account number: " + accountNumber);
        return new Account(accountNumber, 1000.0);
    }

    public void update(Account account) {
        logger.info("Updating account: " + account.getAccountNumber() + " with balance: " + account.getBalance());
    }
}
