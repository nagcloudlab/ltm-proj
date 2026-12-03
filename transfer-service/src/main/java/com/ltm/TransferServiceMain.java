package com.ltm;

import com.ltm.factory.AccountRepositoryFactory;
import com.ltm.repository.AccountRepository;
import com.ltm.service.UpiTransferService;

public class TransferServiceMain {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(TransferServiceMain.class);

    public static void main(String[] args) {

        logger.info("Starting Transfer Service...");
        
        //---------------------------------------------
        // Init phase
        //---------------------------------------------
        logger.info("-".repeat(50));
        AccountRepository sqlAccountRepository = AccountRepositoryFactory.getAccountRepository("SQL");
        UpiTransferService transferService = new UpiTransferService(sqlAccountRepository); // DI
        logger.info("-".repeat(50));
        //---------------------------------------------
        // Use phase
        //---------------------------------------------

        transferService.transfer(1000.0, "123", "456");

        logger.info("-".repeat(25));

        transferService.transfer(500.0, "456", "123");

        //---------------------------------------------
        // Cleanup phase
        //---------------------------------------------
        logger.info("-".repeat(50));
        logger.info("Cleaning up Transfer Service...");
        logger.info("-".repeat(50));
        //---------------------------------------------

    }
}