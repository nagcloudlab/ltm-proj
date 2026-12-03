package com.ltm.repository;

import com.ltm.exception.AccountNotFoundException;
import com.ltm.model.Account;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Author: diya
 */

@Repository("sqlAccountRepository")
public class SQLAccountRepository implements AccountRepository {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(SQLAccountRepository.class);

    private final JdbcTemplate jdbcTemplate;

    public SQLAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        logger.info("SQLAccountRepository initialized");
    }

    public Account findByAccountNumber(String accountNumber) {
        logger.info("Finding account by account number: " + accountNumber);
        String sql = "SELECT account_number, account_balance FROM accounts WHERE account_number = ?";
        try {
            return jdbcTemplate.queryForObject(sql,
                    (rs, rowNum) -> new Account(rs.getString("account_number"), rs.getDouble("account_balance")),
                    accountNumber);
        } catch (EmptyResultDataAccessException e) {
            throw new AccountNotFoundException(accountNumber);
        }
    }

    public void update(Account account) {
        logger.info("Updating account: " + account.getAccountNumber() + " with balance: " + account.getBalance());
        String sql = "UPDATE accounts SET account_balance = ? WHERE account_number = ?";
        jdbcTemplate.update(sql, account.getBalance(), account.getAccountNumber());
    }
}
