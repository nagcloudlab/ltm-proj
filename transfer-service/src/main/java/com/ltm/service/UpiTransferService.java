package com.ltm.service;

import com.ltm.model.Account;

/**
 * Author: riya
 */


/*

    Design Issues
    ----------------

    -> UpiTransferService is tightly coupled with SQLAccountRepository
        => can't extend or replace SQLAccountRepository easily
    -> unit-testing becomes difficult due to tight coupling with SQLAccountRepository
        => dev & bug-fixing becomes harder

    Performance Issues
    -------------------

    -> on each transfer, a new SQLAccountRepository instance is created

        => user-experience may be impacted 
        => resource consumption may increase

    
    why these issues occur
    ----------------------

    => dependent itself managing it's own dependency (SQLAccountRepository)

    Solution to design issues:
    ---------------------------

    => Dont create the dependency (SQLAccountRepository) inside the class
       instead, get it from outside factory
    

    Solution to performance issues:
    -----------------------------

    => Don't create & Don't get from factory directly
       instead, inject the repository instance from outside (e.g., via constructor)

       i.e Inversion of Control (IoC) principle should be applied here

       how to apply IoC here:

       -> dependency injection ( DI )

            -> constructor injection ( required dependency )
            -> setter injection ( optional dependency )


    --------------------------------------

    Design Principles aka SOLID Principles
    -------------------------------------

    S -> Single Responsibility Principle 
    O -> Open for extension , Closed for modification principle
    L -> Liskov Substitution Principle
    I -> Interface Segregation Principle
    D -> Dependency Inversion Principle

    


 */


public class UpiTransferService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(UpiTransferService.class);

    private com.ltm.repository.AccountRepository accountRepository;

    public UpiTransferService(com.ltm.repository.AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
        logger.info("UpiTransferService initialized");
    }
    
    public void transfer(double amount,String fromAccountNumber, String toAccountNumber) {
        
        logger.info("Initiating transfer of " + amount + " from " + fromAccountNumber + " to " + toAccountNumber);

        //SQLAccountRepository accountRepository = new SQLAccountRepository();
        //com.ltm.repository.AccountRepository accountRepository = com.ltm.factory.AccountRepositoryFactory.getAccountRepository("SQL");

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
