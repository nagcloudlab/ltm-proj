package com.ltm.exception;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String accountNumber, double balance, double amount) {
        super("Insufficient balance in account " + accountNumber
                + ": available " + balance + ", requested " + amount);
    }
}
