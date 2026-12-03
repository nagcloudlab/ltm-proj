package com.ltm.service;

import com.ltm.exception.InsufficientBalanceException;
import com.ltm.model.Account;
import com.ltm.model.TransferResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Author: riya
 */


@Service("upiTransferService")
public class UpiTransferService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(UpiTransferService.class);

    private com.ltm.repository.AccountRepository accountRepository;

    // single constructor => Spring autowires it (no @Autowired needed)
    // @Qualifier picks which AccountRepository implementation to inject
    public UpiTransferService(@Qualifier("sqlAccountRepository") com.ltm.repository.AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
        logger.info("UpiTransferService initialized");
    }
    
    @Transactional // debit + credit commit together, or roll back together
    public TransferResult transfer(double amount,String fromAccountNumber, String toAccountNumber) {
        
        logger.info("Initiating transfer of " + amount + " from " + fromAccountNumber + " to " + toAccountNumber);

        //SQLAccountRepository accountRepository = new SQLAccountRepository();
        //com.ltm.repository.AccountRepository accountRepository = com.ltm.factory.AccountRepositoryFactory.getAccountRepository("SQL");

        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new IllegalArgumentException("From and To accounts must be different");
        }

        Account fromAccount = accountRepository.findByAccountNumber(fromAccountNumber);
        Account toAccount = accountRepository.findByAccountNumber(toAccountNumber);

        if (fromAccount.getBalance() < amount) {
            throw new InsufficientBalanceException(fromAccountNumber, fromAccount.getBalance(), amount);
        }

        fromAccount.setBalance(fromAccount.getBalance() - amount);
        logger.info("Debited " + amount + " from account " + fromAccountNumber);
        toAccount.setBalance(toAccount.getBalance() + amount);
        logger.info("Credited " + amount + " to account " + toAccountNumber);
        
        logger.info("Updating accounts in the repository");
        accountRepository.update(fromAccount);
        accountRepository.update(toAccount);
        
        logger.info("Transfer completed successfully");

        return TransferResult.success(amount, fromAccount, toAccount);

    }
}
