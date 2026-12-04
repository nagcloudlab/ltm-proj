package com.example;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.example.client.AccountInfo;
import com.example.client.AccountsClient;
import com.example.client.DownstreamApiException;

/**
 * Stands in for accounts-service in tests (no HTTP): accounts 123 = 1000.00 and
 * 456 = 2000.00, answering with the same error codes the real service uses.
 * Call reset() before each test.
 */
@Primary
@Component
public class FakeAccountsClient implements AccountsClient {

    private final Map<String, BigDecimal> balances = new TreeMap<>();

    public FakeAccountsClient() {
        reset();
    }

    public synchronized void reset() {
        balances.clear();
        balances.put("123", new BigDecimal("1000.00"));
        balances.put("456", new BigDecimal("2000.00"));
    }

    @Override
    public synchronized AccountInfo getAccount(String accountNumber) {
        BigDecimal balance = balances.get(accountNumber);
        if (balance == null) {
            throw notFound(accountNumber);
        }
        return new AccountInfo(accountNumber, balance);
    }

    @Override
    public synchronized List<AccountInfo> listAccounts() {
        return balances.entrySet().stream().map(e -> new AccountInfo(e.getKey(), e.getValue())).toList();
    }

    @Override
    public synchronized void moveFunds(String fromAccount, String toAccount, BigDecimal amount) {
        BigDecimal from = getAccount(fromAccount).balance();
        BigDecimal to = getAccount(toAccount).balance();
        if (from.compareTo(amount) < 0) {
            throw new DownstreamApiException(HttpStatus.UNPROCESSABLE_CONTENT, "INSUFFICIENT_BALANCE",
                    "Insufficient balance in account " + fromAccount);
        }
        balances.put(fromAccount, from.subtract(amount));
        balances.put(toAccount, to.add(amount));
    }

    private static DownstreamApiException notFound(String accountNumber) {
        return new DownstreamApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND",
                "Account " + accountNumber + " not found");
    }
}
