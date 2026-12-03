package com.ltm.service;

import com.ltm.model.Account;
import com.ltm.repository.JdbcAccountRepository;

/**
 * Author: riya
 */

public class UpiTransferService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(UpiTransferService.class);

    public UpiTransferService() {
        logger.info("UpiTransferService initialized");
    }
    
    public void transfer(double amount,String fromAccountNumber, String toAccountNumber) {
        
        logger.info("Initiating transfer of " + amount + " from " + fromAccountNumber + " to " + toAccountNumber);

        JdbcAccountRepository accountRepository = new JdbcAccountRepository();

        Account fromAccount = accountRepository.findByAccountNumber(fromAccountNumber);
        Account toAccount = accountRepository.findByAccountNumber(toAccountNumber);

        fromAccount.setBalance(fromAccount.getBalance() - amount);
        logger.info("Debited " + amount + " from account " + fromAccountNumber);
        toAccount.setBalance(toAccount.getBalance() + amount);
        logger.info("Credited " + amount + " to account " + toAccountNumber);
        
        logger.info("Updating accounts in the repository");
        accountRepository.update(fromAccount);
        accountRepository.update(toAccount);
        
        logger.info("Transfer completed successfully");

    }
}
