package com.example.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import com.example.client.AccountInfo;
import com.example.client.AccountsClient;
import com.example.config.RbiLimits;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.exception.ApiException;
import com.example.exception.InvalidTransferException;
import com.example.exception.TransferNotFoundException;
import com.example.metrics.TransferMetrics;
import com.example.model.Transaction;
import com.example.model.TransferStatus;
import com.example.repository.TransactionRepository;

import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpiTransferService implements TransferService {

    private final AccountsClient accountsClient;
    private final TransactionRepository transactionRepository;
    private final RbiLimits rbiLimits;
    private final TransferMetrics metrics;

    // @Value("${foo}")
    // private String foo;

    /**
     * Not @Transactional on purpose: it calls another service over HTTP, and a DB
     * transaction must not stay open while waiting on the network. Instead the
     * transfer is recorded PENDING first, then marked COMPLETED or FAILED.
     */
    @Override
    public Transaction transfer(String fromAccount, String toAccount, BigDecimal requestedAmount) {
        Timer.Sample sample = metrics.start();
        try {
            Transaction tx = doTransfer(fromAccount, toAccount, requestedAmount);
            metrics.success(sample, tx.getAmount());
            return tx;
        } catch (ApiException ex) {
            metrics.failure(sample, ex.getErrorCode());
            throw ex;
        } catch (RuntimeException ex) {
            metrics.failure(sample, "UNEXPECTED");
            throw ex;
        }
    }

    private Transaction doTransfer(String fromAccount, String toAccount, BigDecimal requestedAmount) {
        BigDecimal amount = toMoney(requestedAmount);
        log.info("Transfer requested: amount={} from={} to={}", amount, fromAccount, toAccount);

        // RBI UPI limits and fee apply only when rbi.upi.limits.enabled=true.
        if (rbiLimits.isEnabled()) {
            // if amount not b/w min and max limits , deny the transfer
            if (amount.compareTo(BigDecimal.valueOf(rbiLimits.getMinimum())) < 0) {
                throw new InvalidTransferException("amount cannot be less than " + rbiLimits.getMinimum());
            }

            if (amount.compareTo(BigDecimal.valueOf(rbiLimits.getMaximum())) > 0) {
                throw new InvalidTransferException("amount cannot be greater than " + rbiLimits.getMaximum());
            }


            BigDecimal fee = BigDecimal.valueOf(rbiLimits.getFee());
            amount = amount.add(fee);

            log.info("Processing fee applied: fee={} totalAmount={}", fee, amount);
        }
       
        if (fromAccount.equals(toAccount)) {
            throw new InvalidTransferException("fromAccount and toAccount must be different");
        }

        // 1. Both accounts must exist (accounts-service answers 404 otherwise).
        accountsClient.getAccount(fromAccount);
        accountsClient.getAccount(toAccount);

        // 2. Record the transfer before any money moves, so it can always be traced.
        Transaction tx = transactionRepository.save(new Transaction(
                UUID.randomUUID().toString(), fromAccount, toAccount, amount,
                TransferStatus.PENDING, null, Instant.now()));

        // 3. accounts-service debits and credits in one database transaction.
        try {
            accountsClient.moveFunds(fromAccount, toAccount, amount);
        } catch (ApiException ex) {
            tx.setStatus(TransferStatus.FAILED);
            tx.setFailureReason(ex.getErrorCode());
            transactionRepository.save(tx);
            log.warn("Transfer failed: transactionId={} reason={}", tx.getTransactionId(), ex.getErrorCode());
            throw ex;
        }

        // 4. Done.
        tx.setStatus(TransferStatus.COMPLETED);
        tx = transactionRepository.save(tx);

        log.info("Transfer completed: transactionId={} amount={} from={} to={}",
                tx.getTransactionId(), amount, fromAccount, toAccount);
        return tx;
    }

    @Override
    @Transactional(readOnly = true)
    public Transaction getTransfer(String transactionId) {
        return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransferNotFoundException(transactionId));
    }

    @Override
    public AccountInfo getAccount(String accountNumber) {
        return accountsClient.getAccount(accountNumber);
    }

    @Override
    public List<AccountInfo> listAccounts() {
        return accountsClient.listAccounts();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Transaction> history(String account, Pageable pageable) {
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        if (account == null || account.isBlank()) {
            return transactionRepository.findAll(newestFirst);
        }
        return transactionRepository.findByFromAccountOrToAccount(account, account, newestFirst);
    }

    /** Money always has exactly 2 decimals: 250 -> 250.00; 1.005 is rejected, never rounded. */
    private static BigDecimal toMoney(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransferException("amount must be greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidTransferException("amount can have at most 2 decimal places");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}
